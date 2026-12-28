package dev.juanrincon.opensimmer.welcome.presentation

import androidx.compose.runtime.Composable

/**
 * Returns a function that opens a sign-in page in the system browser. [onDismissed] is called when
 * the user is seen to come back while [awaiting] a callback; platforms that can't tell never call it.
 */
@Composable
internal expect fun rememberAuthBrowser(awaiting: Boolean, onDismissed: () -> Unit): (String) -> Unit
