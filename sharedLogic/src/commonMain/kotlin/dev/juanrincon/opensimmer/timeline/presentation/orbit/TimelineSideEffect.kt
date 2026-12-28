package dev.juanrincon.opensimmer.timeline.presentation.orbit

import dev.juanrincon.opensimmer.core.presentation.UiText

sealed interface TimelineSideEffect {
    data class ShowMessage(val message: UiText) : TimelineSideEffect
}
