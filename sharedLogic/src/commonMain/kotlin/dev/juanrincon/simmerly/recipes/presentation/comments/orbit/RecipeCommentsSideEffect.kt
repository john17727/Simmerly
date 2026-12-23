package dev.juanrincon.simmerly.recipes.presentation.comments.orbit

import dev.juanrincon.simmerly.core.presentation.UiText

sealed interface RecipeCommentsSideEffect {
    data class ShowMessage(val message: UiText) : RecipeCommentsSideEffect
}
