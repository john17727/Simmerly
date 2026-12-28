package dev.juanrincon.opensimmer.auth.data

import dev.juanrincon.opensimmer.auth.domain.OAuthRedirectReceiver
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Receives callbacks on the app's own URL scheme (Android and iOS). They are buffered, so a
 * callback that starts the process is still there when the sign-in screen comes up.
 */
class AppSchemeRedirectReceiver : OAuthRedirectReceiver {
    private val channel = Channel<String?>(Channel.CONFLATED)

    override val callbacks: Flow<String?> = channel.receiveAsFlow()

    override suspend fun start(): String = REDIRECT_URI

    override fun deliver(callbackUrl: String) {
        channel.trySend(callbackUrl)
    }

    override fun stop() = Unit

    companion object {
        /** Registered with the identity provider; the scheme is declared in the Android manifest. */
        const val REDIRECT_URI = "opensimmer://oauth/callback"
    }
}
