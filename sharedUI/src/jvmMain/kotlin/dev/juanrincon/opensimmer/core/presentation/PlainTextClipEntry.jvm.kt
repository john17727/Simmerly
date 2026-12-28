package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable

/** Desktop clipboards have no notion of sensitive content, so [sensitive] is ignored. */
@OptIn(ExperimentalComposeUiApi::class) // The only way to build a desktop ClipEntry.
actual fun plainTextClipEntry(text: String, sensitive: Boolean): ClipEntry = ClipEntry(StringSelection(text))

@OptIn(ExperimentalComposeUiApi::class)
actual fun ClipEntry.plainText(): String? {
    val copied = nativeClipEntry as? Transferable ?: return null
    if (!copied.isDataFlavorSupported(DataFlavor.stringFlavor)) return null
    // Another program owns what was copied and may be gone by now.
    return runCatching { copied.getTransferData(DataFlavor.stringFlavor) as? String }.getOrNull()
}
