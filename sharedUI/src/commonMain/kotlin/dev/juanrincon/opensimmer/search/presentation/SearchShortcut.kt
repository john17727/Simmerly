package dev.juanrincon.opensimmer.search.presentation

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Ctrl K, or ⌘K on a Mac. */
fun KeyEvent.isSearchShortcut(): Boolean =
    type == KeyEventType.KeyDown && key == Key.K && (isCtrlPressed || isMetaPressed)

/**
 * The search shortcut, passed on by the desktop window. A screen only hears keys while something in
 * it has the focus, and right after a tab opens nothing does.
 */
object SearchShortcut {
    private val pressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val presses: SharedFlow<Unit> = pressed.asSharedFlow()

    fun press() {
        pressed.tryEmit(Unit)
    }
}
