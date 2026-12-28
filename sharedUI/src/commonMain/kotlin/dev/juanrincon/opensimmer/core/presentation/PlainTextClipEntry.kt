package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.ui.platform.ClipEntry

/**
 * A plain-text [ClipEntry] for [androidx.compose.ui.platform.Clipboard.setClipEntry]. Mark it
 * [sensitive] for secrets such as API tokens, so platforms that preview copied text hide it.
 */
expect fun plainTextClipEntry(text: String, sensitive: Boolean = false): ClipEntry

/** The text copied from anywhere on the device, or null when what was copied isn't text. */
expect fun ClipEntry.plainText(): String?
