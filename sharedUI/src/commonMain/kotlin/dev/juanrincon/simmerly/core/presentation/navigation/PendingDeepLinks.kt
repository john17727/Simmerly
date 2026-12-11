package dev.juanrincon.simmerly.core.presentation.navigation

import androidx.navigation3.runtime.deeplink.DeepLinkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Deep links from outside the app's UI, such as a tapped reminder. The app shell takes the latest
 * once it's showing and clears it, so a link opened before sign-in waits until after.
 */
object PendingDeepLinks {
    private val latest = MutableStateFlow<DeepLinkRequest?>(null)
    val requests: StateFlow<DeepLinkRequest?> = latest.asStateFlow()

    fun send(request: DeepLinkRequest) {
        latest.value = request
    }

    /** For platforms that receive the link as text, e.g. an Android intent's data. */
    fun send(uri: String) = send(DeepLinkRequest(uri))

    /** Clears [request] if it's still the latest. */
    fun consumed(request: DeepLinkRequest) {
        latest.compareAndSet(request, null)
    }
}
