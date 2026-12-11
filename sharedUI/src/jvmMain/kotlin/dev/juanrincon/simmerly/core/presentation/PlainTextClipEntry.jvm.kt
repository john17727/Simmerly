package dev.juanrincon.simmerly.core.presentation

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import java.awt.datatransfer.StringSelection

/** Desktop clipboards have no notion of sensitive content, so [sensitive] is ignored. */
@OptIn(ExperimentalComposeUiApi::class) // The only way to build a desktop ClipEntry.
actual fun plainTextClipEntry(text: String, sensitive: Boolean): ClipEntry = ClipEntry(StringSelection(text))
