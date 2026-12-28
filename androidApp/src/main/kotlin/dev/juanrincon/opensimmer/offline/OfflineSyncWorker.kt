package dev.juanrincon.opensimmer.offline

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.juanrincon.opensimmer.offline.data.OfflineRecipeSync
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Brings the offline copies in line with the Offline recipes setting. */
class OfflineSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {

    private val sync: OfflineRecipeSync by inject()

    override suspend fun doWork(): Result =
        if (sync.sync()) Result.success() else Result.retry()
}
