package dev.juanrincon.opensimmer.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.juanrincon.opensimmer.reminders.domain.Reminders
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Daily, while any reminder is on: re-downloads the coming days of the plan and re-plans. */
class MealPlanSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {

    private val reminders: Reminders by inject()

    override suspend fun doWork(): Result {
        val synced = reminders.refreshPlan()
        reminders.reschedule()
        return if (synced) Result.success() else Result.retry()
    }
}
