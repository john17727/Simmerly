package dev.juanrincon.simmerly.core.presentation.navigation

/**
 * A request from outside the app's UI, such as a tapped reminder, for the app shell to open a
 * screen. Within the UI, tabs navigate through the Navigator instead.
 */
sealed interface AppNavRequest {
    /** Open a shopping list's items in the Shopping List tab. */
    data class OpenShoppingList(val listId: String) : AppNavRequest

    /** Open a recipe's details in the Recipes tab, e.g. from a meal plan card. */
    data class OpenRecipe(val recipeId: String) : AppNavRequest

    /**
     * Open the Meal plan tab on [date], e.g. from "View plan" after adding a recipe. [openCart]
     * also opens that day's add-to-list sheet, for a reminder's "Add to list".
     */
    data class OpenMealPlan(val date: kotlinx.datetime.LocalDate, val openCart: Boolean = false) : AppNavRequest
}
