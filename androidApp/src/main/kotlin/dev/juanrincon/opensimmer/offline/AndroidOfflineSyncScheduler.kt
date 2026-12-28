package dev.juanrincon.opensimmer.offline

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncScheduler
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import dev.juanrincon.opensimmer.settings.domain.OfflineSettings
import java.util.concurrent.TimeUnit

/**
 * WorkManager runs the offline sync: daily while anything is kept offline, plus once whenever the
 * setting changes. "Wi-Fi only" means an unmetered network; "Sync now" takes any network.
 */
class AndroidOfflineSyncScheduler(context: Context) : OfflineSyncScheduler {
    private val work = WorkManager.getInstance(context)

    override fun apply(settings: OfflineSettings, signedIn: Boolean) {
        if (!signedIn) {
            work.cancelUniqueWork(DAILY)
            work.cancelUniqueWork(SOON)
            return
        }
        val keepsSomething = settings.keep != OfflineKeep.OnlyOpened
        val network = when {
            // Dropping copies needs no network at all.
            !keepsSomething -> NetworkType.NOT_REQUIRED
            settings.wifiOnly -> NetworkType.UNMETERED
            else -> NetworkType.CONNECTED
        }
        val constraints = Constraints.Builder().setRequiredNetworkType(network).build()

        if (keepsSomething) {
            val daily = PeriodicWorkRequestBuilder<OfflineSyncWorker>(1, TimeUnit.DAYS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            work.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.UPDATE, daily)
        } else {
            work.cancelUniqueWork(DAILY)
        }

        val soon = OneTimeWorkRequestBuilder<OfflineSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        work.enqueueUniqueWork(SOON, ExistingWorkPolicy.REPLACE, soon)
    }

    override fun syncNow() {
        val now = OneTimeWorkRequestBuilder<OfflineSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        work.enqueueUniqueWork(SOON, ExistingWorkPolicy.REPLACE, now)
    }

    private companion object {
        const val DAILY = "offline_sync"
        const val SOON = "offline_sync_now"
    }
}
