package dev.juanrincon.opensimmer.auth.data.network

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.auth.data.network.dto.AppAboutDto
import dev.juanrincon.opensimmer.auth.data.network.dto.AuthTokenResponse
import dev.juanrincon.opensimmer.auth.data.network.dto.OidcNativeConfigDto
import dev.juanrincon.opensimmer.auth.data.network.dto.OidcNativeTokenRequestDto
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandlerNoContent
import dev.juanrincon.opensimmer.core.data.remote.utils.dynamic_base_url_ktor_plugin.BaseUrlOverride
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Parameters
import io.ktor.http.contentType

/** The calls made before there is a session, so each one names its server. */
internal class AuthNetworkClient(private val httpClient: HttpClient) {
    suspend fun logIn(
        baseUrl: String,
        username: String,
        password: String
    ): Either<DataError.NetworkError<Unit>, AuthTokenResponse> =
        arrowNetworkHandler {
            httpClient.submitForm(
                url = "/api/auth/token",
                formParameters = Parameters.build {
                    set("username", username)
                    set("password", password)
                    set("remember_me", "true")
                }
            ) {
                attributes.put(BaseUrlOverride, baseUrl)
            }
        }

    suspend fun getAppAbout(baseUrl: String): Either<DataError.NetworkError<Unit>, AppAboutDto> =
        arrowNetworkHandler {
            httpClient.get("/api/app/about") { attributes.put(BaseUrlOverride, baseUrl) }
        }

    suspend fun getOidcNativeConfig(baseUrl: String): Either<DataError.NetworkError<Unit>, OidcNativeConfigDto> =
        arrowNetworkHandler {
            httpClient.get("/api/auth/oauth/native/config") { attributes.put(BaseUrlOverride, baseUrl) }
        }

    suspend fun exchangeOidcCode(
        baseUrl: String,
        request: OidcNativeTokenRequestDto,
    ): Either<DataError.NetworkError<Unit>, AuthTokenResponse> =
        arrowNetworkHandler {
            httpClient.post("/api/auth/oauth/native/token") {
                attributes.put(BaseUrlOverride, baseUrl)
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    /**
     * Whether [token] signs in to the server at [baseUrl]. The token goes on this one request only:
     * this client carries no session, so a token for one server never reaches another.
     */
    suspend fun checkToken(baseUrl: String, token: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            httpClient.get("/api/users/self") {
                attributes.put(BaseUrlOverride, baseUrl)
                bearerAuth(token)
            }
        }

    /** Tells the server at [baseUrl] that [token]'s session is over. */
    suspend fun logOut(baseUrl: String, token: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            httpClient.post("/api/auth/logout") {
                attributes.put(BaseUrlOverride, baseUrl)
                bearerAuth(token)
            }
        }
}
