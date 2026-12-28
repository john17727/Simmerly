package dev.juanrincon.opensimmer.auth.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * A move to another Mealie server that is waiting for its sign-in. The current session stays
 * until that sign-in succeeds, so backing out of it leaves the app exactly as it was.
 */
class ServerSwitch {
    private val target = MutableStateFlow<ServerInfo?>(null)
    private val switches = MutableStateFlow(0)

    /** The server being signed in to, while the sign-in screen is open for it. */
    val pending: StateFlow<ServerInfo?> = target.asStateFlow()

    /**
     * Counts finished switches. The session stays signed in across a switch, so this is what tells
     * navigation to start over with the new server's data.
     */
    val completed: StateFlow<Int> = switches.asStateFlow()

    fun begin(server: ServerInfo) {
        target.value = server
    }

    fun cancel() {
        target.value = null
    }

    internal fun finish() {
        // Counted first, so navigation starts over before it sees the sign-in close.
        switches.update { it + 1 }
        target.value = null
    }
}
