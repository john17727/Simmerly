package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** Whether this device can give haptic feedback; desktop windows can't, so the setting is hidden. */
expect val supportsHaptics: Boolean

/** Profile's "Haptic feedback" switch, provided by `OpenSimmerTheme`. */
val LocalHapticsEnabled = compositionLocalOf { true }

/**
 * The app's haptic vocabulary, so every screen buzzes the same way for the same kind of action
 * and all of it goes quiet when the user turns haptics off. On desktop the platform feedback is a
 * no-op already.
 */
@Immutable
class AppHaptics internal constructor(
    private val feedback: HapticFeedback,
    private val enabled: Boolean,
) {
    /** A switch, checkbox or chip changed; [on] is its new value. */
    fun toggle(on: Boolean) = perform(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)

    /** A small step: a segmented choice, a stepper, the next cook step. */
    fun tick() = perform(HapticFeedbackType.SegmentTick)

    /** Something finished or went through, e.g. a timer ran out or "Check all". */
    fun confirm() = perform(HapticFeedbackType.Confirm)

    /** A long-press menu opened. */
    fun longPress() = perform(HapticFeedbackType.LongPress)

    /** A swipe crossed the point where letting go will act. */
    fun swipeThreshold() = perform(HapticFeedbackType.GestureThresholdActivate)

    private fun perform(type: HapticFeedbackType) {
        if (enabled) feedback.performHapticFeedback(type)
    }
}

@Composable
fun rememberAppHaptics(): AppHaptics {
    val feedback = LocalHapticFeedback.current
    val enabled = LocalHapticsEnabled.current
    return remember(feedback, enabled) { AppHaptics(feedback, enabled) }
}
