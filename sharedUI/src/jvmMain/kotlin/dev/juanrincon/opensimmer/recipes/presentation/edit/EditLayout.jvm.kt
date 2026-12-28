package dev.juanrincon.opensimmer.recipes.presentation.edit

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.runtime.remember
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import java.awt.datatransfer.DataFlavor
import java.io.File

private val PICTURE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "heic")

internal actual val PHOTO_DROP_SUPPORTED: Boolean = true

/** A picture file dragged in from Finder or Explorer becomes the recipe's new photo. */
@OptIn(ExperimentalComposeUiApi::class)
internal actual fun Modifier.photoDropTarget(onDrop: (bytes: ByteArray, extension: String) -> Unit): Modifier = composed {
    val target = remember(onDrop) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val file = event.pictureFile() ?: return false
                onDrop(file.readBytes(), file.extension.lowercase())
                return true
            }
        }
    }
    dragAndDropTarget(
        shouldStartDragAndDrop = { it.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor) },
        target = target,
    )
}

@OptIn(ExperimentalComposeUiApi::class)
private fun DragAndDropEvent.pictureFile(): File? = runCatching {
    (awtTransferable.getTransferData(DataFlavor.javaFileListFlavor) as List<*>)
        .filterIsInstance<File>()
        .firstOrNull { it.extension.lowercase() in PICTURE_EXTENSIONS }
}.getOrNull()
