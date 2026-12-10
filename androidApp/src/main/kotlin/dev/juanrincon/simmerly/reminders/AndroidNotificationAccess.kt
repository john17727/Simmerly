package dev.juanrincon.simmerly.reminders

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import dev.juanrincon.simmerly.reminders.domain.NotificationAccess
import dev.juanrincon.simmerly.reminders.domain.NotificationStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidNotificationAccess(private val context: Context) : NotificationAccess {

    private val prefs = context.getSharedPreferences("notification_access", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(read())
    override val status: StateFlow<NotificationStatus> = current.asStateFlow()

    override fun refresh() {
        current.value = read()
    }

    override fun markAsked() {
        prefs.edit { putBoolean(KEY_ASKED, true) }
    }

    override fun openSystemSettings() {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun read(): NotificationStatus = when {
        NotificationManagerCompat.from(context).areNotificationsEnabled() -> NotificationStatus.Allowed
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !prefs.getBoolean(KEY_ASKED, false) ->
            NotificationStatus.NotAsked
        else -> NotificationStatus.Blocked
    }

    private companion object {
        const val KEY_ASKED = "asked"
    }
}
