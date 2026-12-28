package dev.juanrincon.opensimmer.recipes.presentation.edit

import androidx.compose.ui.Modifier

/** Pictures come in through the photo menu on Android; there's no file manager to drag from. */
internal actual val PHOTO_DROP_SUPPORTED: Boolean = false

internal actual fun Modifier.photoDropTarget(onDrop: (bytes: ByteArray, extension: String) -> Unit): Modifier = this
