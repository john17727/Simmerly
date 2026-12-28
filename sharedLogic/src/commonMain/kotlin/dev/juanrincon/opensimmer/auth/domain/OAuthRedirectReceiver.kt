package dev.juanrincon.opensimmer.auth.domain

import kotlinx.coroutines.flow.Flow

/** Where the identity provider sends the browser back to, which differs by platform. */
interface OAuthRedirectReceiver {
    /** Gets ready for one callback and returns the redirect URI to ask the provider for. */
    suspend fun start(): String

    /** Callback URLs as they arrive; null when the receiver gave up waiting. */
    val callbacks: Flow<String?>

    /** Hands over a callback URL the operating system gave the app. */
    fun deliver(callbackUrl: String)

    fun stop()
}
