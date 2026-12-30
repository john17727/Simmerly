package dev.juanrincon.opensimmer.shoppinglists.presentation.detail

import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.settings.FakeSettingsRepository
import dev.juanrincon.opensimmer.shoppinglists.FakeShoppingListRepository
import dev.juanrincon.opensimmer.shoppinglists.aFood
import dev.juanrincon.opensimmer.shoppinglists.aLabel
import dev.juanrincon.opensimmer.shoppinglists.aShoppingList
import dev.juanrincon.opensimmer.shoppinglists.anItem
import dev.juanrincon.opensimmer.shoppinglists.awaitSideEffectSkippingStates
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
import dev.juanrincon.opensimmer.shoppinglists.domain.ShoppingListError
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.FoodOptionUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ItemGrouping
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.SectionKind
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.DetailDialog
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailIntent
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailSideEffect
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.testWithInternalState

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingListDetailViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeShoppingListRepository
    private lateinit var viewModel: ShoppingListDetailViewModel
    private lateinit var settings: FakeSettingsRepository

    private val produce = aLabel("produce", "Produce")
    private val list = aShoppingList(
        items = listOf(
            anItem(id = "onion", food = aFood(name = "onion"), label = produce, position = 0),
            anItem(id = "napkins", note = "Napkins", position = 1),
            anItem(id = "cumin", note = "Cumin", checked = true, position = 2),
        ),
        labelOrder = listOf("produce"),
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeShoppingListRepository()
        repo.lists.value = listOf(list)
        settings = FakeSettingsRepository()
        viewModel = ShoppingListDetailViewModel("list-1", repo, settings)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun stateSummarisesTheObservedList() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            val state = awaitStateMatching { it.name != null && !it.isLoading }
            assertThat(state.remainingCount).isEqualTo(2)
            assertThat(state.checkedCount).isEqualTo(1)
            assertThat(state.sections.map { it.kind }).containsExactly(SectionKind.Aisle, SectionKind.NoAisle)
            assertThat(state.checkedItems.map { it.id }).containsExactly("cumin")
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun withCheckedToBottomOffCheckedItemsStayInTheirSectionAndTheCardIsEmpty() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.name != null && it.checkedItems.isNotEmpty() }
            settings.setCheckedToBottom(false)
            val state = awaitStateMatching { !it.checkedToBottom }
            assertThat(state.checkedItems).isEmpty()
            // Cumin has no aisle, so it stays in "No aisle" after napkins, in list order.
            assertThat(state.sections.last().items.map { it.id }).containsExactly("napkins", "cumin")
            assertThat(state.checkedCount).isEqualTo(1)

            settings.setCheckedToBottom(true)
            val back = awaitStateMatching { it.checkedToBottom }
            assertThat(back.checkedItems.map { it.id }).containsExactly("cumin")
            assertThat(back.sections.last().items.map { it.id }).containsExactly("napkins")
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun switchingToByRecipeRegroupsItems() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.name != null }
            viewModel.onEvent(ShoppingListDetailIntent.OnGroupingSelected(ItemGrouping.ByRecipe))
            val state = awaitStateMatching { it.grouping == ItemGrouping.ByRecipe }
            assertThat(state.sections.map { it.kind }).containsExactly(SectionKind.AddedByHand)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun togglingASectionCollapsesAndExpandsIt() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            val loaded = awaitStateMatching { it.sections.isNotEmpty() }
            val key = loaded.sections.first().key

            viewModel.onEvent(ShoppingListDetailIntent.OnSectionToggled(key))
            assertThat(awaitStateMatching { key in it.collapsedSections }.collapsedSections).isEqualTo(setOf(key))

            viewModel.onEvent(ShoppingListDetailIntent.OnSectionToggled(key))
            awaitStateMatching { it.collapsedSections.isEmpty() }
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun showingAnItemOpensItsSectionAndMarksItForAMoment() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            val loaded = awaitStateMatching { it.sections.isNotEmpty() }
            val aisle = loaded.sections.first { section -> section.items.any { it.id == "onion" } }.key
            viewModel.onEvent(ShoppingListDetailIntent.OnSectionToggled(aisle))
            awaitStateMatching { aisle in it.collapsedSections }

            viewModel.onEvent(ShoppingListDetailIntent.OnShowItem("onion"))
            assertThat(awaitStateMatching { it.highlightedItemId == "onion" }.collapsedSections).isEmpty()
            awaitStateMatching { it.highlightedItemId == null }
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun showingACheckedItemOpensTheCheckedCard() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.checkedItems.isNotEmpty() }
            viewModel.onEvent(ShoppingListDetailIntent.OnCheckedExpandedToggled)
            awaitStateMatching { !it.checkedExpanded }

            viewModel.onEvent(ShoppingListDetailIntent.OnShowItem("cumin"))
            assertThat(awaitStateMatching { it.highlightedItemId == "cumin" }.checkedExpanded).isEqualTo(true)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun toggleAllCollapsesEverySectionThenExpandsThemAgain() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            val loaded = awaitStateMatching { it.sections.isNotEmpty() }
            val keys = loaded.sections.map { it.key }.toSet()

            // With one section already collapsed, "Collapse all" still applies to every section.
            viewModel.onEvent(ShoppingListDetailIntent.OnSectionToggled(keys.first()))
            awaitStateMatching { it.collapsedSections.isNotEmpty() }
            viewModel.onEvent(ShoppingListDetailIntent.OnToggleAllSectionsClicked)
            val collapsed = awaitStateMatching { it.collapsedSections == keys }
            assertThat(collapsed.anySectionExpanded).isEqualTo(false)

            viewModel.onEvent(ShoppingListDetailIntent.OnToggleAllSectionsClicked)
            val expanded = awaitStateMatching { it.collapsedSections.isEmpty() }
            assertThat(expanded.anySectionExpanded).isEqualTo(true)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun checkAllChecksTheRemainingItemsAndUndoUnchecksOnlyThose() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.name != null }

            viewModel.onEvent(ShoppingListDetailIntent.OnCheckAllClicked)
            assertThat(awaitSideEffectSkippingStates()).isEqualTo(ShoppingListDetailSideEffect.ShowCheckedAll(2))
            viewModel.onEvent(ShoppingListDetailIntent.OnUndoCheckAllClicked)

            // "cumin" was already checked, so undo leaves it alone.
            assertThat(repo.checkedCalls).containsExactly(
                Triple("list-1", setOf("onion", "napkins"), true),
                Triple("list-1", setOf("onion", "napkins"), false),
            )
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun uncheckAllUnchecksEveryCheckedItem() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.name != null }
            viewModel.onEvent(ShoppingListDetailIntent.OnUncheckAllClicked)
            assertThat(repo.checkedCalls).containsExactly(Triple("list-1", setOf("cumin"), false))
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun failedCheckShowsAMessage() = runTest(testDispatcher) {
        repo.writeResult = ShoppingListError.UpdateError.left()
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(ShoppingListDetailIntent.OnItemCheckedChanged("onion", true))
            assertThat(awaitSideEffectSkippingStates())
                .isInstanceOf(ShoppingListDetailSideEffect.ShowMessage::class)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun addingAnItemSendsTrimmedTextAndClearsTheField() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(ShoppingListDetailIntent.OnAddTextChanged("  Paper towels "))
            awaitStateMatching { it.addText.isNotEmpty() }
            viewModel.onEvent(ShoppingListDetailIntent.OnAddItemSubmitted)
            awaitStateMatching { it.addText.isEmpty() && !it.isAdding }
            assertThat(repo.addedItems).containsExactly("list-1" to "Paper towels")
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun savingTheEditorUpdatesFoodAndTakesTheFoodsAisle() = runTest(testDispatcher) {
        repo.foodsResult = listOf(aFood(id = "food-milk", name = "milk", labelId = "dairy")).right()
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.name != null }
            viewModel.onEvent(ShoppingListDetailIntent.OnEditItemClicked("napkins"))
            awaitStateMatching { it.editor != null }
            viewModel.onEvent(ShoppingListDetailIntent.OnEditorFoodQueryChanged("mil"))
            val searched = awaitStateMatching { it.foodSuggestions.isNotEmpty() }
            assertThat(searched.foodSuggestions).containsExactly(FoodOptionUi("food-milk", UiText.Dynamic("milk")))

            viewModel.onEvent(ShoppingListDetailIntent.OnEditorFoodSelected(FoodOptionUi("food-milk", UiText.Dynamic("milk"))))
            viewModel.onEvent(ShoppingListDetailIntent.OnEditorNoteChanged("oat"))
            viewModel.onEvent(ShoppingListDetailIntent.OnEditorSaveClicked)
            awaitStateMatching { it.editor == null }

            val saved = repo.updatedItems.single()
            assertThat(saved.food?.id).isEqualTo("food-milk")
            assertThat(saved.labelId).isEqualTo("dairy")
            assertThat(saved.note).isEqualTo("oat")
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun typingOverAChosenFoodUnchoosesIt() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.name != null }
            viewModel.onEvent(ShoppingListDetailIntent.OnEditItemClicked("onion"))
            awaitStateMatching { it.editor?.food != null }
            viewModel.onEvent(ShoppingListDetailIntent.OnEditorFoodQueryChanged("oni"))
            val state = awaitStateMatching { it.editor?.foodQuery == "oni" }
            assertThat(state.editor?.food).isEqualTo(null)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun deletingTheListNavigatesBack() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(ShoppingListDetailIntent.OnDeleteListClicked)
            awaitStateMatching { it.dialog == DetailDialog.ConfirmDelete }
            viewModel.onEvent(ShoppingListDetailIntent.OnDeleteListConfirmed)
            assertThat(awaitSideEffectSkippingStates()).isEqualTo(ShoppingListDetailSideEffect.NavigateBack)
            assertThat(repo.deletedLists).containsExactly("list-1")
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun failedRefreshOfAStoredListKeepsItAndOnlyShowsAMessage() = runTest(testDispatcher) {
        repo.refreshListResult = ShoppingListError.FetchError.left()
        viewModel.testWithInternalState(this) {
            runOnCreate()
            val message = awaitSideEffectSkippingStates()
            assertThat(message).isEqualTo(
                ShoppingListDetailSideEffect.ShowMessage(UiText.Resource(StringKey.ShoppingListLoadFailed))
            )
            val state = viewModel.container.stateFlow.value
            assertThat(state.isLoading).isEqualTo(false)
            assertThat(state.error).isNull()
            assertThat(state.name != null).isEqualTo(true)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun failedRefreshWithNothingStoredBlocksWithAnError() = runTest(testDispatcher) {
        repo.lists.value = null
        repo.refreshListResult = ShoppingListError.FetchError.left()
        viewModel.testWithInternalState(this) {
            runOnCreate()
            val state = awaitStateMatching { it.error != null }
            assertThat(state.isLoading).isEqualTo(false)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun refreshingAStoredListShowsTheRefreshIndicatorUntilItFinishes() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        repo.refreshListGate = gate
        viewModel.testWithInternalState(this) {
            runOnCreate()
            val running = awaitStateMatching { it.isRefreshing }
            // The list is already on screen, so it is not the blocking first load.
            assertThat(running.isLoading).isEqualTo(false)

            gate.complete(Unit)

            assertThat(awaitStateMatching { !it.isRefreshing }.isRefreshing).isEqualTo(false)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun theFirstLoadOfAListNotStoredYetIsNotARefresh() = runTest(testDispatcher) {
        repo.lists.value = null
        repo.refreshListGate = CompletableDeferred()
        viewModel.testWithInternalState(this) {
            runOnCreate()
            val state = viewModel.container.stateFlow.value
            assertThat(state.isLoading).isEqualTo(true)
            assertThat(state.isRefreshing).isEqualTo(false)
            cancelAndIgnoreRemainingItems()
        }
    }
}
