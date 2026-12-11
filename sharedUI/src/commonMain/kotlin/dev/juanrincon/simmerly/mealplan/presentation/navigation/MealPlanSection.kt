package dev.juanrincon.simmerly.mealplan.presentation.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.result.LocalResultEventBus
import dev.juanrincon.simmerly.core.presentation.navigation.SheetOrDialogSceneStrategy
import dev.juanrincon.simmerly.mealplan.presentation.MealPlanCartPane
import dev.juanrincon.simmerly.mealplan.presentation.MealPlanCartResult
import dev.juanrincon.simmerly.mealplan.presentation.MealPlanScreen
import dev.juanrincon.simmerly.mealplan.presentation.orbit.MealPlanCartArgs

/**
 * The Meal plan tab's destinations: the plan, and "Add to shopping list" over it. [backStack] is
 * this tab's own stack; [onOpenRecipe] and [onOpenShoppingList] leave the tab.
 */
fun EntryProviderScope<NavKey>.mealPlanSection(
    backStack: NavBackStack<NavKey>,
    onOpenRecipe: (recipeId: String) -> Unit,
    onOpenShoppingList: (listId: String) -> Unit,
) {
    // One plan entry whatever its date: the key follows the day shown (so the back stack says
    // what's on screen and survives process death), and a new date moves the same screen rather
    // than opening another.
    entry<MealPlanDestinations.Plan>(clazzContentKey = { PLAN_CONTENT_KEY }) { key ->
        MealPlanScreen(
            date = key.date,
            onDateChanged = { date ->
                val at = backStack.indexOfFirst { it is MealPlanDestinations.Plan }
                if (at >= 0 && backStack[at] != MealPlanDestinations.Plan(date)) {
                    backStack[at] = MealPlanDestinations.Plan(date)
                }
            },
            onOpenRecipe = onOpenRecipe,
            onOpenShoppingList = onOpenShoppingList,
            onOpenCart = { backStack.add(it) },
            modifier = Modifier.fillMaxSize(),
        )
    }
    entry<MealPlanDestinations.Cart>(
        metadata = SheetOrDialogSceneStrategy.sheetOrDialog()
    ) { key ->
        val results = LocalResultEventBus.current
        MealPlanCartPane(
            args = MealPlanCartArgs(date = key.date, scope = key.scope, entryId = key.entryId),
            onDismiss = { backStack.removeLastOrNull() },
            onAdded = { message, listId ->
                results.sendResult<MealPlanCartResult>(MealPlanCartResult.Added(message, listId))
                backStack.removeLastOrNull()
            },
            onError = { results.sendResult<MealPlanCartResult>(MealPlanCartResult.Message(it)) },
        )
    }
}

private const val PLAN_CONTENT_KEY = "meal-plan"
