package dev.juanrincon.simmerly.recipes.presentation.list.orbit

import dev.juanrincon.simmerly.recipes.domain.query.RecipeShortcut

sealed interface RecipeListSideEffect {
    data class CookbookSaved(val name: String, val cookbookId: String) : RecipeListSideEffect
    data object CookbookSaveFailed : RecipeListSideEffect
    data object Shuffled : RecipeListSideEffect
    data class ShortcutRemoved(val index: Int, val shortcut: RecipeShortcut) : RecipeListSideEffect
    data object ShortcutPinned : RecipeListSideEffect
}
