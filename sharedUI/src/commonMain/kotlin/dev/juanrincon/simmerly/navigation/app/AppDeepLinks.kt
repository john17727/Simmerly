package dev.juanrincon.simmerly.navigation.app

import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.BackStackMatcher
import androidx.navigation3.runtime.deeplink.DeepLinkRequest
import androidx.navigation3.runtime.deeplink.DeepLinkUri
import androidx.navigation3.runtime.deeplink.UriDeepLinkMatcher
import androidx.navigation3.runtime.deeplink.withBackStack
import dev.juanrincon.simmerly.mealplan.presentation.navigation.MealPlanDestinations
import dev.juanrincon.simmerly.mealplan.presentation.navigation.mealPlanStack
import dev.juanrincon.simmerly.recipes.presentation.navigation.RecipeDestinations
import dev.juanrincon.simmerly.recipes.presentation.navigation.recipeDetailStack

/**
 * The links the app opens, matched with Navigation 3's deep-link API. Each link opens a synthetic
 * back stack: the screen it names with the screens a user would have come through beneath it, so
 * back and up behave as if they had.
 *
 * Today these are the reminder notifications':
 * - `simmerly://reminder/plan/<date>` opens the meal plan on that day;
 * - `simmerly://reminder/cart/<date>` opens it with that day's "Add to shopping list";
 * - `simmerly://reminder/recipe/<id>` opens the recipe over the Recipes list.
 *
 * Any other query parameters, such as the notification id, are ignored.
 */
object AppDeepLinks {
    const val SCHEME = "simmerly"
    const val REMINDER_HOST = "reminder"
    const val PLAN = "plan"
    const val CART = "cart"
    const val RECIPE = "recipe"

    private val matchers: List<BackStackMatcher<NavKey, NavKey>> = listOf(
        UriDeepLinkMatcher(
            DeepLinkUri("$SCHEME://$REMINDER_HOST/$PLAN/{date}"),
            MealPlanDestinations.Plan.serializer(),
        ).withBackStack { listOf(it.key) },
        UriDeepLinkMatcher(
            DeepLinkUri("$SCHEME://$REMINDER_HOST/$CART/{date}"),
            MealPlanDestinations.Cart.serializer(),
        ).withBackStack { mealPlanStack(it.key.date, openCart = true) },
        UriDeepLinkMatcher(
            DeepLinkUri("$SCHEME://$REMINDER_HOST/$RECIPE/{recipeId}"),
            RecipeDestinations.Detail.serializer(),
        ).withBackStack { recipeDetailStack(it.key.recipeId) },
    )

    /** The back stack [request] opens, or null when the app doesn't handle it. */
    fun backStackFor(request: DeepLinkRequest): List<NavKey>? = matchers
        // Nav3's decoder only turns its own errors into a non-match: a malformed date makes
        // LocalDate's serializer throw instead, which is just as much a link we can't open.
        .mapNotNull { matcher -> runCatching { matcher.match(request) }.getOrNull() }
        .maxWithOrNull { a, b -> a.compareTo(b) }
        ?.backStack
}
