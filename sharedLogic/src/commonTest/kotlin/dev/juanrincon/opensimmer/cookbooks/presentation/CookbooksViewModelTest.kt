package dev.juanrincon.opensimmer.cookbooks.presentation

import arrow.core.left
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookError
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksIntent
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksSideEffect
import dev.juanrincon.opensimmer.recipes.FakeCookbookRepository
import dev.juanrincon.opensimmer.recipes.aCookbook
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
class CookbooksViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeCookbookRepository
    private lateinit var viewModel: CookbooksViewModel

    private val state get() = viewModel.stateFlow.value

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeCookbookRepository()
        repo.cookbooks.value = listOf(
            aCookbook(id = "a", name = "Quick", position = 1),
            aCookbook(id = "b", name = "Wok", position = 2),
            aCookbook(id = "c", name = "Baking", isMine = false),
        )
        viewModel = CookbooksViewModel(repo)
    }

    /** Orbit runs a container's onCreate on its first collection, as the screen's would. */
    private fun TestScope.start(vm: CookbooksViewModel) {
        backgroundScope.launch { vm.stateFlow.collect {} }
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Intents run on orbit's own dispatcher, so wait (in real time) for their effects. */
    private suspend fun awaitUntil(condition: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(3_000.milliseconds) { while (!condition()) delay(5.milliseconds) }
    }

    private suspend fun awaitSideEffect(): CookbooksSideEffect = withContext(Dispatchers.Default) {
        withTimeout(3_000.milliseconds) { viewModel.sideEffectFlow.first() }
    }

    @Test
    fun splitsTheUsersCookbooksFromOtherHouseholdsAndRefreshes() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { state.loaded }
        assertThat(state.mine.map { it.id }).containsExactly("a", "b")
        assertThat(state.others.map { it.id }).containsExactly("c")
        assertThat(state.shelf.map { it.id }).containsExactly("a", "b", "c")
        awaitUntil { repo.refreshes == 1 }
    }

    @Test
    fun comingBackToTheScreenRefreshes() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { repo.refreshes == 1 }
        viewModel.onEvent(CookbooksIntent.OnResumed)
        awaitUntil { repo.refreshes == 2 }
    }

    @Test
    fun reorderingSendsTheNewOrderOnDone() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { state.loaded }
        viewModel.onEvent(CookbooksIntent.OnStartReorder)
        viewModel.onEvent(CookbooksIntent.OnMove("b", -1))
        awaitUntil { state.mine.first().id == "b" }
        // Out of range: ignored.
        viewModel.onEvent(CookbooksIntent.OnMove("b", -1))
        viewModel.onEvent(CookbooksIntent.OnDoneReorder)
        assertThat(awaitSideEffect()).isEqualTo(CookbooksSideEffect.OrderSaved)
        assertThat(repo.reorders.single()).containsExactly("b", "a")
        assertThat(state.isReordering).isFalse()
    }

    @Test
    fun doneWithoutMovingSendsNothing() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { state.loaded }
        viewModel.onEvent(CookbooksIntent.OnStartReorder)
        awaitUntil { state.isReordering }
        viewModel.onEvent(CookbooksIntent.OnDoneReorder)
        awaitUntil { !state.isReordering }
        delay(50.milliseconds)
        assertThat(repo.reorders).isEmpty()
    }

    @Test
    fun aFailedReorderSaysSo() = runTest(testDispatcher) {
        start(viewModel)
        repo.reorderResult = CookbookError.Network.left()
        awaitUntil { state.loaded }
        viewModel.onEvent(CookbooksIntent.OnStartReorder)
        viewModel.onEvent(CookbooksIntent.OnMove("a", 1))
        awaitUntil { state.mine.first().id == "b" }
        viewModel.onEvent(CookbooksIntent.OnDoneReorder)
        assertThat(awaitSideEffect()).isEqualTo(CookbooksSideEffect.OrderSaveFailed)
    }

    @Test
    fun theDraftOrderSurvivesACacheUpdateWhileReordering() = runTest(testDispatcher) {
        start(viewModel)
        awaitUntil { state.loaded }
        viewModel.onEvent(CookbooksIntent.OnStartReorder)
        viewModel.onEvent(CookbooksIntent.OnMove("a", 1))
        awaitUntil { state.mine.first().id == "b" }
        repo.cookbooks.value = repo.cookbooks.value.map { it.copy(total = 3) }
        awaitUntil { state.mine.all { it.total == 3 } }
        assertThat(state.mine.map { it.id }).containsExactly("b", "a")
        assertThat(state.isReordering).isTrue()
    }

    @Test
    fun undoAndCommitReachTheRepository() = runTest(testDispatcher) {
        start(viewModel)
        viewModel.onEvent(CookbooksIntent.OnUndoDelete("a"))
        viewModel.onEvent(CookbooksIntent.OnCommitDelete("b"))
        awaitUntil { repo.events.size == 3 }
        // endUndo is outside the intents, so it may come before the undo.
        assertThat(repo.events.sorted()).containsExactly("commit:b", "endUndo:b", "undo:a")
    }

    @Test
    fun aFailedCommitSaysSoButAnAlreadyDeletedOneDoesNot() = runTest(testDispatcher) {
        start(viewModel)
        repo.commitResult = CookbookError.NotFound.left()
        viewModel.onEvent(CookbooksIntent.OnCommitDelete("a"))
        awaitUntil { repo.events.isNotEmpty() }
        repo.commitResult = CookbookError.Network.left()
        viewModel.onEvent(CookbooksIntent.OnCommitDelete("b"))
        assertThat(awaitSideEffect()).isEqualTo(CookbooksSideEffect.DeleteFailed)
    }
}
