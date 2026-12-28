package dev.juanrincon.opensimmer.offline.data

import dev.juanrincon.opensimmer.offline.domain.OfflineSyncScheduler
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import dev.juanrincon.opensimmer.settings.domain.OfflineSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.hours

/**
 * Desktop can't run anything while the app is closed, so it syncs in-process: once when the
 * setting changes or the app starts, then daily while it stays open. Every network counts as Wi-Fi.
 */
internal class DesktopOfflineSyncScheduler(private val sync: OfflineRecipeSync) : OfflineSyncScheduler {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loop: Job? = null

    override fun apply(settings: OfflineSettings, signedIn: Boolean) {
        loop?.cancel()
        if (!signedIn) return
        loop = scope.launch {
            sync.sync()
            if (settings.keep == OfflineKeep.OnlyOpened) return@launch
            while (isActive) {
                delay(24.hours)
                sync.sync()
            }
        }
    }

    override fun syncNow() {
        scope.launch { sync.sync() }
    }
}
