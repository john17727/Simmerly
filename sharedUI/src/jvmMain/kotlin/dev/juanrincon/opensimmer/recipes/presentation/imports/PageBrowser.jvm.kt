package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The JVM has no web view: pages open in the person's own browser instead. */
internal actual val PAGE_BROWSER_SUPPORTED: Boolean = false

@Composable
internal actual fun PageBrowser(state: PageBrowserState, modifier: Modifier) = Unit
