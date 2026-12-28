package dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit

import dev.juanrincon.opensimmer.core.presentation.UiText

sealed interface CookModeSideEffect {
    data object Exit : CookModeSideEffect
    data class ShowMessage(val message: UiText) : CookModeSideEffect
    data class TimerFinished(val timerId: String) : CookModeSideEffect
}
