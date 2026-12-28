package dev.juanrincon.opensimmer.recipes.presentation.details.orbit

import dev.juanrincon.opensimmer.recipes.domain.model.RecipeMade
import dev.juanrincon.opensimmer.recipes.domain.model.Settings
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.orbit.ListFilter

sealed interface RecipeDetailsIntent {
    data object AddServing : RecipeDetailsIntent
    data object RemoveServing : RecipeDetailsIntent
    data object ToggleFavorite : RecipeDetailsIntent
    /** [rating] is a whole number of stars, or `null` to clear the user's rating. */
    data class SetRating(val rating: Double?) : RecipeDetailsIntent
    /** Pull-to-refresh: refetch the recipe now, even if the cached copy is still fresh. */
    data object Refresh : RecipeDetailsIntent
    data object ShowSettings : RecipeDetailsIntent
    data object DismissSettings : RecipeDetailsIntent
    data class UpdateSettings(val settings: Settings) : RecipeDetailsIntent

    data object RequestDelete : RecipeDetailsIntent
    data object DismissDelete : RecipeDetailsIntent
    data object ConfirmDelete : RecipeDetailsIntent

    data object MarkMadeToday : RecipeDetailsIntent
    /** Undo on the "Marked as made today" message, with what that message was about. */
    data class UndoMadeToday(val made: RecipeMade) : RecipeDetailsIntent

    data object RequestDuplicate : RecipeDetailsIntent
    data object DismissDuplicate : RecipeDetailsIntent
    data class DuplicateNameChanged(val name: String) : RecipeDetailsIntent
    data object ConfirmDuplicate : RecipeDetailsIntent

    data object OpenAddToList : RecipeDetailsIntent
    data object DismissAddToList : RecipeDetailsIntent
    data object AddToListBack : RecipeDetailsIntent
    data class AddToListFilterChanged(val filter: ListFilter) : RecipeDetailsIntent
    data class AddToListListChosen(val listId: String) : RecipeDetailsIntent
    /** Desktop dialog: pick an existing list without leaving the single-step dialog. */
    data class AddToListSelectExisting(val listId: String) : RecipeDetailsIntent
    /** Desktop dialog: pick "New list"; the name is entered in the same dialog. */
    data object AddToListSelectNew : RecipeDetailsIntent
    data object AddToListNewListClicked : RecipeDetailsIntent
    data class AddToListNameChanged(val name: String) : RecipeDetailsIntent
    data object AddToListNameConfirmed : RecipeDetailsIntent
    data object AddToListAddServing : RecipeDetailsIntent
    data object AddToListRemoveServing : RecipeDetailsIntent
    data class AddToListToggleIngredient(val index: Int) : RecipeDetailsIntent
    data object AddToListToggleAll : RecipeDetailsIntent
    data object AddToListConfirm : RecipeDetailsIntent
}
