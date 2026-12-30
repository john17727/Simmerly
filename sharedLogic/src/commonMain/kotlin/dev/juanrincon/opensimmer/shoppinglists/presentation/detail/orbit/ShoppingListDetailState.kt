package dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.FoodOptionUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ItemEditorUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ItemGrouping
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ItemSectionUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.LinkedRecipeUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ShoppingItemUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.UnitOptionUi

data class ShoppingListDetailState(
    val isLoading: Boolean = true,
    /** A refresh is running over a list that is already on screen. */
    val isRefreshing: Boolean = false,
    val error: UiText? = null,
    /** `null` until the list has loaded. */
    val name: UiText? = null,
    val remainingCount: Int = 0,
    val checkedCount: Int = 0,
    val progress: Float = 0f,
    val linkedRecipes: List<LinkedRecipeUi> = emptyList(),
    val grouping: ItemGrouping = ItemGrouping.ByAisle,
    /** The items grouped by [grouping]: unchecked only, or all of them when [checkedToBottom] is off. */
    val sections: List<ItemSectionUi> = emptyList(),
    /** Keys of the sections the user has collapsed. They stay collapsed as items change and
     * across switching grouping, since aisle and recipe keys never clash. */
    val collapsedSections: Set<String> = emptySet(),
    /** Profile's "Move checked items to the bottom". Off, checked items stay in [sections] and
     * [checkedItems] is empty, so "Delete checked items" moves to the overflow menu. */
    val checkedToBottom: Boolean = true,
    /** The checked items for the bottom card; empty when [checkedToBottom] is off. */
    val checkedItems: List<ShoppingItemUi> = emptyList(),
    val checkedExpanded: Boolean = true,
    val addText: String = "",
    val isAdding: Boolean = false,
    /** Foods matching what's typed in the add-item bar. */
    val addSuggestions: List<FoodOptionUi> = emptyList(),
    /** The suggestion whose name matches exactly — what submitting the text adds. */
    val addHighlightedId: String? = null,
    /** The part of the typed text the suggestions matched, e.g. "milk" in "2 cups milk". Empty
     * until a search has finished, so a blank query with no suggestions means "still searching"
     * and a set one with none means "nothing matched". */
    val addSuggestionQuery: String = "",
    val editor: ItemEditorUi? = null,
    val units: List<UnitOptionUi> = emptyList(),
    val foodSuggestions: List<FoodOptionUi> = emptyList(),
    val dialog: DetailDialog = DetailDialog.None,
    /** The item someone was sent here for, to scroll to and mark; `null` again after a moment. */
    val highlightedItemId: String? = null,
) {
    /** Whether any section of the current grouping is open — "Collapse all" when it is,
     * "Expand all" once every one is collapsed. */
    val anySectionExpanded: Boolean
        get() = sections.any { it.key !in collapsedSections }
}

sealed interface DetailDialog {
    data object None : DetailDialog
    data class Rename(val currentName: String) : DetailDialog
    data object ConfirmDelete : DetailDialog
}
