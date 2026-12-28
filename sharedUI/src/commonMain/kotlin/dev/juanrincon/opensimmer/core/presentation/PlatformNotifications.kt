package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable

/** Whether the device shows times as 24-hour ("18:30") rather than "6:30 PM". */
@Composable
expect fun rememberIs24HourClock(): Boolean

/**
 * Returns a function that shows the system "allow notifications" prompt where one exists (Android
 * 13+), then calls [onResult] with whether they're allowed. Elsewhere it reports true at once.
 */
@Composable
expect fun rememberNotificationPermissionRequest(onResult: (Boolean) -> Unit): () -> Unit
