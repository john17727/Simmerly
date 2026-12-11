package dev.juanrincon.simmerly

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.NotificationManagerCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import dev.juanrincon.simmerly.auth.domain.AuthRepository
import dev.juanrincon.simmerly.auth.data.AppSchemeRedirectReceiver
import dev.juanrincon.simmerly.auth.domain.AuthState
import dev.juanrincon.simmerly.auth.domain.OAuthRedirectReceiver
import dev.juanrincon.simmerly.core.presentation.navigation.PendingDeepLinks
import dev.juanrincon.simmerly.reminders.ReminderLinks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val authRepository: AuthRepository by inject()
    private val redirectReceiver: OAuthRedirectReceiver by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A restored activity still carries the intent it was first started with.
        if (savedInstanceState == null) deliverRedirect(intent)

        var keepSplash = true
        splashScreen.setKeepOnScreenCondition { keepSplash }
        lifecycleScope.launch {
            authRepository.observeAuthState().first { it != AuthState.Loading }
            keepSplash = false
        }

        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deliverRedirect(intent)
    }

    private fun deliverRedirect(intent: Intent) {
        val url = intent.dataString ?: return
        if (url.startsWith(AppSchemeRedirectReceiver.REDIRECT_URI)) {
            redirectReceiver.deliver(url)
            return
        }
        // A tapped reminder or one of its actions; actions don't dismiss the notification themselves.
        intent.data?.let(ReminderLinks::notificationId)?.let { NotificationManagerCompat.from(this).cancel(it) }
        // The app shell matches the link against its Navigation 3 deep links once it's showing.
        PendingDeepLinks.send(url)
    }
}
