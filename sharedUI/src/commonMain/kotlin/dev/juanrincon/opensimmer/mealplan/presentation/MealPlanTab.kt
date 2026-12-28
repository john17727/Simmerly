package dev.juanrincon.opensimmer.mealplan.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.rememberResultEventBusNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.juanrincon.opensimmer.core.presentation.navigation.AppNavRequest
import dev.juanrincon.opensimmer.core.presentation.navigation.SheetOrDialogSceneStrategy
import dev.juanrincon.opensimmer.core.presentation.navigation.rememberSheetOrDialogSceneStrategy
import dev.juanrincon.opensimmer.mealplan.presentation.navigation.MealPlanDestinations
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanCartArgs
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/** The Meal plan tab. A recipe tapped on a card opens in the Recipes tab. */
@OptIn(ExperimentalSerializationApi::class)
@Composable
fun MealPlanTab(
    onNavigate: (AppNavRequest) -> Unit,
    modifier: Modifier = Modifier,
    /** A date to show, e.g. from "View plan" after adding a recipe. */
    request: AppNavRequest.OpenMealPlan? = null,
    onRequestHandled: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(
        configuration = SavedStateConfiguration {
            serializersModule = SerializersModule {
                polymorphic(NavKey::class) { subclassesOfSealed<MealPlanDestinations>() }
            }
        },
        MealPlanDestinations.Plan(),
    )
    LaunchedEffect(request) {
        if (request != null) {
            // Replacing the key, not the entry: the plan keeps its ViewModel and moves to the date.
            backStack[0] = MealPlanDestinations.Plan(request.date)
            backStack.subList(1, backStack.size).clear()
            if (request.openCart) backStack.add(MealPlanDestinations.Cart(request.date))
            onRequestHandled()
        }
    }

    NavDisplay(
        backStack = backStack,
        // An overlay strategy, so it can sit over the plan.
        sceneStrategies = listOf(rememberSheetOrDialogSceneStrategy()),
        modifier = modifier.fillMaxSize(),
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
            rememberResultEventBusNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            // One plan entry whatever its date: the key follows the day shown (so the back stack
            // says what's on screen and survives process death), and a new date moves the same
            // screen rather than opening another.
            entry<MealPlanDestinations.Plan>(clazzContentKey = { PLAN_CONTENT_KEY }) { key ->
                MealPlanRoute(
                    date = key.date,
                    onDateChanged = { date ->
                        val at = backStack.indexOfFirst { it is MealPlanDestinations.Plan }
                        if (at >= 0 && backStack[at] != MealPlanDestinations.Plan(date)) {
                            backStack[at] = MealPlanDestinations.Plan(date)
                        }
                    },
                    onOpenRecipe = { onNavigate(AppNavRequest.OpenRecipe(it)) },
                    onOpenShoppingList = { onNavigate(AppNavRequest.OpenShoppingList(it)) },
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
        },
    )
}

private const val PLAN_CONTENT_KEY = "meal-plan"
