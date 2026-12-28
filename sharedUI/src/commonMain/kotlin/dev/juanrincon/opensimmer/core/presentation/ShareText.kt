package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable

/**
 * Opens the system share sheet for a piece of text, titled [chooserTitle] where the platform shows
 * one. Null where there is no share sheet (desktop), in which case the share button is hidden.
 */
@Composable
expect fun rememberShareText(chooserTitle: String): ((String) -> Unit)?
