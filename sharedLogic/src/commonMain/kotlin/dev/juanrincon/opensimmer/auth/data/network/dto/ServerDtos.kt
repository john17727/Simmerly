package dev.juanrincon.opensimmer.auth.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The sign-in part of `GET /api/app/about`. */
@Serializable
internal data class AppAboutDto(
    val version: String,
    val enableOidc: Boolean = false,
    val oidcProviderName: String = "",
    val allowPasswordLogin: Boolean = true,
)

/** `GET /api/auth/oauth/native/config`. */
@Serializable
internal data class OidcNativeConfigDto(
    @SerialName("authorization_endpoint")
    val authorizationEndpoint: String,
    @SerialName("client_id")
    val clientId: String,
    val scope: String,
)

/** Body of `POST /api/auth/oauth/native/token`. */
@Serializable
internal data class OidcNativeTokenRequestDto(
    val code: String,
    @SerialName("code_verifier")
    val codeVerifier: String,
    @SerialName("redirect_uri")
    val redirectUri: String,
    val nonce: String,
)
