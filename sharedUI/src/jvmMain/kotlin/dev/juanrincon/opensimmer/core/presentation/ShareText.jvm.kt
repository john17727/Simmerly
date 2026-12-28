package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable

/** Desktop has no share sheet; the link can still be copied. */
@Composable
actual fun rememberShareText(chooserTitle: String): ((String) -> Unit)? = null
