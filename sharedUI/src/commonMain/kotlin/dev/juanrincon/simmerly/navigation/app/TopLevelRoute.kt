package dev.juanrincon.simmerly.navigation.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.navigation3.runtime.NavKey
import dev.juanrincon.simmerly.core.presentation.StringKey
import dev.juanrincon.simmerly.mealplan.presentation.navigation.MealPlanDestinations
import dev.juanrincon.simmerly.profile.presentation.ProfileDestinations
import dev.juanrincon.simmerly.recipes.presentation.navigation.RecipeDestinations
import dev.juanrincon.simmerly.shoppinglists.presentation.navigation.ShoppingListDestinations
import dev.juanrincon.simmerly.core.presentation.UiIcon
import dev.juanrincon.simmerly.core.presentation.UiText
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.calendar_meal

/**
 * The app's tabs: the top-level routes of the official multiple-back-stacks pattern. Each has its
 * own back stack in [NavigationState]; [rootKey] is the bottom of that stack.
 */
enum class TopLevelRoute(
    val label: UiText,
    val icon: UiIcon,
    val contentDescription: UiText
) {
    RECIPES(
        UiText.Resource(StringKey.Recipes),
        UiIcon.Vector(Icons.AutoMirrored.Default.MenuBook),
        UiText.Resource(StringKey.Recipes)
    ),
    MEAL_PLAN(
        UiText.Resource(StringKey.MealPlan),
        UiIcon.Drawable(Res.drawable.calendar_meal),
        UiText.Resource(StringKey.MealPlan)
    ),
    SHOPPING_LIST(
        UiText.Resource(StringKey.ShoppingList),
        UiIcon.Vector(Icons.Default.ShoppingCart),
        UiText.Resource(StringKey.ShoppingList)
    ),
    PROFILE(
        UiText.Resource(StringKey.Profile),
        UiIcon.Vector(Icons.Default.AccountCircle),
        UiText.Resource(StringKey.Profile)
    ),
}

/** The screen at the bottom of [this] tab's back stack. */
fun TopLevelRoute.rootKey(): NavKey = when (this) {
    TopLevelRoute.RECIPES -> RecipeDestinations.List
    TopLevelRoute.MEAL_PLAN -> MealPlanDestinations.Plan()
    TopLevelRoute.SHOPPING_LIST -> ShoppingListDestinations.Lists
    TopLevelRoute.PROFILE -> ProfileDestinations.Home
}

/** The tab whose back stack [this] key belongs on. */
fun NavKey.topLevelRoute(): TopLevelRoute = when (this) {
    is RecipeDestinations -> TopLevelRoute.RECIPES
    is MealPlanDestinations -> TopLevelRoute.MEAL_PLAN
    is ShoppingListDestinations -> TopLevelRoute.SHOPPING_LIST
    is ProfileDestinations -> TopLevelRoute.PROFILE
    else -> error("$this doesn't belong to a tab")
}
