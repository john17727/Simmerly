package dev.juanrincon.simmerly.navigation.app

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFailure
import dev.juanrincon.simmerly.mealplan.presentation.navigation.MealPlanDestinations
import dev.juanrincon.simmerly.mealplan.presentation.navigation.mealPlanStack
import dev.juanrincon.simmerly.profile.presentation.ProfileDestinations
import dev.juanrincon.simmerly.recipes.presentation.navigation.RecipeDestinations
import dev.juanrincon.simmerly.recipes.presentation.navigation.recipeDetailStack
import dev.juanrincon.simmerly.settings.domain.StartDestination
import dev.juanrincon.simmerly.shoppinglists.presentation.navigation.ShoppingListDestinations
import dev.juanrincon.simmerly.shoppinglists.presentation.navigation.shoppingListDetailStack
import kotlinx.datetime.LocalDate
import kotlin.test.Test

class NavigatorTest {

    private fun state(
        start: TopLevelRoute = TopLevelRoute.RECIPES,
        current: TopLevelRoute = start,
        vararg stacks: Pair<TopLevelRoute, List<NavKey>>,
    ): NavigationState {
        val given = stacks.toMap()
        return NavigationState(
            startRoute = start,
            topLevelRoute = mutableStateOf(current),
            backStacks = TopLevelRoute.entries.associateWith { route ->
                NavBackStack(*(given[route] ?: listOf(route.rootKey())).toTypedArray())
            },
        )
    }

    @Test
    fun navigatingToAnotherTabsStackSwitchesToItAndReplacesWhatItHad() {
        val state = state(
            TopLevelRoute.RECIPES,
            TopLevelRoute.RECIPES,
            TopLevelRoute.SHOPPING_LIST to shoppingListDetailStack("old"),
        )

        Navigator(state).navigateTo(shoppingListDetailStack("new"))

        assertThat(state.topLevelRoute).isEqualTo(TopLevelRoute.SHOPPING_LIST)
        assertThat(state.stack(TopLevelRoute.SHOPPING_LIST).toList()).containsExactly(
            ShoppingListDestinations.Lists,
            ShoppingListDestinations.Detail("new"),
        )
    }

    @Test
    fun navigatingLeavesOtherTabsAlone() {
        val state = state(TopLevelRoute.RECIPES, TopLevelRoute.RECIPES, TopLevelRoute.RECIPES to recipeDetailStack("r1"))

        Navigator(state).navigateTo(mealPlanStack(LocalDate(2026, 12, 3), openCart = true))

        assertThat(state.stack(TopLevelRoute.RECIPES).toList()).isEqualTo(recipeDetailStack("r1"))
        assertThat(state.stack(TopLevelRoute.MEAL_PLAN).toList()).containsExactly(
            MealPlanDestinations.Plan(LocalDate(2026, 12, 3)),
            MealPlanDestinations.Cart(LocalDate(2026, 12, 3)),
        )
    }

    @Test
    fun aStackSpanningTwoTabsIsRefused() {
        val navigator = Navigator(state())

        assertThat(runCatching {
            navigator.navigateTo(listOf(RecipeDestinations.List, ShoppingListDestinations.Lists))
        }).isFailure()
    }

    @Test
    fun backPopsTheCurrentTabFirst() {
        val state = state(TopLevelRoute.RECIPES, TopLevelRoute.RECIPES, TopLevelRoute.RECIPES to recipeDetailStack("r1"))

        Navigator(state).goBack()

        assertThat(state.stack(TopLevelRoute.RECIPES).toList()).containsExactly(RecipeDestinations.List)
        assertThat(state.topLevelRoute).isEqualTo(TopLevelRoute.RECIPES)
    }

    @Test
    fun backFromAnotherTabsRootReturnsToTheStartTab() {
        val state = state(start = TopLevelRoute.MEAL_PLAN, current = TopLevelRoute.PROFILE)

        Navigator(state).goBack()

        assertThat(state.topLevelRoute).isEqualTo(TopLevelRoute.MEAL_PLAN)
        assertThat(state.stack(TopLevelRoute.PROFILE).toList()).containsExactly(ProfileDestinations.Home)
    }

    @Test
    fun backAtTheStartTabsRootLeavesItForTheSystem() {
        val state = state(start = TopLevelRoute.SHOPPING_LIST)

        Navigator(state).goBack()

        assertThat(state.topLevelRoute).isEqualTo(TopLevelRoute.SHOPPING_LIST)
        assertThat(state.stack(TopLevelRoute.SHOPPING_LIST).toList()).containsExactly(ShoppingListDestinations.Lists)
    }

    @Test
    fun theStartTabsEntriesAlwaysComeFirst() {
        assertThat(state(TopLevelRoute.MEAL_PLAN, TopLevelRoute.PROFILE).routesInUse)
            .containsExactly(TopLevelRoute.MEAL_PLAN, TopLevelRoute.PROFILE)
        assertThat(state(TopLevelRoute.MEAL_PLAN, TopLevelRoute.MEAL_PLAN).routesInUse)
            .containsExactly(TopLevelRoute.MEAL_PLAN)
    }

    @Test
    fun selectingATabKeepsItsStack() {
        val state = state(TopLevelRoute.RECIPES, TopLevelRoute.RECIPES, TopLevelRoute.SHOPPING_LIST to shoppingListDetailStack("l1"))

        Navigator(state).selectTab(TopLevelRoute.SHOPPING_LIST)

        assertThat(state.topLevelRoute).isEqualTo(TopLevelRoute.SHOPPING_LIST)
        assertThat(state.stack(TopLevelRoute.SHOPPING_LIST).toList()).isEqualTo(shoppingListDetailStack("l1"))
    }

    @Test
    fun theStartScreenOpensOnTopOfItsTabsRoot() {
        assertThat(StartDestination.Recipe("r1").initialStacks())
            .isEqualTo(mapOf(TopLevelRoute.RECIPES to recipeDetailStack("r1")))
        assertThat(StartDestination.MealPlan(LocalDate(2026, 12, 3)).initialStacks())
            .isEqualTo(mapOf(TopLevelRoute.MEAL_PLAN to listOf(MealPlanDestinations.Plan(LocalDate(2026, 12, 3)))))
        assertThat(StartDestination.ShoppingList("l1").initialStacks())
            .isEqualTo(mapOf(TopLevelRoute.SHOPPING_LIST to shoppingListDetailStack("l1")))
        assertThat(StartDestination.Profile.initialStacks()).isEqualTo(emptyMap())
    }
}
