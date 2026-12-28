package dev.juanrincon.opensimmer.reminders.domain

import dev.juanrincon.opensimmer.core.presentation.clockLabel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalTime
import kotlin.time.Instant

/** Sets the device alarms reminders fire from. Desktop has none: [NoOpReminderAlarms]. */
interface ReminderAlarms {
    /**
     * Sets or clears each reminder's next alarm from [schedule], replacing what was set before, and
     * keeps the daily background meal plan sync running while [syncDaily].
     */
    fun apply(schedule: ReminderSchedule, syncDaily: Boolean)

    /**
     * True where the app can't run when an alarm goes off to word its notification (iOS): then
     * [applyWorded] gets the coming notifications already worded, instead of [apply].
     */
    val wordsAhead: Boolean get() = false

    /** Replaces every pending reminder with [reminders]; see [wordsAhead]. */
    fun applyWorded(reminders: List<WordedReminder>, syncDaily: Boolean) = Unit

    /** How a time reads in a notification, e.g. "Start now to eat by 6:30 PM". */
    fun formatTime(time: LocalTime): String = time.clockLabel()
}

/** A notification worded ahead of time, to show at [at]. [id] is the same for the same day and kind. */
data class WordedReminder(val id: String, val at: Instant, val content: ReminderContent)

object NoOpReminderAlarms : ReminderAlarms {
    override fun apply(schedule: ReminderSchedule, syncDaily: Boolean) = Unit
}

enum class NotificationStatus {
    Allowed,

    /** Never asked yet (Android 13+); asking shows the system prompt. */
    NotAsked,

    /** Turned off or denied; only system settings can turn them back on. */
    Blocked,
}

/** Whether OpenSimmer may post notifications, and the way to the system page that changes it. */
interface NotificationAccess {
    val status: StateFlow<NotificationStatus>

    /** Re-reads the status, e.g. when coming back from system settings. */
    fun refresh()

    /** Records that the runtime prompt was shown, so a later "no" reads as [NotificationStatus.Blocked]. */
    fun markAsked()

    fun openSystemSettings()
}

class FixedNotificationAccess(status: NotificationStatus = NotificationStatus.Allowed) : NotificationAccess {
    override val status: StateFlow<NotificationStatus> = MutableStateFlow(status)
    override fun refresh() = Unit
    override fun markAsked() = Unit
    override fun openSystemSettings() = Unit
}

/** Whether this platform shows the Reminders setting. Desktop can't schedule anything while closed. */
expect val remindersSupported: Boolean
