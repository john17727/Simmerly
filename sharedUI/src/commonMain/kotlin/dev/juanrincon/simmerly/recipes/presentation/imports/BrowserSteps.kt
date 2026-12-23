package dev.juanrincon.simmerly.recipes.presentation.imports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.recipes.imports.domain.ImportFile
import dev.juanrincon.simmerly.theme.SimmerlyTheme

/**
 * Where no page can be opened inside the app (desktop): the page is saved from the person's own
 * browser and brought here, which sends the server the same HTML.
 */
@Composable
internal fun BrowserSteps(
    url: String,
    onPage: (ImportFile) -> Unit,
    onProblem: (String) -> Unit,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val pick = rememberSavedPagePicker(onPage, onProblem)
    ImportScaffold(
        title = "Get it from your browser",
        onBack = onBack,
        onClose = onClose,
        dismissLabel = "Back",
        snackbar = snackbar,
        modifier = modifier,
    ) {
        SourceCard(linkText(url)) {
            OutlinedButton(
                onClick = { runCatching { uriHandler.openUri(url) }.onFailure { onProblem("Couldn’t open your browser.") } },
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(18.dp))
                Text("Open page")
            }
        }
        BrowserStep(1, "Open the page and check you can see the recipe") {
            StepNote("Sign in or close pop-ups if the site asks.")
        }
        BrowserStep(2, "Save the page") {
            StepNote("Press $SHORTCUT_KEY S in your browser. In Safari, pick Page Source as the format.")
        }
        BrowserStep(3, "Bring the saved page here") {
            DropTile(Icons.Outlined.UploadFile, "Drop it anywhere on this window, or", "choose the file", pick)
        }
    }
}

@Composable
private fun BrowserStep(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp).background(scheme.primaryContainer, CircleShape)) {
            Text("$number", style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f).padding(top = 2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun StepNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Preview
@Composable
private fun BrowserStepsPreview() = SimmerlyTheme {
    BrowserSteps("https://www.example.org/family-lasagna", {}, {}, SnackbarHostState(), {}, {})
}
