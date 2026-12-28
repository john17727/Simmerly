package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportDrop
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportLinks
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.extension
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.import_a_link_photos_of_one_recipe
import opensimmer.shared.generated.resources.import_drop_to_import
import opensimmer.shared.generated.resources.import_no_link_dropped
import opensimmer.shared.generated.resources.import_unsupported_file
import opensimmer.shared.generated.resources.import_you_can_check_it_before_anything

/** Desktop: things are dragged and pasted in from other windows, and there's always a keyboard. */
internal expect val DESKTOP_IMPORT: Boolean

/** The key held for shortcuts: "Ctrl", or "⌘" on a Mac. */
internal expect val SHORTCUT_KEY: String

/**
 * Takes files or text dragged in from another app (desktop only; elsewhere it does nothing).
 * [onHover] says whether something that could be dropped is over it.
 */
@Composable
internal expect fun Modifier.externalDropTarget(
    enabled: Boolean,
    onHover: (Boolean) -> Unit,
    onDrop: (files: List<PlatformFile>, text: String?) -> Unit,
): Modifier

/** Turns what is dropped here into something to import, or tells [onProblem] why it can't be. */
@Composable
internal fun Modifier.importDropTarget(
    onDrop: (ImportDrop) -> Unit,
    onProblem: (String) -> Unit,
    enabled: Boolean = true,
    onHover: (Boolean) -> Unit = {},
): Modifier {
    val scope = rememberCoroutineScope()
    return externalDropTarget(enabled, onHover) { files, text ->
        scope.launch { readDrop(files, text, onProblem)?.let(onDrop) }
    }
}

private suspend fun readDrop(files: List<PlatformFile>, text: String?, onProblem: (String) -> Unit): ImportDrop? {
    // Several photos are pages of one recipe; of other files, only one can be read at a time.
    val photos = files.filter { it.extension.lowercase() in PHOTO_EXTENSIONS }
    if (photos.isNotEmpty()) {
        return photos.mapNotNull { it.toImportFile(onProblem) }.takeIf { it.isNotEmpty() }?.let(ImportDrop::Photos)
    }
    val document = files.firstOrNull { it.extension.lowercase() in DOCUMENT_EXTENSIONS }
    if (document != null) return document.toImportFile(onProblem)?.let(ImportDrop::Document)
    val link = text?.let(ImportLinks::first)
    if (link == null) {
        onProblem(
            if (files.isEmpty()) getString(Res.string.import_no_link_dropped)
            else getString(Res.string.import_unsupported_file)
        )
    }
    return link?.let(ImportDrop::Link)
}

private val PHOTO_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "heic")

/** The whole window: things dropped anywhere on it start an import. */
@Composable
internal fun ImportDropArea(
    enabled: Boolean,
    onDrop: (ImportDrop) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var hovering by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(
        modifier.importDropTarget(
            onDrop = onDrop,
            onProblem = { scope.launch { snackbar.showSnackbar(it) } },
            enabled = enabled,
            onHover = { hovering = it },
        ),
    ) {
        content()
        if (hovering) DropOverlay()
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }
}

/** Covers the window while something is dragged over it. */
@Composable
internal fun DropOverlay(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(scheme.scrim.copy(alpha = 0.4f)).padding(16.dp)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = scheme.primaryContainer.copy(alpha = 0.4f).compositeOver(scheme.surface),
            modifier = Modifier.fillMaxSize().dashedBorder(scheme.primary, radius = 28.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                modifier = Modifier.padding(24.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(96.dp).background(scheme.primaryContainer, CircleShape),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(44.dp))
                }
                Text(stringResource(Res.string.import_drop_to_import), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
                Text(
                    stringResource(Res.string.import_a_link_photos_of_one_recipe),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(Res.string.import_you_can_check_it_before_anything),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Preview
@Composable
private fun DropOverlayPreview() = OpenSimmerTheme { DropOverlay() }
