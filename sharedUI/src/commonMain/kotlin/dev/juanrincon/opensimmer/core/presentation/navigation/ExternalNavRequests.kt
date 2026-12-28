package dev.juanrincon.opensimmer.core.presentation.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Requests from outside the app's UI, such as a tapped reminder notification. The app shell takes
 * the latest one once it's showing and clears it, so a request made before sign-in waits.
 */
object ExternalNavRequests {
    private val latest = MutableStateFlow<AppNavRequest?>(null)
    val requests: StateFlow<AppNavRequest?> = latest.asStateFlow()

    fun send(request: AppNavRequest) {
        latest.value = request
    }

    /** Clears [request] if it's still the latest. */
    fun consumed(request: AppNavRequest) {
        latest.compareAndSet(request, null)
    }
}
