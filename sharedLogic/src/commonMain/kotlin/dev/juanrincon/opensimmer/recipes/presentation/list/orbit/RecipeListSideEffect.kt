package dev.juanrincon.opensimmer.recipes.presentation.list.orbit

import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcut

sealed interface RecipeListSideEffect {
    data class CookbookSaved(val name: String, val cookbookId: String) : RecipeListSideEffect
    data object CookbookSaveFailed : RecipeListSideEffect
    /** Only [organizer] is on now; Undo puts [previous] back. See [RecipeListIntent.OnShowOnly]. */
    data class ShowingOnly(
        val group: OrganizerGroup,
        val organizer: Organizer,
        val leftCookbook: String?,
        val previous: RecipeFilters,
    ) : RecipeListSideEffect
    data object Shuffled : RecipeListSideEffect
    data class ShortcutRemoved(val index: Int, val shortcut: RecipeShortcut) : RecipeListSideEffect
    data object ShortcutPinned : RecipeListSideEffect
    /** A filter used often enough joined the row as [shortcut]; picked on [days] different days. */
    data class ShortcutLearned(val shortcut: RecipeShortcut, val days: Int) : RecipeListSideEffect
}
