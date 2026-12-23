package dev.juanrincon.simmerly.reminders

import dev.juanrincon.simmerly.core.presentation.localized
import dev.juanrincon.simmerly.reminders.domain.REMINDER_HORIZON_DAYS
import dev.juanrincon.simmerly.reminders.domain.ReminderAlarms
import dev.juanrincon.simmerly.reminders.domain.ReminderContent
import dev.juanrincon.simmerly.reminders.domain.ReminderKind
import dev.juanrincon.simmerly.reminders.domain.ReminderPlanner
import dev.juanrincon.simmerly.reminders.domain.ReminderSchedule
import dev.juanrincon.simmerly.reminders.domain.WordedReminder
import dev.juanrincon.simmerly.reminders.domain.formatClock
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNNotificationAttachment
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.time.Clock

/**
 * iOS can't wake the app when a reminder is due to word it, as Android's alarm receiver does, so
 * the coming week's notifications are handed to the system already worded, each on a calendar
 * trigger and with its recipe's photo attached. Every apply replaces them all. A background app
 * refresh keeps the plan, and so the wording, fresh while any reminder is on; opening the app
 * re-plans too.
 */
class IosReminderAlarms : ReminderAlarms {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var job: Job? = null

    override val wordsAhead: Boolean = true

    override fun apply(schedule: ReminderSchedule, syncDaily: Boolean) = Unit

    override fun applyWorded(reminders: List<WordedReminder>, syncDaily: Boolean) {
        // Photos can take a moment to fetch, so this runs off the caller. One apply at a time,
        // and a newer one stops the older: what it would add is out of date.
        job?.cancel()
        job = scope.launch {
            mutex.withLock {
                val center = UNUserNotificationCenter.currentNotificationCenter()
                // Clears every id the last apply could have used, in order with the adds below,
                // so a reminder turned off can't linger. Those further back have gone off.
                center.removePendingNotificationRequestsWithIdentifiers(possibleIds())
                reminders.forEach { reminder ->
                    val photo = ReminderPhotos.attachmentFor(reminder.content)
                    // Checked after the fetch and before the add, so a newer apply never sees
                    // this one add behind it.
                    ensureActive()
                    val request = UNNotificationRequest.requestWithIdentifier(
                        identifier = reminder.id,
                        content = content(reminder.content, photo),
                        trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(
                            components(reminder.at.toEpochMilliseconds()),
                            repeats = false,
                        ),
                    )
                    center.addNotificationRequest(request, withCompletionHandler = null)
                }
            }
        }
        scheduleRefresh(syncDaily)
    }

    /** The device's own short time, "18:30" or "6:30 PM". */
    override fun formatTime(time: LocalTime): String {
        val components = NSDateComponents().apply {
            setHour(time.hour.toLong())
            setMinute(time.minute.toLong())
        }
        val date = NSCalendar.currentCalendar.dateFromComponents(components) ?: return formatClock(time)
        return NSDateFormatter().apply {
            dateStyle = NSDateFormatterNoStyle
            timeStyle = NSDateFormatterShortStyle
        }.stringFromDate(date)
    }

    private fun content(reminder: ReminderContent, photo: UNNotificationAttachment?) = UNMutableNotificationContent().apply {
        photo?.let { setAttachments(listOf(it)) }
        setTitle(reminder.title.localized())
        setBody(reminder.body.localized())
        setSound(UNNotificationSound.defaultSound)
        setThreadIdentifier(IosReminderNotifications.THREAD)
        setCategoryIdentifier(IosReminderNotifications.categoryFor(reminder))
        setUserInfo(
            buildMap<Any?, Any?> {
                put(IosReminderNotifications.KEY_DATE, reminder.date.toString())
                reminder.recipeId?.let { put(IosReminderNotifications.KEY_RECIPE, it) }
            }
        )
    }

    private fun components(epochMillis: Long): NSDateComponents =
        NSCalendar.currentCalendar.components(
            NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or NSCalendarUnitHour or NSCalendarUnitMinute,
            fromDate = NSDate.dateWithTimeIntervalSince1970(epochMillis / 1000.0),
        )

    private fun possibleIds(): List<String> {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val first = today.minus(2, DateTimeUnit.DAY)
        return (0..REMINDER_HORIZON_DAYS + 4).flatMap { offset ->
            val day = first.plus(offset, DateTimeUnit.DAY)
            ReminderKind.entries.map { ReminderPlanner.idFor(it, day) }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun scheduleRefresh(on: Boolean) {
        val scheduler = BGTaskScheduler.sharedScheduler
        if (!on) {
            scheduler.cancelTaskRequestWithIdentifier(IosReminderNotifications.REFRESH_TASK)
            return
        }
        val request = BGAppRefreshTaskRequest(IosReminderNotifications.REFRESH_TASK).apply {
            earliestBeginDate = NSDate.dateWithTimeIntervalSinceNow(REFRESH_AFTER_SECONDS)
        }
        // Fails on the simulator and when Background App Refresh is off; reminders still go out
        // from the plan saved last time.
        scheduler.submitTaskRequest(request, error = null)
    }

    private companion object {
        const val REFRESH_AFTER_SECONDS = 12.0 * 60 * 60
    }
}

/** Names SwiftUI shares with [IosReminderAlarms]: categories, actions, userInfo keys, the refresh task. */
object IosReminderNotifications {
    const val THREAD = "reminders"
    const val CATEGORY_PLAIN = "reminder"
    const val CATEGORY_RECIPE = "reminder.recipe"
    const val CATEGORY_LIST = "reminder.list"
    const val CATEGORY_RECIPE_LIST = "reminder.recipe.list"
    const val ACTION_VIEW_RECIPE = "reminder.view-recipe"
    const val ACTION_ADD_TO_LIST = "reminder.add-to-list"
    const val KEY_DATE = "reminderDate"
    const val KEY_RECIPE = "recipeId"
    /** Also listed under BGTaskSchedulerPermittedIdentifiers in Info.plist. */
    const val REFRESH_TASK = "dev.juanrincon.simmerly.reminders.refresh"

    /** The category whose buttons match what [reminder] offers. */
    fun categoryFor(reminder: ReminderContent): String = when {
        reminder.recipeId != null && reminder.addToList -> CATEGORY_RECIPE_LIST
        reminder.recipeId != null -> CATEGORY_RECIPE
        reminder.addToList -> CATEGORY_LIST
        else -> CATEGORY_PLAIN
    }

    /** True for this app's reminder notifications, as against cook timers. */
    fun isReminder(identifier: String): Boolean = identifier.startsWith(ReminderPlanner.ID_PREFIX)
}
