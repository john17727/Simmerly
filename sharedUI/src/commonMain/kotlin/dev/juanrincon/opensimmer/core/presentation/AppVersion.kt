package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable

/** The app's own version name, e.g. "1.0". */
@Composable
expect fun rememberAppVersion(): String
