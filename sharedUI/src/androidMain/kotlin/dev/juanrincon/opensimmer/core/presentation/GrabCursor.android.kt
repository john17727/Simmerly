package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.ui.input.pointer.PointerIcon
import android.view.PointerIcon as AndroidPointerIcon

internal actual val GrabPointerIcon: PointerIcon = PointerIcon(AndroidPointerIcon.TYPE_GRAB)

internal actual val GrabbingPointerIcon: PointerIcon = PointerIcon(AndroidPointerIcon.TYPE_GRABBING)
