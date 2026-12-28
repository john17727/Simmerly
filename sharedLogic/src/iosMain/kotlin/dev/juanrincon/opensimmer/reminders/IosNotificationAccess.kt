package dev.juanrincon.opensimmer.reminders

import dev.juanrincon.opensimmer.reminders.domain.NotificationAccess
import dev.juanrincon.opensimmer.reminders.domain.NotificationStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenNotificationSettingsURLString
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNUserNotificationCenter

/**
 * iOS's notification permission. iOS remembers whether it has asked, so [markAsked] has nothing to
 * do; the prompt itself is `requestAuthorization`, shown from SwiftUI, which calls [refresh] after.
 */
class IosNotificationAccess : NotificationAccess {

    private val _status = MutableStateFlow(NotificationStatus.Allowed)
    override val status: StateFlow<NotificationStatus> = _status.asStateFlow()

    init {
        refresh()
    }

    override fun refresh() {
        UNUserNotificationCenter.currentNotificationCenter().getNotificationSettingsWithCompletionHandler { settings ->
            _status.value = when (settings?.authorizationStatus) {
                UNAuthorizationStatusNotDetermined -> NotificationStatus.NotAsked
                UNAuthorizationStatusDenied -> NotificationStatus.Blocked
                // Authorized, provisional and ephemeral can all deliver.
                else -> NotificationStatus.Allowed
            }
        }
    }

    override fun markAsked() = Unit

    /** OpenSimmer's own notification page in Settings. */
    override fun openSystemSettings() {
        val url = NSURL.URLWithString(UIApplicationOpenNotificationSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
    }
}
