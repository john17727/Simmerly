package dev.juanrincon.opensimmer.recipes.presentation.imports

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
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportFile
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_back
import opensimmer.shared.generated.resources.import_bring_the_saved_page_here
import opensimmer.shared.generated.resources.import_browser_failed
import opensimmer.shared.generated.resources.import_choose_the_file
import opensimmer.shared.generated.resources.import_drop_it_anywhere_on_this_window
import opensimmer.shared.generated.resources.import_get_it_from_your_browser
import opensimmer.shared.generated.resources.import_open_page
import opensimmer.shared.generated.resources.import_open_the_page_and_check_you
import opensimmer.shared.generated.resources.import_press_s_in_your_browser_in
import opensimmer.shared.generated.resources.import_save_the_page
import opensimmer.shared.generated.resources.import_sign_in_or_close_pop_ups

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
    val noBrowser = stringResource(Res.string.import_browser_failed)
    val pick = rememberSavedPagePicker(onPage, onProblem)
    ImportScaffold(
        title = stringResource(Res.string.import_get_it_from_your_browser),
        onBack = onBack,
        onClose = onClose,
        dismissLabel = stringResource(Res.string.common_back),
        snackbar = snackbar,
        modifier = modifier,
    ) {
        SourceCard(linkText(url)) {
            OutlinedButton(
                onClick = { runCatching { uriHandler.openUri(url) }.onFailure { onProblem(noBrowser) } },
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(18.dp))
                Text(stringResource(Res.string.import_open_page))
            }
        }
        BrowserStep(1, stringResource(Res.string.import_open_the_page_and_check_you)) {
            StepNote(stringResource(Res.string.import_sign_in_or_close_pop_ups))
        }
        BrowserStep(2, stringResource(Res.string.import_save_the_page)) {
            StepNote(stringResource(Res.string.import_press_s_in_your_browser_in, SHORTCUT_KEY))
        }
        BrowserStep(3, stringResource(Res.string.import_bring_the_saved_page_here)) {
            DropTile(Icons.Outlined.UploadFile, stringResource(Res.string.import_drop_it_anywhere_on_this_window), stringResource(Res.string.import_choose_the_file), pick)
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
private fun BrowserStepsPreview() = OpenSimmerTheme {
    BrowserSteps("https://www.example.org/family-lasagna", {}, {}, SnackbarHostState(), {}, {})
}
