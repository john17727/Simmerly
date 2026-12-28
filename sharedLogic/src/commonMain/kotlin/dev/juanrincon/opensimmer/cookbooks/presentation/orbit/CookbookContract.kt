package dev.juanrincon.opensimmer.cookbooks.presentation.orbit

import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters

/** One cookbook's header, menu and edits. Its recipes come from a cookbook-scoped recipe list. */
data class CookbookState(
    /** Null until read from the cache, and again once it's gone (deleted elsewhere). */
    val cookbook: Cookbook? = null,
    val loaded: Boolean = false,
    val isSaving: Boolean = false,
)

sealed interface CookbookIntent {
    data class OnSaveDetails(val name: String, val description: String, val public: Boolean) : CookbookIntent
    /** Save on Change filters. */
    data class OnSaveFilters(val filters: RecipeFilters) : CookbookIntent
    /** Hides it at once; the screen it goes back to offers Undo, then commits. */
    data object OnDelete : CookbookIntent
    /** Make a copy for my household, from another household's cookbook. */
    data object OnCopy : CookbookIntent
    data object OnEditInMealie : CookbookIntent
    /** The cookbook's page in Mealie, which anyone can open when it's public. */
    data object OnCopyPublicLink : CookbookIntent
}

sealed interface CookbookSideEffect {
    data object DetailsSaved : CookbookSideEffect
    data object FiltersSaved : CookbookSideEffect
    data object SaveFailed : CookbookSideEffect
    data class Deleted(val id: String, val name: String) : CookbookSideEffect
    data class Copied(val id: String, val name: String) : CookbookSideEffect
    data object CopyFailed : CookbookSideEffect
    data class OpenUrl(val url: String) : CookbookSideEffect
    data class CopyLink(val url: String) : CookbookSideEffect
    data object MealieUnreachable : CookbookSideEffect
}
