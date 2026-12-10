package dev.juanrincon.simmerly.reminders.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Sets the device alarms reminders fire from. Android only; elsewhere [NoOpReminderAlarms]. */
interface ReminderAlarms {
    /**
     * Sets or clears each reminder's next alarm from [schedule], replacing what was set before, and
     * keeps the daily background meal plan sync running while [syncDaily].
     */
    fun apply(schedule: ReminderSchedule, syncDaily: Boolean)
}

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

/** Whether Simmerly may post notifications, and the way to the system page that changes it. */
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
