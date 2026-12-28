package dev.juanrincon.opensimmer.recipes.presentation.comments.orbit

import dev.juanrincon.opensimmer.core.presentation.UiText

sealed interface RecipeCommentsSideEffect {
    data class ShowMessage(val message: UiText) : RecipeCommentsSideEffect
}
