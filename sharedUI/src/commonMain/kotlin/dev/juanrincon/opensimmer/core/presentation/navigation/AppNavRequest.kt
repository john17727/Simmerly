package dev.juanrincon.opensimmer.core.presentation.navigation

import dev.juanrincon.opensimmer.recipes.imports.domain.ImportDrop

/**
 * A request for the app shell to go somewhere in another tab. Tabs keep their own back stacks, so
 * one tab asks with one of these rather than reaching into another's navigation; the shell switches
 * tabs and hands the request to the tab that handles it.
 */
sealed interface AppNavRequest {
    /** Open a shopping list's items in the Shopping List tab, scrolled to [itemId] if there is one. */
    data class OpenShoppingList(val listId: String, val itemId: String? = null) : AppNavRequest

    /** Open a recipe's details in the Recipes tab, e.g. from a meal plan card. */
    data class OpenRecipe(
        val recipeId: String,
        /** Straight from an import, which asks for a quick look over it. */
        val justImported: Boolean = false,
    ) : AppNavRequest

    /**
     * Open the Meal plan tab on [date], e.g. from "View plan" after adding a recipe. [openCart]
     * also opens that day's add-to-list sheet, for a reminder's "Add to list".
     */
    data class OpenMealPlan(val date: kotlinx.datetime.LocalDate, val openCart: Boolean = false) : AppNavRequest

    /** Fill in an import in the Recipes tab with something dropped on the window or shared from another app. */
    data class StartImport(val drop: ImportDrop) : AppNavRequest

    /** Open an import that failed in the share sheet, for its other ways in. */
    data class OpenImport(val jobId: String) : AppNavRequest

    /** Open the group's settings in the Profile tab, to set up an AI provider. */
    data object OpenGroupSettings : AppNavRequest
}
