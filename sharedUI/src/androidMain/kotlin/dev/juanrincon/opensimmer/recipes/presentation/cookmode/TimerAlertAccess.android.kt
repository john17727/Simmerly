package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.core.net.toUri
import dev.juanrincon.opensimmer.core.presentation.rememberNotificationPermissionRequest
import dev.juanrincon.opensimmer.reminders.domain.NotificationAccess
import dev.juanrincon.opensimmer.reminders.domain.NotificationStatus
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.timer_exact_body
import opensimmer.shared.generated.resources.timer_exact_not_now
import opensimmer.shared.generated.resources.timer_exact_open_settings
import opensimmer.shared.generated.resources.timer_exact_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
actual fun TimerAlertAccess(hasRunningTimer: Boolean) {
    val context = LocalContext.current
    val notifications: NotificationAccess = koinInject()
    val exactAlarms = remember(context) { ExactAlarmAccess(context) }
    var explainExactAlarms by rememberSaveable { mutableStateOf(false) }

    val requestNotifications = rememberNotificationPermissionRequest {
        notifications.refresh()
        explainExactAlarms = exactAlarms.shouldAsk()
    }

    LaunchedEffect(hasRunningTimer) {
        if (!hasRunningTimer) return@LaunchedEffect
        notifications.refresh()
        if (notifications.status.value == NotificationStatus.NotAsked) {
            notifications.markAsked()
            requestNotifications()
        } else if (exactAlarms.shouldAsk()) {
            explainExactAlarms = true
        }
    }

    if (explainExactAlarms) {
        val close = {
            exactAlarms.markAsked()
            explainExactAlarms = false
        }
        AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(Res.string.timer_exact_title)) },
            text = { Text(stringResource(Res.string.timer_exact_body)) },
            confirmButton = {
                TextButton(onClick = { close(); exactAlarms.openSystemSettings() }) {
                    Text(stringResource(Res.string.timer_exact_open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = close) { Text(stringResource(Res.string.timer_exact_not_now)) }
            },
        )
    }
}

/** The "Alarms & reminders" switch in system settings, off for new installs from Android 14 on. */
private class ExactAlarmAccess(private val context: Context) {

    private val prefs = context.getSharedPreferences("cook_timers", Context.MODE_PRIVATE)

    fun shouldAsk(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms() &&
        !prefs.getBoolean(KEY_ASKED, false)

    fun markAsked() = prefs.edit { putBoolean(KEY_ASKED, true) }

    fun openSystemSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val page = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())
        try {
            context.startActivity(page)
        } catch (_: ActivityNotFoundException) {
            // Some devices leave the page out; timers still ring there, only less punctually.
        }
    }

    private companion object {
        const val KEY_ASKED = "exact_alarms_asked"
    }
}
