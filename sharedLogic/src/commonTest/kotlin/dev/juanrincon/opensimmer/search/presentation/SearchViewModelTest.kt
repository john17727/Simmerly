package dev.juanrincon.opensimmer.search.presentation

import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.mealplan.FakeMealPlanRepository
import dev.juanrincon.opensimmer.mealplan.aPlanEntry
import dev.juanrincon.opensimmer.recipes.FakeRecipeRepository
import dev.juanrincon.opensimmer.recipes.aRecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchIntent
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchScope
import dev.juanrincon.opensimmer.search.presentation.orbit.SearchState
import dev.juanrincon.opensimmer.settings.FakeSettingsRepository
import dev.juanrincon.opensimmer.shoppinglists.FakeShoppingListRepository
import dev.juanrincon.opensimmer.shoppinglists.aFood
import dev.juanrincon.opensimmer.shoppinglists.aShoppingList
import dev.juanrincon.opensimmer.shoppinglists.aUnit
import dev.juanrincon.opensimmer.shoppinglists.anItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val recipes = FakeRecipeRepository()
    private val shoppingLists = FakeShoppingListRepository()
    private val mealPlans = FakeMealPlanRepository()
    private lateinit var viewModel: SearchViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = SearchViewModel(
            recipes, shoppingLists, mealPlans, FakeSettingsRepository(),
            clock = object : Clock {
                override fun now() = Instant.parse("2026-12-30T12:00:00Z")
            },
            zone = { TimeZone.UTC },
        )
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Waits in real time, which the pause while typing runs in. */
    private suspend fun awaitState(matching: (SearchState) -> Boolean): SearchState =
        withContext(Dispatchers.Default) { withTimeout(10.seconds) { viewModel.stateFlow.first(matching) } }

    private suspend fun search(query: String): SearchState {
        viewModel.onEvent(SearchIntent.QueryChanged(query))
        return awaitState { it.query == query && !it.isSearching && recipes.searches.lastOrNull() == query.trim() }
    }

    @Test
    fun findsEveryKindAtOnce() = runTest {
        recipes.allRecipesFlow.emit(listOf(aRecipeSummary("r1", "Lemon chicken"), aRecipeSummary("r2", "Pizza")))
        shoppingLists.lists.value = listOf(
            aShoppingList(id = "l1", name = "Lemonade stand"),
            aShoppingList(
                id = "l2", name = "Weekly",
                items = listOf(
                    anItem(id = "i1", listId = "l2", note = "lemon curd", checked = true),
                    anItem(id = "i2", listId = "l2", quantity = 2.0, unit = aUnit(), food = aFood(name = "lemon juice")),
                    anItem(id = "i3", listId = "l2", note = "eggs"),
                ),
            ),
        )
        mealPlans.cached.value = listOf(aPlanEntry(id = 1, recipeName = "Lemon pasta"), aPlanEntry(id = 2))

        viewModel.onEvent(SearchIntent.QueryChanged("LEMON"))
        val state = awaitState { it.recipes.isNotEmpty() && it.lists.isNotEmpty() && it.items.size == 2 && it.plans.isNotEmpty() }

        assertThat(state.shownRecipes.map { it.id }).containsExactly("r1")
        assertThat(state.shownLists.map { it.id }).containsExactly("l1")
        // What's still to buy comes first.
        assertThat(state.shownItems.map { it.id }).containsExactly("i2", "i1")
        assertThat(state.shownItems.first().quantity).isEqualTo("2 cups")
        assertThat(state.shownItems.first().listName).isEqualTo("Weekly")
        assertThat(state.shownPlans.map { it.id }).containsExactly(1)
    }

    @Test
    fun everyWordHasToMatchButInAnyOrder() = runTest {
        recipes.allRecipesFlow.emit(listOf(aRecipeSummary("r1", "Chicken with lemon"), aRecipeSummary("r2", "Lemon tart")))
        viewModel.onEvent(SearchIntent.QueryChanged("lemon  chick"))
        assertThat(awaitState { it.recipes.isNotEmpty() }.recipes.map { it.id }).containsExactly("r1")
    }

    @Test
    fun theServersFindsFollowTheNamesThatMatch() = runTest {
        recipes.allRecipesFlow.emit(
            listOf(aRecipeSummary("r1", "Pilaf"), aRecipeSummary("r2", "Tray bake"), aRecipeSummary("r3", "Lemon tart"))
        )
        recipes.searchResult = { listOf("r2", "r3", "unknown").right() }
        viewModel.onEvent(SearchIntent.QueryChanged("lemon"))
        assertThat(awaitState { it.recipes.size == 2 }.recipes.map { it.id }).containsExactly("r3", "r2")
    }

    @Test
    fun withoutAnAnswerWhatIsSavedIsStillFound() = runTest {
        recipes.allRecipesFlow.emit(listOf(aRecipeSummary("r1", "Lemon tart")))
        recipes.searchResult = { RecipesError.FetchError.left() }
        viewModel.onEvent(SearchIntent.QueryChanged("lemon"))
        val state = awaitState { it.isOffline }
        assertThat(state.shownRecipes.map { it.id }).containsExactly("r1")
        assertThat(state.foundNothing).isFalse()
    }

    @Test
    fun saysNothingWasFoundOnlyOnceTheServerAnswered() = runTest {
        viewModel.onEvent(SearchIntent.QueryChanged("zzz"))
        assertThat(awaitState { it.isSearching }.foundNothing).isFalse()
        assertThat(awaitState { it.query == "zzz" && recipes.searches.isNotEmpty() && !it.isSearching }.foundNothing).isTrue()
    }

    @Test
    fun aScopeShowsAllOfItsKindAndNothingElse() = runTest {
        recipes.allRecipesFlow.emit(List(6) { aRecipeSummary("r$it", "Soup $it") })
        shoppingLists.lists.value = listOf(aShoppingList(name = "Soup night"))
        val all = search("soup").let { awaitState { it.recipes.size == 6 && it.lists.size == 1 } }
        assertThat(all.shownRecipes.size).isEqualTo(SearchState.PREVIEW)

        viewModel.onEvent(SearchIntent.ScopeSelected(SearchScope.Recipes))
        val scoped = awaitState { it.scope == SearchScope.Recipes }
        assertThat(scoped.shownRecipes.size).isEqualTo(6)
        assertThat(scoped.shownLists).isEmpty()
    }

    @Test
    fun plansAheadComeBeforePastOnes() = runTest {
        mealPlans.cached.value = listOf(
            aPlanEntry(id = 1, date = LocalDate(2026, 12, 1)),
            aPlanEntry(id = 2, date = LocalDate(2027, 1, 5)),
            aPlanEntry(id = 3, date = LocalDate(2026, 12, 30)),
            aPlanEntry(id = 4, date = LocalDate(2026, 12, 20)),
            // This week, planned for any day of it.
            aPlanEntry(id = 5, date = LocalDate(2026, 12, 28), endDate = LocalDate(2027, 1, 3)),
        )
        viewModel.onEvent(SearchIntent.QueryChanged("carbonara"))
        assertThat(awaitState { it.plans.size == 5 }.plans.map { it.id }).containsExactly(5, 3, 2, 4, 1)
    }

    @Test
    fun aSubmittedSearchIsRememberedAndAnEmptyOneIsNot() = runTest {
        viewModel.onEvent(SearchIntent.Submitted)
        search(" lemon ")
        viewModel.onEvent(SearchIntent.Submitted)
        withContext(Dispatchers.Default) {
            withTimeout(10.seconds) { while (recipes.recordedSearchQueries.isEmpty()) kotlinx.coroutines.delay(10) }
        }
        assertThat(recipes.recordedSearchQueries).containsExactly("lemon")
    }

    @Test
    fun closingStartsOver() = runTest {
        recipes.allRecipesFlow.emit(listOf(aRecipeSummary("r1", "Soup")))
        search("soup")
        viewModel.onEvent(SearchIntent.ScopeSelected(SearchScope.Lists))
        viewModel.onEvent(SearchIntent.Closed)
        val state = awaitState { it.query.isEmpty() && it.recipes.isEmpty() }
        assertThat(state.scope).isEqualTo(SearchScope.All)
        assertThat(state.isBlank).isTrue()
    }
}
