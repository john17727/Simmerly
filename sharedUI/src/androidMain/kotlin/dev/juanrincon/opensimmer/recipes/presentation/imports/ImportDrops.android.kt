package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.vinceglb.filekit.PlatformFile

internal actual val DESKTOP_IMPORT: Boolean = false

internal actual val SHORTCUT_KEY: String = "Ctrl"

/** On Android, things come in through the pickers and the share sheet instead. */
@Composable
internal actual fun Modifier.externalDropTarget(
    enabled: Boolean,
    onHover: (Boolean) -> Unit,
    onDrop: (files: List<PlatformFile>, text: String?) -> Unit,
): Modifier = this
