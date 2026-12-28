package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import io.github.vinceglb.filekit.PlatformFile
import java.awt.datatransfer.DataFlavor
import java.io.File

internal actual val DESKTOP_IMPORT: Boolean = true

internal actual val SHORTCUT_KEY: String =
    if (System.getProperty("os.name").startsWith("Mac", ignoreCase = true)) "⌘" else "Ctrl"

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun Modifier.externalDropTarget(
    enabled: Boolean,
    onHover: (Boolean) -> Unit,
    onDrop: (files: List<PlatformFile>, text: String?) -> Unit,
): Modifier {
    val isEnabled by rememberUpdatedState(enabled)
    val hover by rememberUpdatedState(onHover)
    val drop by rememberUpdatedState(onDrop)
    val target = remember {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) = hover(true)
            override fun onExited(event: DragAndDropEvent) = hover(false)
            override fun onEnded(event: DragAndDropEvent) = hover(false)
            override fun onDrop(event: DragAndDropEvent): Boolean {
                hover(false)
                val files = event.data<List<*>>(DataFlavor.javaFileListFlavor).orEmpty().filterIsInstance<File>()
                val text = event.data<String>(DataFlavor.stringFlavor)
                if (files.isEmpty() && text.isNullOrBlank()) return false
                drop(files.map { PlatformFile(it) }, text)
                return true
            }
        }
    }
    return dragAndDropTarget(
        shouldStartDragAndDrop = {
            isEnabled && FLAVORS.any { flavor -> it.awtTransferable.isDataFlavorSupported(flavor) }
        },
        target = target,
    )
}

private val FLAVORS = listOf(DataFlavor.javaFileListFlavor, DataFlavor.stringFlavor)

/** What was dragged, or null when the other app doesn't offer it as [flavor] after all. */
@OptIn(ExperimentalComposeUiApi::class)
private inline fun <reified T> DragAndDropEvent.data(flavor: DataFlavor): T? =
    runCatching { awtTransferable.getTransferData(flavor) as? T }.getOrNull()
