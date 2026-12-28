package dev.juanrincon.opensimmer.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.getSystemService
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.juanrincon.opensimmer.reminders.domain.ReminderAlarms
import dev.juanrincon.opensimmer.reminders.domain.ReminderKind
import dev.juanrincon.opensimmer.reminders.domain.ReminderSchedule
import java.util.concurrent.TimeUnit
import kotlin.time.Instant

/**
 * One inexact alarm per reminder, so no exact-alarm permission: Doze can hold them a few minutes,
 * which the screen's footnote says. Alarms don't survive a reboot; [ReminderReceiver] sets them
 * again on boot. A daily WorkManager job keeps the plan fresh while any reminder is on.
 */
class AndroidReminderAlarms(private val context: Context) : ReminderAlarms {

    private val alarmManager = context.getSystemService<AlarmManager>()!!

    override fun apply(schedule: ReminderSchedule, syncDaily: Boolean) {
        set(ReminderKind.Meal, schedule.meal)
        set(ReminderKind.Cook, schedule.cook)
        set(ReminderKind.Plan, schedule.plan)

        val work = WorkManager.getInstance(context)
        if (syncDaily) {
            val request = PeriodicWorkRequestBuilder<MealPlanSyncWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            work.enqueueUniquePeriodicWork(SYNC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        } else {
            work.cancelUniqueWork(SYNC_WORK)
        }
    }

    private fun set(kind: ReminderKind, at: Instant?) {
        val intent = PendingIntent.getBroadcast(
            context,
            kind.ordinal,
            Intent(context, ReminderReceiver::class.java)
                .setAction(ReminderReceiver.ACTION_FIRE)
                .putExtra(ReminderReceiver.EXTRA_KIND, kind.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (at == null) {
            alarmManager.cancel(intent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilliseconds(), intent)
        }
    }

    private companion object {
        const val SYNC_WORK = "meal_plan_sync"
    }
}
