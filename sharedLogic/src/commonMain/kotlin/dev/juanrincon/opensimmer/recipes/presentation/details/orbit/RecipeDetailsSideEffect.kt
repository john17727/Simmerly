package dev.juanrincon.opensimmer.recipes.presentation.details.orbit

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeMade

sealed interface RecipeDetailsSideEffect {
    data class ShowMessage(val message: UiText) : RecipeDetailsSideEffect

    /** The recipe was deleted; the screen should leave the now-gone recipe. */
    data object RecipeDeleted : RecipeDetailsSideEffect

    /** Marked as made today; the screen offers an Undo that sends [made] back. */
    data class MarkedMade(val message: UiText, val made: RecipeMade) : RecipeDetailsSideEffect

    /** The copy exists; the screen should open [recipeId]. */
    data class RecipeDuplicated(val recipeId: String) : RecipeDetailsSideEffect

    /** Items were added; the screen offers a "View list" action for [listId]. */
    data class ItemsAdded(val message: UiText, val listId: String) : RecipeDetailsSideEffect
}
