package dev.juanrincon.opensimmer.recipes.presentation.list

import app.cash.turbine.test
import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.recipes.EmptyMembersRepository
import dev.juanrincon.opensimmer.recipes.FakeCookbookRepository
import dev.juanrincon.opensimmer.recipes.FakeOrganizerRepository
import dev.juanrincon.opensimmer.recipes.FakeRecipeQueryRepository
import dev.juanrincon.opensimmer.recipes.FakeRecipeRepository
import dev.juanrincon.opensimmer.recipes.FakeShortcutsRepository
import dev.juanrincon.opensimmer.recipes.aRecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.domain.query.FilterAtom
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerFilter
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.MinRating
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcut
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcutSettings
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSort
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import dev.juanrincon.opensimmer.recipes.domain.query.ShortcutKeys
import dev.juanrincon.opensimmer.recipes.domain.query.ShortcutUsage
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListSideEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.testWithInternalState
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeListViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeRecipeRepository
    private lateinit var viewModel: RecipeListViewModel
    private lateinit var queries: FakeRecipeQueryRepository
    private lateinit var organizers: FakeOrganizerRepository
    private lateinit var shortcuts: FakeShortcutsRepository
    private lateinit var cookbooks: FakeCookbookRepository

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeRecipeRepository()
        queries = FakeRecipeQueryRepository()
        organizers = FakeOrganizerRepository()
        shortcuts = FakeShortcutsRepository()
        cookbooks = FakeCookbookRepository()
        viewModel = RecipeListViewModel(repo, queries, organizers, shortcuts, cookbooks, EmptyMembersRepository())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Intents run on orbit's own dispatcher, so wait (in real time) for their effects. */
    private suspend fun awaitUntil(condition: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(3_000.milliseconds) { while (!condition()) delay(5.milliseconds) }
    }

    // region Initial state

    @Test
    fun initialStateHasEmptySearchQuery() {
        val state = viewModel.container.stateFlow.value
        assertThat(state.searchQuery).isEqualTo("")
    }

    // endregion

    // region Favorites

    @Test
    fun onFavoriteToggledForwardsToRepository() = runTest(testDispatcher) {
        viewModel.onEvent(RecipeListIntent.OnFavoriteToggled("recipe-7", true))
        awaitUntil { repo.lastSetFavoriteCall != null }
        assertThat(repo.lastSetFavoriteCall).isEqualTo("recipe-7" to true)
    }

    // endregion

    // region Ratings

    @Test
    fun onRatingChangedForwardsToRepository() = runTest(testDispatcher) {
        viewModel.onEvent(RecipeListIntent.OnRatingChanged("recipe-7", 4.0))
        awaitUntil { repo.lastSetRatingCall != null }
        assertThat(repo.lastSetRatingCall).isEqualTo("recipe-7" to 4.0)
    }

    // endregion

    // region OnSearchQueryChanged

    @Test
    fun onSearchQueryChangedUpdatesSearchQuery() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(RecipeListIntent.OnSearchQueryChanged("pasta"))
            assertThat(awaitInternalState().searchQuery).isEqualTo("pasta")
        }
    }

    // endregion

    // region Paging facade

    @Test
    fun pagedRecipesReflectsRepositoryObserveAllRecipes() = runTest(testDispatcher) {
        viewModel.pagedRecipes.test {
            assertThat(awaitItem()).isEqualTo(emptyList())
            val recipes = listOf(aRecipeSummary(id = "1"), aRecipeSummary(id = "2"))
            repo.allRecipesFlow.emit(recipes)
            assertThat(awaitItem()).isEqualTo(recipes)
        }
    }

    @Test
    fun loadNextPageSetsEndReachedFalseWhenMorePagesRemain() = runTest(testDispatcher) {
        repo.loadNextRecipePageResult = true.right()
        viewModel.onEvent(RecipeListIntent.OnLoadMore)
        awaitUntil { repo.loadNextRecipePageCallCount == 1 && !viewModel.isLoadingMore.value }
        assertThat(viewModel.endReached.value).isFalse()
    }

    @Test
    fun loadNextPageSetsEndReachedTrueWhenNoMorePagesRemain() = runTest(testDispatcher) {
        repo.loadNextRecipePageResult = false.right()
        viewModel.onEvent(RecipeListIntent.OnLoadMore)
        awaitUntil { viewModel.endReached.value }
        assertThat(viewModel.endReached.value).isTrue()
    }

    @Test
    fun loadNextPageIgnoredWhenAlreadyEndReached() = runTest(testDispatcher) {
        repo.loadNextRecipePageResult = false.right()
        viewModel.onEvent(RecipeListIntent.OnLoadMore)
        awaitUntil { viewModel.endReached.value }
        assertThat(repo.loadNextRecipePageCallCount).isEqualTo(1)

        viewModel.onEvent(RecipeListIntent.OnLoadMore)
        delay(100.milliseconds)
        assertThat(repo.loadNextRecipePageCallCount).isEqualTo(1)
    }

    @Test
    fun loadNextPageLeavesEndReachedUnchangedOnError() = runTest(testDispatcher) {
        repo.loadNextRecipePageResult = RecipesError.FetchError.left()
        viewModel.onEvent(RecipeListIntent.OnLoadMore)
        awaitUntil { repo.loadNextRecipePageCallCount == 1 && !viewModel.isLoadingMore.value }
        assertThat(viewModel.endReached.value).isFalse()
    }

    @Test
    fun refreshResetsEndReachedBeforeReloading() = runTest(testDispatcher) {
        repo.loadNextRecipePageResult = false.right()
        viewModel.onEvent(RecipeListIntent.OnLoadMore)
        awaitUntil { viewModel.endReached.value }

        repo.refreshRecipeListResult = true.right()
        viewModel.onEvent(RecipeListIntent.OnRefresh)
        awaitUntil { repo.refreshRecipeListCallCount == 1 && !viewModel.isLoadingMore.value }
        assertThat(viewModel.endReached.value).isFalse()
    }

    // endregion

    // region Filters and sort

    private val state get() = viewModel.container.stateFlow.value

    /** Side effects wait in a buffer until read, so reading after the intent still sees them. */
    private suspend fun awaitSideEffect(): RecipeListSideEffect = withContext(Dispatchers.Default) {
        withTimeout(3_000.milliseconds) { viewModel.sideEffectFlow.first() }
    }

    @Test
    fun pickingANewSortStartsAtItsDefaultAndPickingItAgainKeepsTheDirection() = runTest(testDispatcher) {
        viewModel.onEvent(RecipeListIntent.OnSortPicked(RecipeSortKey.Name))
        viewModel.onEvent(RecipeListIntent.OnSortDirectionPicked(reversed = true))
        awaitUntil { state.query.sort.reversed }
        viewModel.onEvent(RecipeListIntent.OnSortPicked(RecipeSortKey.Name))
        delay(50.milliseconds)
        assertThat(state.query.sort).isEqualTo(RecipeSort(RecipeSortKey.Name, reversed = true))
        viewModel.onEvent(RecipeListIntent.OnSortPicked(RecipeSortKey.Rating))
        awaitUntil { state.query.sort.key == RecipeSortKey.Rating }
        assertThat(state.query.sort.reversed).isFalse()
    }

    @Test
    fun surpriseMeGetsASeedAndPullToRefreshShufflesIt() = runTest(testDispatcher) {
        viewModel.onEvent(RecipeListIntent.OnSortPicked(RecipeSortKey.Random))
        awaitUntil { state.query.sort.seed != null }
        val first = state.query.sort.seed
        viewModel.onEvent(RecipeListIntent.OnRefresh)
        awaitUntil { state.query.sort.seed != first }
        assertThat(repo.refreshRecipeListCallCount).isEqualTo(0)
    }

    @Test
    fun aShortcutTurnsItsFilterOnAndOff() = runTest(testDispatcher) {
        awaitUntil { state.shortcuts.shortcuts.isNotEmpty() }
        viewModel.onEvent(RecipeListIntent.OnShortcutTapped(ShortcutKeys.QUICK))
        awaitUntil { state.filters.readyIn == ReadyIn.Within30 }
        viewModel.onEvent(RecipeListIntent.OnShortcutTapped(ShortcutKeys.QUICK))
        awaitUntil { state.filters.readyIn == ReadyIn.Any }
    }

    @Test
    fun aPickedIngredientKeepsItsName() = runTest(testDispatcher) {
        viewModel.onEvent(RecipeListIntent.OnOrganizerToggled(OrganizerGroup.Foods, Organizer("f1", "Chicken")))
        awaitUntil { "f1" in state.filters.foods.ids }
        assertThat(state.organizer(OrganizerGroup.Foods, "f1")).isEqualTo("Chicken")
    }

    @Test
    fun filtersAreCountedAndNoMatchesSuggestsWhatToDrop() = runTest(testDispatcher) {
        queries.count = { q -> if (q.filters.favoritesOnly && q.filters.readyIn != ReadyIn.Any) 0 else if (q.filters.favoritesOnly) 2 else 5 }
        viewModel.onEvent(RecipeListIntent.OnFiltersChanged(RecipeFilters(favoritesOnly = true, readyIn = ReadyIn.Within15)))
        awaitUntil { state.resultCount == 0 && state.suggestions.isNotEmpty() }
        assertThat(state.suggestions.map { it.atom }).isEqualTo(listOf(FilterAtom.Favorites, FilterAtom.Time(ReadyIn.Within15)))
        assertThat(state.suggestions.map { it.count }).isEqualTo(listOf(5, 2))
    }

    @Test
    fun countingOnTheDeviceMeansOffline() = runTest(testDispatcher) {
        queries.onDevice = true
        viewModel.onEvent(RecipeListIntent.OnFiltersChanged(RecipeFilters(favoritesOnly = true)))
        awaitUntil { state.offline }
        viewModel.onEvent(RecipeListIntent.OnClearFilters)
        awaitUntil { !state.offline && state.resultCount == null }
    }

    @Test
    fun aTagTappedOnARecipeReplacesEveryFilterAndCanBeUndone() = runTest(testDispatcher) {
        val before = RecipeFilters(favoritesOnly = true, readyIn = ReadyIn.Within15)
        viewModel.onEvent(RecipeListIntent.OnFiltersChanged(before))
        awaitUntil { state.filters == before }
        val pasta = Organizer("t1", "Pasta")
        viewModel.onEvent(RecipeListIntent.OnShowOnly(OrganizerGroup.Tags, pasta, leftCookbook = "Quick dinners"))
        assertThat(awaitSideEffect())
            .isEqualTo(RecipeListSideEffect.ShowingOnly(OrganizerGroup.Tags, pasta, "Quick dinners", before))
        assertThat(state.filters).isEqualTo(RecipeFilters(tags = OrganizerFilter(setOf("t1"))))
    }

    @Test
    fun removingAShortcutFromItsMenuOffersUndo() = runTest(testDispatcher) {
        awaitUntil { state.shortcuts.shortcuts.size == 3 }
        viewModel.onEvent(RecipeListIntent.OnShortcutRemoved(ShortcutKeys.QUICK, fromMenu = true))
        val effect = awaitSideEffect() as RecipeListSideEffect.ShortcutRemoved
        assertThat(effect.index).isEqualTo(1)
        assertThat(shortcuts.settings.value.shortcuts.map { it.key }).isEqualTo(listOf(ShortcutKeys.FAVORITES, ShortcutKeys.NOT_LATELY))
        viewModel.onEvent(RecipeListIntent.OnShortcutRestored(1, RecipeShortcut(ShortcutKeys.QUICK)))
        awaitUntil { shortcuts.settings.value.shortcuts.size == 3 }
        assertThat(shortcuts.settings.value.shortcuts.map { it.key }).isEqualTo(ShortcutKeys.defaults.map { it.key })
    }

    @Test
    fun saveAsCookbookSavesTheCurrentFilters() = runTest(testDispatcher) {
        val filters = RecipeFilters(readyIn = ReadyIn.Within30)
        viewModel.onEvent(RecipeListIntent.OnFiltersChanged(filters))
        awaitUntil { state.filters == filters }
        viewModel.onEvent(RecipeListIntent.OnSaveAsCookbook("  Quick dinners "))
        assertThat(awaitSideEffect()).isEqualTo(RecipeListSideEffect.CookbookSaved("Quick dinners", "new-1"))
        assertThat(cookbooks.created.single()).isEqualTo("Quick dinners" to filters)
    }

    // endregion

    // region Cookbook scope

    @Test
    fun aCookbooksListIsScopedToItAndCountsItsOwnRecipes() = runTest(testDispatcher) {
        queries.count = { if (it.cookbookId == "cb1") (if (it.filters.isEmpty) 7 else 2) else 10 }
        val scoped = RecipeListViewModel(repo, queries, organizers, shortcuts, cookbooks, EmptyMembersRepository(), cookbookId = "cb1")
        assertThat(scoped.stateFlow.value.query.cookbookId).isEqualTo("cb1")
        backgroundScope.launch { scoped.stateFlow.collect {} }
        awaitUntil { scoped.stateFlow.value.libraryCount == 7 }

        scoped.onEvent(RecipeListIntent.OnFiltersChanged(RecipeFilters(favoritesOnly = true)))
        awaitUntil { scoped.stateFlow.value.resultCount == 2 }
        scoped.onEvent(RecipeListIntent.OnClearFilters)
        awaitUntil { scoped.stateFlow.value.filters.isEmpty }
        // Clearing the chips keeps the list inside the cookbook.
        assertThat(scoped.stateFlow.value.query.cookbookId).isEqualTo("cb1")
    }

    // endregion

    // region Learning shortcuts

    /** A clock that stays at noon UTC on [day] (days since the epoch) until moved. */
    private class DayClock(var day: Long) : Clock {
        override fun now(): Instant = Instant.fromEpochSeconds(day * 86_400 + 43_200)
    }

    private fun listOn(clock: DayClock, cookbookId: String? = null) = RecipeListViewModel(
        repo, queries, organizers, shortcuts, cookbooks, EmptyMembersRepository(),
        cookbookId = cookbookId, clock = clock, timeZone = TimeZone.UTC,
    )

    private val dinner = Organizer("c1", "Dinner")
    private val dinnerKey = ShortcutKeys.organizer(OrganizerGroup.Categories, "c1")

    /** Ticks Dinner in a picker and unticks it again, on [vm]'s day. */
    private suspend fun RecipeListViewModel.pickDinner(fromSheet: Boolean = true) {
        onEvent(RecipeListIntent.OnOrganizerToggled(OrganizerGroup.Categories, dinner, fromSheet))
        awaitUntil { "c1" in stateFlow.value.filters.categories.ids }
        onEvent(RecipeListIntent.OnOrganizerToggled(OrganizerGroup.Categories, dinner, fromSheet))
        awaitUntil { stateFlow.value.filters.categories.ids.isEmpty() }
    }

    @Test
    fun aFilterPickedOnThreeDaysJoinsTheRowWhenRecipesOpensWithUndo() = runTest(testDispatcher) {
        val clock = DayClock(20_000)
        val vm = listOn(clock)
        backgroundScope.launch { vm.stateFlow.collect {} }
        repeat(3) {
            vm.pickDinner()
            clock.day++
        }
        awaitUntil { shortcuts.settings.value.usage[dinnerKey]?.days?.size == 3 }
        // The open list doesn't change under the user.
        assertThat(shortcuts.settings.value.shortcuts.none { it.key == dinnerKey }).isTrue()

        val reopened = listOn(clock)
        backgroundScope.launch { reopened.stateFlow.collect {} }
        val effect = withContext(Dispatchers.Default) {
            withTimeout(3_000.milliseconds) { reopened.sideEffectFlow.first() }
        } as RecipeListSideEffect.ShortcutLearned
        assertThat(effect.shortcut.key).isEqualTo(dinnerKey)
        assertThat(effect.shortcut.label).isEqualTo("Dinner")
        assertThat(effect.days).isEqualTo(3)
        assertThat(shortcuts.settings.value.shortcuts.last().isNew).isTrue()

        // Undo takes it out again, and it has to be earned from scratch.
        reopened.onEvent(RecipeListIntent.OnShortcutRemoved(dinnerKey, fromMenu = false))
        awaitUntil { shortcuts.settings.value.shortcuts.none { it.key == dinnerKey } }
        assertThat(shortcuts.settings.value.usage.containsKey(dinnerKey)).isFalse()
    }

    @Test
    fun onlyTheFiltersSheetTeachesShortcuts() = runTest(testDispatcher) {
        val vm = listOn(DayClock(20_000))
        backgroundScope.launch { vm.stateFlow.collect {} }
        vm.pickDinner(fromSheet = false)
        vm.onEvent(RecipeListIntent.OnFiltersChanged(RecipeFilters(minRating = MinRating.Four)))
        awaitUntil { vm.stateFlow.value.filters.minRating == MinRating.Four }
        vm.onEvent(RecipeListIntent.OnFiltersChanged(RecipeFilters(), fromSheet = true))
        awaitUntil { vm.stateFlow.value.filters.isEmpty }
        assertThat(shortcuts.settings.value.usage.isEmpty()).isTrue()

        vm.onEvent(RecipeListIntent.OnFiltersChanged(RecipeFilters(minRating = MinRating.Four), fromSheet = true))
        awaitUntil { shortcuts.settings.value.usage.containsKey(ShortcutKeys.TOP_RATED) }
    }

    @Test
    fun tappingAShortcutKeepsItInTheRow() = runTest(testDispatcher) {
        val clock = DayClock(20_000)
        val vm = listOn(clock)
        backgroundScope.launch { vm.stateFlow.collect {} }
        awaitUntil { shortcuts.settings.value.shortcuts.all { it.lastUsedDay == 20_000L } }
        clock.day = 20_025
        vm.onEvent(RecipeListIntent.OnShortcutTapped(ShortcutKeys.QUICK))
        awaitUntil { shortcuts.settings.value.shortcuts.first { it.key == ShortcutKeys.QUICK }.lastUsedDay == 20_025L }

        clock.day = 20_035
        val reopened = listOn(clock)
        backgroundScope.launch { reopened.stateFlow.collect {} }
        // A month after the first stamp, the two left alone drop; the tapped one stays.
        awaitUntil { shortcuts.settings.value.shortcuts.map { it.key } == listOf(ShortcutKeys.QUICK) }
    }

    @Test
    fun resetForgetsWhatWasLearned() = runTest(testDispatcher) {
        val vm = listOn(DayClock(20_000))
        backgroundScope.launch { vm.stateFlow.collect {} }
        vm.pickDinner()
        awaitUntil { shortcuts.settings.value.usage.isNotEmpty() }
        vm.onEvent(RecipeListIntent.OnShortcutsReset)
        awaitUntil { shortcuts.settings.value.usage.isEmpty() }
        assertThat(shortcuts.settings.value.shortcuts.map { it.key }).isEqualTo(ShortcutKeys.defaults.map { it.key })
    }

    @Test
    fun aCookbooksListLeavesTheRowAlone() = runTest(testDispatcher) {
        shortcuts.settings.value = RecipeShortcutSettings(
            usage = mapOf(dinnerKey to ShortcutUsage("Dinner", listOf(19_998L, 19_999L, 20_000L))),
        )
        val scoped = listOn(DayClock(20_000), cookbookId = "cb1")
        backgroundScope.launch { scoped.stateFlow.collect {} }
        awaitUntil { scoped.stateFlow.value.shortcuts.usage.isNotEmpty() }
        assertThat(shortcuts.settings.value.shortcuts.none { it.key == dinnerKey }).isTrue()
    }

    // endregion
}
