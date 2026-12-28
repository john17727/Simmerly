package dev.juanrincon.opensimmer.welcome.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalUriHandler

@Composable
internal actual fun rememberAuthBrowser(awaiting: Boolean, onDismissed: () -> Unit): (String) -> Unit {
    val uriHandler = LocalUriHandler.current
    val dismissed by rememberUpdatedState(onDismissed)
    // A browser window closing is invisible from here; the loopback listener times out instead.
    return { url -> runCatching { uriHandler.openUri(url) }.onFailure { dismissed() } }
}
