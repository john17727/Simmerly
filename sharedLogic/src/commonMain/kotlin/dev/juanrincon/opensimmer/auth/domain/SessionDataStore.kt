package dev.juanrincon.opensimmer.auth.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

interface SessionDataStore {

    suspend fun setServerAddress(address: String)

    suspend fun getServerAddress(): String?

    fun observeServerAddress(): Flow<String?>

    suspend fun getToken(): String?

    /** [refreshAt] is when, in epoch seconds, the token should be refreshed; null for never. */
    suspend fun setToken(token: String, refreshAt: Long? = null)

    suspend fun getTokenRefreshAt(): Long?

    /**
     * Replaces the whole session at once: a new server, token and sign-in method, and no user id
     * yet. One write, so nothing ever sees the new token with the old server, or no session at all
     * in between (which would send a server switch back to sign-in).
     */
    suspend fun startSession(address: String, token: String, refreshAt: Long?, method: LoginMethod)

    /** How this session was started, or null for one from before that was recorded. */
    suspend fun getLoginMethod(): LoginMethod?

    /** The logged-in user's Mealie UUID, if it has been resolved yet — see
     * [dev.juanrincon.opensimmer.initialload.domain.UserRepository.currentUserId] for a fallback
     * that fetches and persists it when this is null (e.g. a session that predates this field). */
    suspend fun getUserId(): String?

    suspend fun setUserId(id: String)

    fun isAuthenticated(): Flow<AuthState>

    suspend fun clear()
}

/**
 * Whether there is a session now. Sign-out keeps the server's address but not the token, so this,
 * not the address, is what says someone is signed in.
 */
suspend fun SessionDataStore.isSignedIn(): Boolean = !getToken().isNullOrBlank()

/** [isSignedIn], as it changes. */
fun SessionDataStore.observeSignedIn(): Flow<Boolean> =
    isAuthenticated().map { it == AuthState.Authenticated }.distinctUntilChanged()
