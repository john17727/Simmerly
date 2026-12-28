package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** Whether [PageBrowser] can show a page here. */
internal expect val PAGE_BROWSER_SUPPORTED: Boolean

/** What the page browser shows, and the ways to drive it from the bars around it. */
internal class PageBrowserState(startUrl: String) {
    /** The page on screen, which moves on as links are followed. */
    var url by mutableStateOf(startUrl)
    var isLoading by mutableStateOf(true)
    var canGoBack by mutableStateOf(false)

    var onReload: () -> Unit = {}
    var onGoBack: () -> Unit = {}

    /** Hands over the page's HTML as it is on screen now, or null when it can't be read. */
    var onCapture: ((String?) -> Unit) -> Unit = { it(null) }
}

/** A web page opened on this device, for sites that turn the server away or need signing in. */
@Composable
internal expect fun PageBrowser(state: PageBrowserState, modifier: Modifier = Modifier)
