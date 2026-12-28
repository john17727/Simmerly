package dev.juanrincon.opensimmer.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import dev.juanrincon.opensimmer.reminders.domain.ReminderKind
import dev.juanrincon.opensimmer.reminders.domain.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.Calendar
import kotlin.time.Duration.Companion.seconds

/**
 * A reminder's alarm going off: words the notification from what's saved now, posts it, then sets
 * the next alarm. Also sets every alarm again after a reboot, an app update or a clock change.
 */
class ReminderReceiver : BroadcastReceiver(), KoinComponent {

    private val reminders: Reminders by inject()
    private val notifier: ReminderNotifier by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val kind = if (intent.action == ACTION_FIRE) {
            intent.getStringExtra(EXTRA_KIND)?.let { name -> ReminderKind.entries.firstOrNull { it.name == name } }
        } else null
        val pending = goAsync()
        scope.launch {
            try {
                // A receiver gets about ten seconds; leave room for the reschedule.
                withTimeoutOrNull(WORK_TIMEOUT) {
                    if (kind != null) {
                        val timeFormat = DateFormat.getTimeFormat(context)
                        val content = reminders.content(kind) { time ->
                            val calendar = Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, time.hour)
                                set(Calendar.MINUTE, time.minute)
                            }
                            timeFormat.format(calendar.time)
                        }
                        if (content != null) notifier.post(content)
                    }
                }
                reminders.reschedule()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "dev.juanrincon.opensimmer.action.REMINDER"
        const val EXTRA_KIND = "kind"
        private val WORK_TIMEOUT = 8.seconds
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
