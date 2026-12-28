package dev.juanrincon.opensimmer.auth.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class AuthTokenResponse(
    @SerialName("access_token")
    val token: String,
    @SerialName("token_type")
    val tokenType: String,
    /** Seconds until the token stops working. */
    @SerialName("expires_in")
    val expiresIn: Long? = null,
)
