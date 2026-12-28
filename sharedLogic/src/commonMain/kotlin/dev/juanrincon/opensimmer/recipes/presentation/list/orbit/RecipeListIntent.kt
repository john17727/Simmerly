package dev.juanrincon.opensimmer.recipes.presentation.list.orbit

import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcut
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey

sealed interface RecipeListIntent {
    data class OnFavoriteToggled(val recipeId: String, val favorite: Boolean) : RecipeListIntent
    /** [rating] is a whole number of stars, or `null` to clear the user's rating. */
    data class OnRatingChanged(val recipeId: String, val rating: Double?) : RecipeListIntent
    /** Loads the next page; ignored while a load is running or once the end is reached. */
    data object OnLoadMore : RecipeListIntent
    /** Pull to refresh. Under "Surprise me" it shuffles instead. */
    data object OnRefresh : RecipeListIntent
    data class OnSearchQueryChanged(val query: String) : RecipeListIntent

    // Sort
    /** Picking the selected key again keeps its direction; another key starts at its default. */
    data class OnSortPicked(val key: RecipeSortKey) : RecipeListIntent
    data class OnSortDirectionPicked(val reversed: Boolean) : RecipeListIntent
    data object OnShuffle : RecipeListIntent

    // Filters
    /** [fromSheet]: set on the Filters sheet (or a picker), which is what shortcuts learn from. */
    data class OnFiltersChanged(val filters: RecipeFilters, val fromSheet: Boolean = false) : RecipeListIntent
    data class OnOrganizerToggled(
        val group: OrganizerGroup,
        val organizer: Organizer,
        val fromSheet: Boolean = false,
    ) : RecipeListIntent
    data class OnMatchAllChanged(val group: OrganizerGroup, val matchAll: Boolean) : RecipeListIntent
    data class OnGroupCleared(val group: OrganizerGroup) : RecipeListIntent
    data object OnClearFilters : RecipeListIntent
    /**
     * A category or tag tapped on a recipe: [organizer] becomes the only filter, so filters left on
     * from before can't empty the list. [leftCookbook] is the name of a cookbook this closed.
     */
    data class OnShowOnly(
        val group: OrganizerGroup,
        val organizer: Organizer,
        val leftCookbook: String?,
    ) : RecipeListIntent
    data class OnFoodSearchChanged(val query: String) : RecipeListIntent

    // Shortcuts
    data class OnShortcutTapped(val key: String) : RecipeListIntent
    /** [fromMenu]: the long-press menu, which confirms a pin with a message. */
    data class OnShortcutPinToggled(val key: String, val fromMenu: Boolean) : RecipeListIntent
    /** [fromMenu]: the long-press menu, which offers Undo. */
    data class OnShortcutRemoved(val key: String, val fromMenu: Boolean) : RecipeListIntent
    data class OnShortcutRestored(val index: Int, val shortcut: RecipeShortcut) : RecipeListIntent
    data object OnShortcutsReset : RecipeListIntent
    data object OnAutoShortcutsToggled : RecipeListIntent

    data class OnSaveAsCookbook(val name: String) : RecipeListIntent
}
