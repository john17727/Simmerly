package dev.juanrincon.opensimmer.cookbooks.presentation.orbit

import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook

/** The shelf on Recipes and the All cookbooks screen. */
data class CookbooksState(
    /** The user's household's cookbooks, in their order (the draft order while reordering). */
    val mine: List<Cookbook> = emptyList(),
    /** Other households' cookbooks: view and copy only. */
    val others: List<Cookbook> = emptyList(),
    val isReordering: Boolean = false,
    /** False until the cache has been read once, so an empty shelf doesn't flash in. */
    val loaded: Boolean = false,
) {
    val isEmpty: Boolean get() = mine.isEmpty() && others.isEmpty()

    /** The shelf: the user's own first, then other households'. */
    val shelf: List<Cookbook> get() = mine + others
}

sealed interface CookbooksIntent {
    data object OnRefresh : CookbooksIntent
    /** The screen is being looked at again: picks up other devices' changes once the list is stale. */
    data object OnResumed : CookbooksIntent
    data object OnStartReorder : CookbooksIntent
    /** Moves one of the user's cookbooks [by] places (negative is up) in the draft order. */
    data class OnMove(val id: String, val by: Int) : CookbooksIntent
    data object OnDoneReorder : CookbooksIntent
    /** Undo on the "Deleted" snackbar. */
    data class OnUndoDelete(val id: String) : CookbooksIntent
    /** The "Deleted" snackbar ended without Undo: the server is told now. */
    data class OnCommitDelete(val id: String) : CookbooksIntent
}

sealed interface CookbooksSideEffect {
    data object OrderSaved : CookbooksSideEffect
    data object OrderSaveFailed : CookbooksSideEffect
    data object DeleteFailed : CookbooksSideEffect
}
