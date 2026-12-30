package dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit

import dev.juanrincon.opensimmer.core.presentation.UiText

sealed interface CookModeSideEffect {
    /** The cook was saved, so it's over: see [dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookSession.finish]. */
    data object Exit : CookModeSideEffect
    data class ShowMessage(val message: UiText) : CookModeSideEffect
    data class TimerFinished(val timerId: String) : CookModeSideEffect
}
