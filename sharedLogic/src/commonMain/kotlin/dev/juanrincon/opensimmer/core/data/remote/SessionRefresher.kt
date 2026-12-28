package dev.juanrincon.opensimmer.core.data.remote

import dev.juanrincon.opensimmer.auth.data.network.dto.AuthTokenResponse
import dev.juanrincon.opensimmer.auth.data.refreshAtFor
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/**
 * Trades the session token for a fresh one with `POST /api/auth/refresh`. One refresh runs at a
 * time, and callers that were waiting reuse its result.
 */
internal class SessionRefresher(
    private val client: HttpClient,
    private val session: SessionDataStore,
    private val onSessionExpired: suspend () -> Unit,
    private val now: () -> Long = { Clock.System.now().epochSeconds },
) {
    private val mutex = Mutex()

    /**
     * Refreshes ahead of expiry. Failing here costs nothing: the token still works, or the request
     * that follows is rejected and [refreshRejected] decides what happens to the session.
     */
    suspend fun refreshIfDue() {
        if (!isDue()) return
        mutex.withLock {
            if (!isDue()) return
            val token = session.usableToken() ?: return
            val outcome = request(token)
            if (outcome is Outcome.Refreshed) store(outcome.response)
        }
    }

    /** The server refused [rejected]. Returns the token to retry with, or null after signing out. */
    suspend fun refreshRejected(rejected: String): String? = mutex.withLock {
        // Compared in the form the request sent: a stored token with a stray control character
        // would otherwise never match, so it would be retried forever instead of signing out.
        val current = session.usableToken() ?: return null
        if (current != rejected) return current
        when (val outcome = request(current)) {
            is Outcome.Refreshed -> {
                store(outcome.response)
                outcome.response.token
            }

            is Outcome.Failed -> {
                session.clear()
                // Only an explicit rejection ends the account's cache; a server error or a
                // dropped connection must not wipe what makes the app usable offline.
                if (outcome.status == HttpStatusCode.Unauthorized ||
                    outcome.status == HttpStatusCode.Forbidden
                ) {
                    onSessionExpired()
                }
                null
            }
        }
    }

    private suspend fun isDue(): Boolean {
        val refreshAt = session.getTokenRefreshAt() ?: return false
        return now() >= refreshAt
    }

    private suspend fun store(response: AuthTokenResponse) {
        session.setToken(response.token, refreshAtFor(response.expiresIn, now()))
    }

    private suspend fun request(token: String): Outcome {
        val server = session.getServerAddress() ?: return Outcome.Failed(null)
        return try {
            val response = client.post("${server.trimEnd('/')}/api/auth/refresh") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
            if (!response.status.isSuccess()) return Outcome.Failed(response.status)
            val body = response.body<AuthTokenResponse>()
            if (body.token.isBlank()) Outcome.Failed(null) else Outcome.Refreshed(body)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Outcome.Failed(null)
        }
    }

    private sealed interface Outcome {
        data class Refreshed(val response: AuthTokenResponse) : Outcome
        data class Failed(val status: HttpStatusCode?) : Outcome
    }
}

/**
 * The stored token as it can go in an Authorization header: control characters (a newline pasted
 * with an API token, say) are dropped, and an empty result means there is no session.
 */
internal suspend fun SessionDataStore.usableToken(): String? =
    getToken().orEmpty().filter { it.code >= 32 && it.code != 127 }.ifBlank { null }
