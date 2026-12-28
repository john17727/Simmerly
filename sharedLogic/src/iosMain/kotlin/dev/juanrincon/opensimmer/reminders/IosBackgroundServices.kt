package dev.juanrincon.opensimmer.reminders

import dev.juanrincon.opensimmer.di.openSimmerKoin
import dev.juanrincon.opensimmer.offline.data.IosNetworkPath
import dev.juanrincon.opensimmer.offline.data.IosOfflineImages
import dev.juanrincon.opensimmer.offline.data.IosOfflineSyncScheduler
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipes
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import dev.juanrincon.opensimmer.reminders.domain.Reminders
import dev.juanrincon.opensimmer.share.AccountSharing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * What runs for the app's whole life on iOS, the counterpart of the Android `Application`: keeps
 * the reminders and the offline copies in step with their settings, runs their background tasks,
 * keeps recipe imports going, and shares the account with the share extension.
 */
@Suppress("unused") // Used from Swift
object IosBackgroundServices {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false

    private val reminders: Reminders get() = openSimmerKoin.koin.get()
    private val offline: OfflineRecipes get() = openSimmerKoin.koin.get()
    private val importer: RecipeImporter get() = openSimmerKoin.koin.get()
    private val offlineScheduler: IosOfflineSyncScheduler get() = openSimmerKoin.koin.get()

    /** Once per process, after Koin has started. */
    fun start() {
        if (started) return
        started = true
        IosNetworkPath.start()
        // Which photos are saved is read before images ask for them.
        scope.launch { IosOfflineImages.load() }
        reminders.start(scope)
        offline.start(scope)
        importer.start(scope)
        AccountSharing.start(scope)
    }

    /** Back in the foreground: plans again from today, since days may have passed. */
    fun onForeground() {
        if (!started) return
        scope.launch { reminders.reschedule() }
        scope.launch { AccountSharing.adoptOptions() }
    }

    /** The background app refresh: fetches the coming days of the plan and words the reminders again. */
    suspend fun refreshForReminders(): Boolean {
        val fetched = reminders.refreshPlan()
        reminders.reschedule()
        return fetched
    }

    /** The daily background processing task for offline recipes. */
    suspend fun syncOfflineRecipes(): Boolean = offlineScheduler.runInBackground()

    /** Also listed under BGTaskSchedulerPermittedIdentifiers in Info.plist. */
    val offlineSyncTask: String = IosOfflineSyncScheduler.TASK
}
