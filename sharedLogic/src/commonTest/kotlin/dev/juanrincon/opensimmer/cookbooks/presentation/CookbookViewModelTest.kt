package dev.juanrincon.opensimmer.cookbooks.presentation

import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookError
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookIntent
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookSideEffect
import dev.juanrincon.opensimmer.recipes.FakeCookbookRepository
import dev.juanrincon.opensimmer.recipes.aCookbook
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class CookbookViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeCookbookRepository
    private lateinit var viewModel: CookbookViewModel

    private val state get() = viewModel.stateFlow.value

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeCookbookRepository()
        repo.cookbooks.value = listOf(
            aCookbook(id = "mine", name = "Quick", filters = RecipeFilters(favoritesOnly = true), public = true),
            aCookbook(id = "theirs", name = "Baking", isMine = false),
        )
        viewModel = CookbookViewModel("mine", repo)
    }

    /** Orbit runs a container's onCreate on its first collection, as the screen's would. */
    private fun TestScope.start(vm: CookbookViewModel) {
        backgroundScope.launch { vm.stateFlow.collect {} }
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun awaitUntil(condition: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(3_000.milliseconds) { while (!condition()) delay(5.milliseconds) }
    }

    private suspend fun awaitSideEffect(vm: CookbookViewModel = viewModel): CookbookSideEffect =
        withContext(Dispatchers.Default) { withTimeout(3_000.milliseconds) { vm.sideEffectFlow.first() } }

    @Test
    fun opensTheCookbookAndDropsItsNewTag() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { state.loaded }
        assertThat(state.cookbook?.name).isEqualTo("Quick")
        awaitUntil { "seen:mine" in repo.events }
    }

    @Test
    fun savingDetailsTrimsThemAndKeepsTheFilter() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { state.loaded }
        viewModel.onEvent(CookbookIntent.OnSaveDetails("  Quicker ", " Fast ", public = false))
        assertThat(awaitSideEffect()).isEqualTo(CookbookSideEffect.DetailsSaved)
        assertThat(repo.updates.single()).isEqualTo(FakeCookbookRepository.Update("mine", "Quicker", "Fast", false, null))
    }

    @Test
    fun aBlankNameIsNotSaved() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { state.loaded }
        viewModel.onEvent(CookbookIntent.OnSaveDetails("   ", "", public = false))
        delay(50.milliseconds)
        assertThat(repo.updates).isEmpty()
    }

    @Test
    fun savingFiltersKeepsTheDetails() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { state.loaded }
        val filters = RecipeFilters(readyIn = ReadyIn.Within30)
        viewModel.onEvent(CookbookIntent.OnSaveFilters(filters))
        assertThat(awaitSideEffect()).isEqualTo(CookbookSideEffect.FiltersSaved)
        assertThat(repo.updates.single()).isEqualTo(FakeCookbookRepository.Update("mine", "Quick", "", true, filters))
    }

    @Test
    fun aFailedSaveSaysSo() = runTest(testDispatcher) {
        start(viewModel)
        repo.updateResult = CookbookError.Network.left()
        awaitUntil { state.loaded }
        viewModel.onEvent(CookbookIntent.OnSaveDetails("Quick", "", public = true))
        assertThat(awaitSideEffect()).isEqualTo(CookbookSideEffect.SaveFailed)
    }

    @Test
    fun deletingHidesItAndHandsTheUndoOn() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { state.loaded }
        viewModel.onEvent(CookbookIntent.OnDelete)
        assertThat(awaitSideEffect()).isEqualTo(CookbookSideEffect.Deleted("mine", "Quick"))
        assertThat(repo.events.filter { it.startsWith("markDeleted") }).containsExactly("markDeleted:mine")
    }

    @Test
    fun anotherHouseholdsCookbookCantBeDeleted() = runTest(testDispatcher) {
        start(viewModel)
        val theirs = CookbookViewModel("theirs", repo)
        start(theirs)
        awaitUntil { theirs.stateFlow.value.loaded }
        theirs.onEvent(CookbookIntent.OnDelete)
        delay(50.milliseconds)
        assertThat(repo.events.filter { it.startsWith("markDeleted") }).isEmpty()
    }

    @Test
    fun copyingOpensTheCopy() = runTest(testDispatcher) {
        start(viewModel)
        repo.copyResult = aCookbook(id = "copy", name = "Baking").right()
        val theirs = CookbookViewModel("theirs", repo)
        start(theirs)
        awaitUntil { theirs.stateFlow.value.loaded }
        theirs.onEvent(CookbookIntent.OnCopy)
        assertThat(awaitSideEffect(theirs)).isEqualTo(CookbookSideEffect.Copied("copy", "Baking"))
    }

    @Test
    fun thePublicLinkIsMealiesCookbookPage() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { state.loaded }
        viewModel.onEvent(CookbookIntent.OnCopyPublicLink)
        assertThat(awaitSideEffect()).isEqualTo(CookbookSideEffect.CopyLink("https://mealie.test/g/home/cookbooks/mine"))
    }

    @Test
    fun editInMealieWithoutTheServerSaysSo() = runTest(testDispatcher) {
        start(viewModel)
        repo.urlResult = CookbookError.Network.left()
        awaitUntil { state.loaded }
        viewModel.onEvent(CookbookIntent.OnEditInMealie)
        assertThat(awaitSideEffect()).isEqualTo(CookbookSideEffect.MealieUnreachable)
    }
}
