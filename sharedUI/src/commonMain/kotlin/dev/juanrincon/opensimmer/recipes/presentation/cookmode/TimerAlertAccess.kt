package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.compose.runtime.Composable

/**
 * Asks for what a timer needs to be heard outside the app, once the first one is running. On
 * Android that is permission to notify and then to set exact alarms, each asked for only once;
 * desktop needs neither.
 */
@Composable
expect fun TimerAlertAccess(hasRunningTimer: Boolean)
