package dev.juanrincon.opensimmer.welcome.presentation

import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
internal actual fun rememberAuthBrowser(awaiting: Boolean, onDismissed: () -> Unit): (String) -> Unit {
    val context = LocalContext.current
    val isAwaiting by rememberUpdatedState(awaiting)
    val dismissed by rememberUpdatedState(onDismissed)
    // A closed Custom Tab reports nothing: all there is to see is the app coming back to the front.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (isAwaiting) dismissed()
    }
    return { url ->
        // Throws when the device has no browser at all.
        runCatching { CustomTabsIntent.Builder().build().launchUrl(context, url.toUri()) }
            .onFailure { dismissed() }
    }
}
