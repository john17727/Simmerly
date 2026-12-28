package dev.juanrincon.opensimmer.offline.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Network.nw_path_get_status
import platform.Network.nw_path_is_constrained
import platform.Network.nw_path_is_expensive
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_get_main_queue

/** The current network as the offline sync cares about it. */
internal data class NetworkPath(val connected: Boolean, val unmetered: Boolean)

/**
 * Watches the network for "Download on Wi-Fi only". Unmetered means neither expensive (cellular, a
 * phone's hotspot) nor constrained (Low Data Mode), the closest iOS gets to Android's unmetered.
 */
internal object IosNetworkPath {
    private val _path = MutableStateFlow(NetworkPath(connected = true, unmetered = false))
    val path: StateFlow<NetworkPath> = _path.asStateFlow()
    private var started = false

    fun start() {
        if (started) return
        started = true
        val monitor = nw_path_monitor_create()
        nw_path_monitor_set_update_handler(monitor) { path ->
            _path.value = NetworkPath(
                connected = nw_path_get_status(path) == nw_path_status_satisfied,
                unmetered = !nw_path_is_expensive(path) && !nw_path_is_constrained(path),
            )
        }
        nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
        nw_path_monitor_start(monitor)
    }
}
