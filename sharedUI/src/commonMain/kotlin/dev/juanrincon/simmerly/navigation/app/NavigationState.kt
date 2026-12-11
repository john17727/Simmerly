package dev.juanrincon.simmerly.navigation.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.rememberResultEventBusNavEntryDecorator
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.juanrincon.simmerly.mealplan.presentation.navigation.MealPlanDestinations
import dev.juanrincon.simmerly.profile.presentation.ProfileDestinations
import dev.juanrincon.simmerly.recipes.presentation.navigation.RecipeDestinations
import dev.juanrincon.simmerly.shoppinglists.presentation.navigation.ShoppingListDestinations
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/**
 * The app's navigation state, after the official multiple-back-stacks recipe: a back stack per
 * tab and the tab showing. It doesn't change itself; [Navigator] does.
 *
 * Unlike the recipe's, the stacks are keyed by [TopLevelRoute] rather than by their root keys,
 * because the Meal plan's root ([MealPlanDestinations.Plan]) carries a date.
 *
 * @param startRoute the tab the app opened on: the "home" the user always exits through.
 */
@Stable
class NavigationState(
    val startRoute: TopLevelRoute,
    topLevelRoute: MutableState<TopLevelRoute>,
    val backStacks: Map<TopLevelRoute, NavBackStack<NavKey>>,
) {
    /** The tab showing. */
    var topLevelRoute: TopLevelRoute by topLevelRoute

    fun stack(route: TopLevelRoute): NavBackStack<NavKey> = backStacks.getValue(route)

    val currentStack: NavBackStack<NavKey> get() = stack(topLevelRoute)

    /**
     * The tabs whose entries are shown: the start tab, then the current one if it's another. The
     * start tab's entries always come first, so back from another tab's root lands there ("exit
     * through home"). Tabs not in use keep their state.
     */
    val routesInUse: List<TopLevelRoute>
        get() = if (topLevelRoute == startRoute) listOf(startRoute) else listOf(startRoute, topLevelRoute)

    /**
     * The entries for NavDisplay. Each tab's stack has its own decorators, so its saved state,
     * ViewModels and results live and die with that stack, not with what's on screen.
     */
    @Composable
    fun toDecoratedEntries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
        val decorated = backStacks.mapValues { (_, stack) ->
            rememberDecoratedNavEntries(
                backStack = stack,
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                    rememberResultEventBusNavEntryDecorator(),
                ),
                entryProvider = entryProvider,
            )
        }
        return routesInUse.flatMap { decorated.getValue(it) }
    }
}

/**
 * A [NavigationState] that survives configuration changes and process death.
 *
 * [startRoute] and [initialStacks] (a tab's stack to open with, e.g. the start screen's recipe)
 * only apply the first time: a restored state keeps what the user had.
 */
@Composable
fun rememberNavigationState(
    startRoute: TopLevelRoute,
    initialStacks: Map<TopLevelRoute, List<NavKey>> = emptyMap(),
): NavigationState {
    val home by rememberSaveable { mutableStateOf(startRoute) }
    val topLevelRoute = rememberSaveable { mutableStateOf(startRoute) }
    val backStacks = TopLevelRoute.entries.associateWith { route ->
        val initial = initialStacks[route]?.takeIf { it.isNotEmpty() } ?: listOf(route.rootKey())
        rememberNavBackStack(NAV_KEYS, *initial.toTypedArray())
    }
    return remember(home) { NavigationState(home, topLevelRoute, backStacks) }
}

/** Every tab's keys, so the back stacks can be saved and restored. */
@OptIn(ExperimentalSerializationApi::class)
private val NAV_KEYS = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclassesOfSealed<RecipeDestinations>()
            subclassesOfSealed<MealPlanDestinations>()
            subclassesOfSealed<ShoppingListDestinations>()
            subclassesOfSealed<ProfileDestinations>()
        }
    }
}
