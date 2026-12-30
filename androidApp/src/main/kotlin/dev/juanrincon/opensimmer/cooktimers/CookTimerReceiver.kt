package dev.juanrincon.opensimmer.cooktimers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** A cook timer's alarm going off. */
class CookTimerReceiver : BroadcastReceiver(), KoinComponent {

    private val alerts: AndroidCookTimerAlerts by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        alerts.onAlarm(id, intent.getStringExtra(EXTRA_LABEL).orEmpty())
    }

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_LABEL = "label"
    }
}
