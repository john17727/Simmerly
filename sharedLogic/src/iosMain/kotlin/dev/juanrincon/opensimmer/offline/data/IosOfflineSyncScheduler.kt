package dev.juanrincon.opensimmer.offline.data

import dev.juanrincon.opensimmer.offline.domain.OfflineSyncScheduler
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import dev.juanrincon.opensimmer.settings.domain.OfflineSettings
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import platform.BackgroundTasks.BGProcessingTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSinceNow

/**
 * Runs the offline sync on iOS: once in the app when the setting changes or the app starts, and a
 * daily background processing task while anything is kept offline. "Wi-Fi only" waits for an
 * unmetered network, as Android's WorkManager constraint does; "Sync now" takes any network.
 */
internal class IosOfflineSyncScheduler(private val sync: OfflineRecipeSync) : OfflineSyncScheduler {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var soon: Job? = null
    private var current = OfflineSettings()
    private var signedIn = false

    override fun apply(settings: OfflineSettings, signedIn: Boolean) {
        current = settings
        this.signedIn = signedIn
        soon?.cancel()
        submitDaily(signedIn && settings.keep != OfflineKeep.OnlyOpened)
        if (!signedIn) return
        soon = scope.launch {
            // Dropping copies needs no network at all.
            if (settings.keep != OfflineKeep.OnlyOpened) awaitNetwork(settings.wifiOnly)
            sync.sync()
        }
    }

    override fun syncNow() {
        soon?.cancel()
        soon = scope.launch {
            awaitNetwork(wifiOnly = false)
            sync.sync()
        }
    }

    /**
     * The daily background run: syncs when the network suits the setting, and asks for the next
     * one. False when it should be tried again sooner.
     */
    suspend fun runInBackground(): Boolean {
        submitDaily(signedIn && current.keep != OfflineKeep.OnlyOpened)
        val path = IosNetworkPath.path.value
        if (!path.connected || (current.wifiOnly && !path.unmetered)) return false
        return sync.sync()
    }

    private suspend fun awaitNetwork(wifiOnly: Boolean) {
        IosNetworkPath.path.first { it.connected && (!wifiOnly || it.unmetered) }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun submitDaily(on: Boolean) {
        val scheduler = BGTaskScheduler.sharedScheduler
        if (!on) {
            scheduler.cancelTaskRequestWithIdentifier(TASK)
            return
        }
        val request = BGProcessingTaskRequest(TASK).apply {
            requiresNetworkConnectivity = true
            earliestBeginDate = NSDate.dateWithTimeIntervalSinceNow(DAY_SECONDS)
        }
        // Fails on the simulator and when Background App Refresh is off; the in-app run still syncs.
        scheduler.submitTaskRequest(request, error = null)
    }

    companion object {
        /** Also listed under BGTaskSchedulerPermittedIdentifiers in Info.plist. */
        const val TASK = "dev.juanrincon.opensimmer.offline.sync"
        private const val DAY_SECONDS = 24.0 * 60 * 60
    }
}
