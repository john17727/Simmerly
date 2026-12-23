package dev.juanrincon.simmerly.recipes.presentation.imports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.BackHandler
import dev.juanrincon.simmerly.core.presentation.navigation.isRecipeLibraryWidth
import dev.juanrincon.simmerly.recipes.imports.domain.ImportLinks
import kotlinx.coroutines.launch

/** The recipe's page, opened on this device. Importing sends the server what is on screen. */
@Composable
internal fun ImportBrowserScreen(
    url: String,
    canImport: Boolean,
    onImport: (html: String, url: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Rotating rebuilds the page, which should come back where the person had got to.
    var lastUrl by rememberSaveable { mutableStateOf(url) }
    val browser = remember { PageBrowserState(lastUrl) }
    LaunchedEffect(browser.url) { lastUrl = browser.url }
    var capturing by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val wide = isRecipeLibraryWidth()
    val importPage = {
        capturing = true
        browser.onCapture { html ->
            capturing = false
            if (html != null) onImport(html, browser.url)
            else scope.launch { snackbar.showSnackbar("Couldn’t read this page. Reload it and try again.") }
        }
    }
    val hint = "Sign in or close pop-ups first if the site asks. Import when you can see the recipe."
    BackHandler { if (browser.canGoBack) browser.onGoBack() else onClose() }
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (browser.url.startsWith("https://", ignoreCase = true)) {
                            Icon(Icons.Outlined.Lock, contentDescription = "Secure connection", modifier = Modifier.size(16.dp))
                        }
                        Text(
                            ImportLinks.display(browser.url).substringBefore('/').substringBefore('?'),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.StartEllipsis,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Close page") } },
                actions = {
                    IconButton(onClick = { browser.onReload() }) { Icon(Icons.Default.Refresh, contentDescription = "Reload page") }
                    // Up here on wide windows, near the thumb that holds them.
                    if (wide) Button(
                        onClick = importPage,
                        enabled = canImport && !capturing,
                        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                        modifier = Modifier.padding(start = 4.dp, end = 12.dp),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
                        Text("Import this page")
                    }
                },
            )
        },
        bottomBar = {
            if (!wide) ImportFooter {
                FooterNote(null, hint)
                PrimaryAction("Import this page", importPage, icon = Icons.Outlined.Download, enabled = canImport && !capturing)
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (wide) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    SmallText(hint)
                }
            }
            Box(Modifier.weight(1f)) {
                PageBrowser(browser, Modifier.fillMaxSize())
                if (browser.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth()) else HorizontalDivider()
            }
        }
    }
}
