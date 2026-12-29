package dev.juanrincon.opensimmer.cooktimers

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import dev.juanrincon.opensimmer.MainActivity
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookTimerAlerts
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import kotlinx.coroutines.runBlocking

/**
 * One alarm clock alarm per running timer: exact, and it wakes a sleeping phone. That needs the
 * user's permission ("Alarms & reminders"); without it the alarm is inexact and can come minutes
 * late, so [finished] rings a timer that Cook Mode sees run out first.
 *
 * The alarm carries everything the notification says, so it still rings if the app is killed.
 */
class AndroidCookTimerAlerts(
    private val context: Context,
    private val notifier: CookTimerNotifier,
) : CookTimerAlerts {

    private class Armed(val label: String, val deadlineMillis: Long)

    private val alarmManager = context.getSystemService<AlarmManager>()!!
    private val armed = mutableMapOf<String, Armed>()

    /** Timers that rang or were cancelled, so an alarm already on its way doesn't ring them (again). */
    private val settled = mutableSetOf<String>()

    /** Creates the channel, and makes running timers exact once the user allows it. */
    fun start() {
        notifier.createChannel()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val onAllowed = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = rearm()
        }
        ContextCompat.registerReceiver(
            context,
            onAllowed,
            IntentFilter(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun schedule(timer: CookTimerUi) {
        val deadline = timer.deadlineEpochMillis ?: return // paused, nothing to arm
        // Never on the main thread, and arming in call order matters more than not blocking.
        val label = runBlocking { timer.label.asStringSuspend() }
        synchronized(this) {
            val alarm = Armed(label, deadline)
            settled -= timer.id
            armed[timer.id] = alarm
            set(timer.id, alarm)
        }
    }

    override fun cancel(timerId: String) {
        synchronized(this) {
            settled += timerId
            armed -= timerId
            alarmManager.cancel(alarmIntent(timerId, label = ""))
        }
        notifier.silence(timerId)
    }

    override fun finished(timer: CookTimerUi) {
        val label = synchronized(this) {
            if (!settled.add(timer.id)) return
            alarmManager.cancel(alarmIntent(timer.id, label = ""))
            armed.remove(timer.id)?.label
        } ?: return
        notifier.ring(timer.id, label)
    }

    /** The alarm went off, maybe in a process started for it that knows nothing of the timer. */
    fun onAlarm(timerId: String, label: String) {
        synchronized(this) {
            if (!settled.add(timerId)) return
            armed -= timerId
        }
        notifier.ring(timerId, label)
    }

    private fun rearm() = synchronized(this) {
        armed.forEach { (id, alarm) -> set(id, alarm) }
    }

    private fun set(timerId: String, alarm: Armed) {
        val intent = alarmIntent(timerId, alarm.label)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
            try {
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(alarm.deadlineMillis, openApp()), intent)
                return
            } catch (_: SecurityException) {
                // Taken back since the check; the inexact alarm is what's left.
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.deadlineMillis, intent)
    }

    /** The data is what tells one timer's alarm from another's; extras don't count. */
    private fun alarmIntent(timerId: String, label: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, CookTimerReceiver::class.java)
            .setData(Uri.fromParts("cooktimer", timerId, null))
            .putExtra(CookTimerReceiver.EXTRA_ID, timerId)
            .putExtra(CookTimerReceiver.EXTRA_LABEL, label),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** What a tap on the system's "next alarm" opens. */
    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE,
    )
}
