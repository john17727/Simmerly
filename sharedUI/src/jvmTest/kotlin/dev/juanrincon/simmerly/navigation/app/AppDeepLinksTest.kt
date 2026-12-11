package dev.juanrincon.simmerly.navigation.app

import androidx.navigation3.runtime.deeplink.DeepLinkRequest
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import dev.juanrincon.simmerly.mealplan.presentation.navigation.MealPlanDestinations
import dev.juanrincon.simmerly.recipes.presentation.navigation.RecipeDestinations
import kotlinx.datetime.LocalDate
import kotlin.test.Test

class AppDeepLinksTest {

    private fun open(uri: String) = AppDeepLinks.backStackFor(DeepLinkRequest(uri))

    private val dec3 = LocalDate(2026, 12, 3)

    @Test
    fun aPlanLinkOpensTheMealPlanOnThatDay() {
        assertThat(open("simmerly://reminder/plan/2026-12-03?n=7"))
            .isNotNull().containsExactly(MealPlanDestinations.Plan(dec3))
    }

    @Test
    fun aCartLinkOpensThatDaysAddToShoppingListOverThePlan() {
        assertThat(open("simmerly://reminder/cart/2026-12-03?n=7"))
            .isNotNull().containsExactly(MealPlanDestinations.Plan(dec3), MealPlanDestinations.Cart(dec3))
    }

    @Test
    fun aRecipeLinkOpensTheRecipeOverTheList() {
        assertThat(open("simmerly://reminder/recipe/beef-and-broccoli?n=7"))
            .isNotNull().containsExactly(RecipeDestinations.List, RecipeDestinations.Detail("beef-and-broccoli"))
    }

    @Test
    fun theNotificationIdIsOptional() {
        assertThat(open("simmerly://reminder/plan/2026-12-03"))
            .isNotNull().containsExactly(MealPlanDestinations.Plan(dec3))
    }

    @Test
    fun anEncodedRecipeIdIsDecoded() {
        assertThat(open("simmerly://reminder/recipe/a%20b"))
            .isNotNull().containsExactly(RecipeDestinations.List, RecipeDestinations.Detail("a b"))
    }

    @Test
    fun aMalformedDateIsNotOpened() {
        assertThat(open("simmerly://reminder/plan/not-a-date")).isNull()
    }

    @Test
    fun unknownLinksAreNotOpened() {
        assertThat(open("simmerly://reminder/shopping/2026-12-03")).isNull()
        assertThat(open("simmerly://reminder/plan")).isNull()
        assertThat(open("simmerly://oauth/callback?code=x")).isNull()
        assertThat(open("https://reminder/plan/2026-12-03")).isNull()
    }
}
