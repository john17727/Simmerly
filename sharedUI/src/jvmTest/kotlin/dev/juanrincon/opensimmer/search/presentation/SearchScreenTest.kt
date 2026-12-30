package dev.juanrincon.opensimmer.search.presentation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import dev.juanrincon.opensimmer.core.presentation.navigation.AppNavRequest
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.search.presentation.orbit.ItemResult
import dev.juanrincon.opensimmer.search.presentation.orbit.ListResult
import dev.juanrincon.opensimmer.search.presentation.orbit.PlanResult
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchIntent
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchScope
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SearchScreenTest {

    private val today = LocalDate(2026, 12, 30)
    private val events = mutableListOf<SearchIntent>()
    private val opened = mutableListOf<AppNavRequest>()

    private fun recipe(name: String) = RecipeSummary(
        id = name,
        name = name,
        image = "",
        tags = emptyList(),
        rating = null,
        totalTime = null,
        prepTime = null,
        performTime = null,
        description = "",
    )

    private fun ComposeUiTest.show(state: SearchState) = setContent {
        OpenSimmerTheme {
            SearchScreen(state, onEvent = { events += it }, onOpen = { opened += it }, onDismiss = {}, today = today)
        }
    }

    @Test
    fun aListItemOpensItsListAtThatItem() = runDesktopComposeUiTest(412, 900) {
        show(
            SearchState(
                query = "lem",
                items = listOf(ItemResult("item", "costco", "Costco run", "4", "lemons", checked = true)),
            )
        )
        onNodeWithText("Costco run · checked").assertIsDisplayed()
        onNodeWithText("4 lemons").performClick()
        assertEquals(listOf<AppNavRequest>(AppNavRequest.OpenShoppingList("costco", "item")), opened)
        // The search led somewhere, so it's worth keeping.
        assertEquals(listOf<SearchIntent>(SearchIntent.Submitted), events)
    }

    @Test
    fun everyKindOfResultShowsWhereItIs() = runDesktopComposeUiTest(412, 900) {
        show(
            SearchState(
                query = "lem",
                recipes = listOf(recipe("Lemon chicken")),
                lists = listOf(ListResult("list", "Lemonade stand", itemCount = 6, checkedCount = 2)),
                plans = listOf(PlanResult(1, today, isWholeWeek = false, type = MealType.Dinner, title = "Lemon soup")),
            )
        )
        onNodeWithText("Lemon chicken").assertIsDisplayed()
        onNodeWithText("6 items · 2 checked").assertIsDisplayed()
        onNodeWithText("Today · Dinner").assertIsDisplayed()
        onNodeWithText("Lemon soup").performClick()
        assertEquals(listOf<AppNavRequest>(AppNavRequest.OpenMealPlan(today)), opened)
    }

    @Test
    fun moreThanFitShowsAllOfThatKind() = runDesktopComposeUiTest(412, 900) {
        show(SearchState(query = "soup", recipes = (1..SearchState.PREVIEW + 1).map { recipe("Soup $it") }))
        onNodeWithText("Soup 5").assertDoesNotExist()
        onNodeWithContentDescription("See all Recipes").performClick()
        assertEquals(listOf<SearchIntent>(SearchIntent.ScopeSelected(SearchScope.Recipes)), events)
    }

    @Test
    fun beforeTypingItOffersWhatWasLastSearchedAndOpened() = runDesktopComposeUiTest(412, 900) {
        show(SearchState(recentQueries = listOf("salmon"), recentRecipes = listOf(recipe("Shakshuka"))))
        onNodeWithText("Shakshuka").performClick()
        assertEquals(listOf<AppNavRequest>(AppNavRequest.OpenRecipe("Shakshuka")), opened)
        onNodeWithText("salmon").performClick()
        assertEquals(listOf<SearchIntent>(SearchIntent.QueryChanged("salmon")), events)
    }

    @Test
    fun nothingFoundSaysSo() = runDesktopComposeUiTest(412, 900) {
        show(SearchState(query = "xyz "))
        onNodeWithText("Nothing found for “xyz”").assertIsDisplayed()
    }
}
