package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.localized
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.time.Clock

/**
 * Schedules a local notification for the moment a timer's deadline passes, so a cook who has
 * backgrounded the app (or locked the phone) while something is on the stove still gets alerted.
 * `AppDelegate` shows the same notification, with its sound, while the app is open. A cook who
 * turned notifications down gets the sound from `CookTimerSound` in Cook Mode instead.
 *
 * The request identifier is always the timer's own id, so re-scheduling (e.g. on resume after a
 * pause) replaces any pending request for that timer rather than stacking a second one.
 */
class IosCookTimerAlerts : CookTimerAlerts {

    private val center get() = UNUserNotificationCenter.currentNotificationCenter()

    override fun schedule(timer: CookTimerUi) {
        val deadline = timer.deadlineEpochMillis ?: return // paused — nothing to arm
        val nowMillis = Clock.System.now().toEpochMilliseconds()
        val remainingSeconds = (deadline - nowMillis) / 1000.0
        if (remainingSeconds <= 0.0) return // already elapsed — the ticker's own side effect covers this

        val content = UNMutableNotificationContent().apply {
            setTitle(uiText(StringKey.TimerFinishedTitle).localized())
            setBody(timer.label.localized())
            setSound(UNNotificationSound.soundNamed(SOUND_FILE))
        }
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(
            timeInterval = remainingSeconds,
            repeats = false
        )
        val request = UNNotificationRequest.requestWithIdentifier(
            identifier = timer.id,
            content = content,
            trigger = trigger
        )
        center.addNotificationRequest(request, withCompletionHandler = null)
    }

    override fun cancel(timerId: String) {
        center.removePendingNotificationRequestsWithIdentifiers(listOf(timerId))
        center.removeDeliveredNotificationsWithIdentifiers(listOf(timerId))
    }

    private companion object {
        /** In the app bundle, from iosApp/Resources. */
        const val SOUND_FILE = "cook_timer.wav"
    }
}
