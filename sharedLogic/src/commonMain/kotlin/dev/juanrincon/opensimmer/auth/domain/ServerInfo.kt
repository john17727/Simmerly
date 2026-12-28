package dev.juanrincon.opensimmer.auth.domain

import kotlinx.serialization.Serializable

/** What a Mealie server said about how people sign in to it. */
@Serializable
data class ServerInfo(
    /** Normalised base URL, with a scheme and no trailing slash. */
    val address: String,
    /** Mealie's version without the leading "v". */
    val version: String,
    val passwordLoginAllowed: Boolean,
    /** Null when the server doesn't offer single sign-on to native apps. */
    val sso: SsoProvider?,
)

@Serializable
data class SsoProvider(
    val name: String,
    val authorizationEndpoint: String,
    val clientId: String,
    val scope: String,
)
