package dev.juanrincon.opensimmer.core.data.remote

import dev.juanrincon.opensimmer.core.data.remote.utils.dynamic_base_url_ktor_plugin.DynamicBaseUrl
import dev.juanrincon.opensimmer.core.data.remote.utils.dynamic_base_url_ktor_plugin.override
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.logging.SIMPLE
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal fun createUnauthenticatedHttpClient(
    engine: HttpClientEngine,
    /** Debug builds only: writes the address and outcome of every request to the log. */
    logTraffic: Boolean = false,
) = HttpClient(engine) {
    install(HttpTimeout) {
        requestTimeoutMillis = 10000
        connectTimeoutMillis = 5000
    }
    if (logTraffic) {
        install(Logging) {
            logger = Logger.SIMPLE
            // Not bodies or headers: this client carries passwords, authorization codes and tokens.
            level = LogLevel.INFO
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
        url("https://fallback.com") // Will be replaced
    }
    install(DynamicBaseUrl) {
        override()
    }
}