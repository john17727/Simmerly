package dev.juanrincon.opensimmer.core.data.remote

import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.core.data.remote.utils.dynamic_base_url_ktor_plugin.DynamicBaseUrl
import dev.juanrincon.opensimmer.core.data.remote.utils.dynamic_base_url_ktor_plugin.supplier
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.logging.SIMPLE
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal fun createAuthenticatedHttpClient(
    engine: HttpClientEngine,
    sessionDatastore: SessionDataStore,
    /** Debug builds only: writes every request and reply, tokens and passwords included, to the log. */
    logTraffic: Boolean = false,
    /** Runs after the session is cleared because the server rejected the token refresh. */
    onSessionExpired: suspend () -> Unit = {},
): HttpClient {
    // Separate from the client below, whose plugins would otherwise run on the refresh itself.
    val refreshClient = HttpClient(engine) {
        install(HttpTimeout) {
            requestTimeoutMillis = 10000
            connectTimeoutMillis = 5000
        }
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }
    val refresher = SessionRefresher(refreshClient, sessionDatastore, onSessionExpired)
    return HttpClient(engine) {
        install(HttpTimeout) {
            requestTimeoutMillis = 10000
            connectTimeoutMillis = 5000
        }
        if (logTraffic) {
            install(Logging) {
                logger = Logger.SIMPLE
                level = LogLevel.ALL
                // Backup files run to tens of megabytes: logging them would hold each in memory.
                // Imports carry photos and whole pages, and answer with a stream that logging holds back.
                filter { request ->
                    val path = request.url.encodedPath
                    UNLOGGED_PATHS.none { path.endsWith(it) } && IMPORT_PATH !in path
                }
            }
        }
        install(ContentNegotiation) {
            json(
                json = Json {
                    ignoreUnknownKeys = true
                }
            )
        }
        defaultRequest {
            contentType(ContentType.Application.Json)
            url("https://fallback.com") // Will be replaced
        }
        install(createClientPlugin("ProactiveSessionRefresh") {
            onRequest { _, _ -> refresher.refreshIfDue() }
        })
        install(Auth) {
            bearer {
                // Read from the store on every request: the token changes underneath the client when
                // it is refreshed, and when someone signs out and in again.
                cacheTokens = false
                loadTokens {
                    val token = sessionDatastore.usableToken()
                    // Single-token model → use the same token for access & refresh
                    token?.let { BearerTokens(it, it) }
                }
                refreshTokens {
                    val rejected = oldTokens?.refreshToken ?: return@refreshTokens null
                    refresher.refreshRejected(rejected)?.let { BearerTokens(it, it) }
                }
            }
        }
        install(DynamicBaseUrl) {
            supplier {
                rewriteAbsolute = true
                loadBaseUrl {
                    sessionDatastore.getServerAddress()
                }
            }
        }
    }
}

/** Requests whose bodies are files, left out of logging. */
private val UNLOGGED_PATHS = listOf("/api/utils/download", "/api/admin/backups/upload")

private const val IMPORT_PATH = "/api/recipes/create/"
