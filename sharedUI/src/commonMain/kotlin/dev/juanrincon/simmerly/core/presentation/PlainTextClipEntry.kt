package dev.juanrincon.simmerly.core.presentation

import androidx.compose.ui.platform.ClipEntry

/**
 * A plain-text [ClipEntry] for [androidx.compose.ui.platform.Clipboard.setClipEntry]. Mark it
 * [sensitive] for secrets such as API tokens, so platforms that preview copied text hide it.
 */
expect fun plainTextClipEntry(text: String, sensitive: Boolean = false): ClipEntry
