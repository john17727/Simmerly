package dev.juanrincon.opensimmer.recipes.presentation.details

import arrow.core.Either
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.initialload.FakeUserRepository
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.FakeRecipeRepository
import dev.juanrincon.opensimmer.recipes.imports.FakeRecipeImporter
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsSideEffect
import dev.juanrincon.opensimmer.shoppinglists.awaitSideEffectSkippingStates
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
import dev.juanrincon.opensimmer.recipes.aRecipeDetail
import dev.juanrincon.opensimmer.recipes.aRecipeDetailUi
import dev.juanrincon.opensimmer.recipes.aSettings
import dev.juanrincon.opensimmer.recipes.anIngredientUi
import dev.juanrincon.opensimmer.recipes.domain.LoadingResult
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.domain.model.Note
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeMade
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.DuplicateState
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsIntent
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsState
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeTab
import dev.juanrincon.opensimmer.shoppinglists.FakeShoppingListRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeDetailsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeRecipeRepository
    private val importer = FakeRecipeImporter()
    private lateinit var viewModel: RecipeDetailsViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeRecipeRepository()
        viewModel = RecipeDetailsViewModel(
            recipeId = "test-recipe",
            repository = repo,
            shoppingListRepository = FakeShoppingListRepository(),
            userRepository = FakeUserRepository(),
            importer = importer,
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun loadedState() =
        RecipeDetailsState(loading = false, recipe = aRecipeDetailUi(id = "test-recipe"))

    @Test
    fun openingARecipeRemembersItAsViewed() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            cancelAndIgnoreRemainingItems()
        }
        assertThat(repo.recordedRecipeViews).containsExactly("test-recipe")
    }

    // region Initial state

    @Test
    fun initialStateHasEmptyRecipeAndLoadingTrue() {
        val state = viewModel.container.stateFlow.value
        assertThat(state.loading).isTrue()
        assertThat(state.recipe).isEqualTo(RecipeDetailUi.emptyRecipe)
        assertThat(state.error).isNull()
        assertThat(state.showSettings).isFalse()
    }

    // endregion

    // region Rating

    @Test
    fun setRatingSavesTheRatingForTheRecipe() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = RecipeDetailsState(loading = false)) {
            runOnCreate()
            repo.recipeDetailsFlow()
                .emit(Either.Right(LoadingResult.Loaded(aRecipeDetail(id = "test-recipe"))))
            awaitInternalState()

            viewModel.onEvent(RecipeDetailsIntent.SetRating(4.0))

            assertThat(repo.lastSetRatingCall).isEqualTo("test-recipe" to 4.0)
            cancelAndIgnoreRemainingItems()
        }
    }

    // endregion

    // region Init flow

    @Test
    fun observeRecipeEmitsLoadingThenSetsRecipeInState() = runTest(testDispatcher) {
        // Start with loading=false so the Loading emission produces an observable state change
        viewModel.testWithInternalState(this, initialState = RecipeDetailsState(loading = false)) {
            runOnCreate()
            repo.recipeDetailsFlow().emit(Either.Right(LoadingResult.Loading))
            assertThat(awaitInternalState().loading).isTrue()

            repo.recipeDetailsFlow()
                .emit(Either.Right(LoadingResult.Loaded(aRecipeDetail(id = "test-recipe"))))
            val state = awaitInternalState()
            assertThat(state.loading).isFalse()
            assertThat(state.recipe.id).isEqualTo("test-recipe")
            assertThat(state.error).isNull()
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun observeRecipeFetchErrorWhenNoRecipeLoadedSetsErrorState() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            repo.recipeDetailsFlow().emit(Either.Left(RecipesError.FetchError))
            val state = awaitInternalState()
            assertThat(state.error).isEqualTo(RecipesError.FetchError)
            assertThat(state.loading).isFalse()
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun refreshFailureWithACachedRecipeKeepsItAndOnlyShowsAMessage() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            repo.recipeDetailsFlow().emit(Either.Right(LoadingResult.Loaded(aRecipeDetail(id = "cached"))))
            awaitInternalState()

            repo.recipeDetailsFlow().emit(Either.Left(RecipesError.FetchError))

            val message = awaitSideEffectSkippingStates()
            assertThat(message).isEqualTo(
                RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.SomethingWentWrong))
            )
            assertThat(viewModel.container.stateFlow.value.error).isNull()
            assertThat(viewModel.container.stateFlow.value.recipe.id).isEqualTo("cached")
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun pullToRefreshRefetchesTheRecipeAndShowsThePullIndicatorOnlyWhileItRuns() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            val gate = CompletableDeferred<Unit>()
            repo.refreshRecipeGate = gate
            viewModel.onEvent(RecipeDetailsIntent.Refresh)

            val running = awaitStateMatching { it.isPullRefreshing }
            // The thin background-refresh bar is a different, automatic refresh.
            assertThat(running.isRefreshing).isFalse()
            gate.complete(Unit)
            assertThat(awaitStateMatching { !it.isPullRefreshing }.isPullRefreshing).isFalse()
            assertThat(repo.refreshedRecipeIds).containsExactly("test-recipe")
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun failedPullToRefreshShowsAMessageAndStopsTheIndicator() = runTest(testDispatcher) {
        repo.refreshRecipeResult = Either.Left(RecipesError.FetchError)
        viewModel.testWithInternalState(this) {
            runOnCreate()
            viewModel.onEvent(RecipeDetailsIntent.Refresh)

            val message = awaitSideEffectSkippingStates()
            assertThat(message).isEqualTo(
                RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.SomethingWentWrong))
            )
            assertThat(viewModel.container.stateFlow.value.isPullRefreshing).isFalse()
            cancelAndIgnoreRemainingItems()
        }
    }

    // endregion

    // region Delete

    @Test
    fun requestingDeleteAsksForConfirmationAndDismissingCancelsIt() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = RecipeDetailsState(loading = false)) {
            viewModel.onEvent(RecipeDetailsIntent.RequestDelete)
            awaitStateMatching { it.showDeleteConfirm }
            viewModel.onEvent(RecipeDetailsIntent.DismissDelete)
            awaitStateMatching { !it.showDeleteConfirm }
            assertThat(repo.deletedRecipeIds).isEqualTo(emptyList())
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun confirmingDeleteDeletesTheRecipeAndPostsRecipeDeleted() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = RecipeDetailsState(loading = false)) {
            viewModel.onEvent(RecipeDetailsIntent.ConfirmDelete)

            assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeDetailsSideEffect.RecipeDeleted)
            assertThat(repo.deletedRecipeIds).containsExactly("test-recipe")
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun aFailedDeleteShowsAMessageAndClearsIsDeleting() = runTest(testDispatcher) {
        repo.deleteRecipeResult = Either.Left(RecipesError.DeleteError)
        viewModel.testWithInternalState(this, initialState = RecipeDetailsState(loading = false)) {
            viewModel.onEvent(RecipeDetailsIntent.ConfirmDelete)

            assertThat(awaitSideEffectSkippingStates()).isEqualTo(
                RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.RecipeDeleteFailed))
            )
            assertThat(viewModel.container.stateFlow.value.isDeleting).isFalse()
            cancelAndIgnoreRemainingItems()
        }
    }

    // endregion

    // region Made today

    @Test
    fun markingMadeOffersUndoWithWhatWasRecorded() = runTest(testDispatcher) {
        val made = RecipeMade("event-9", previousLastMade = null)
        repo.recordRecipeMadeResult = Either.Right(made)
        viewModel.testWithInternalState(this, initialState = loadedState()) {
            viewModel.onEvent(RecipeDetailsIntent.MarkMadeToday)

            assertThat(awaitSideEffectSkippingStates()).isEqualTo(
                RecipeDetailsSideEffect.MarkedMade(UiText.Resource(StringKey.RecipeMadeToday), made)
            )
            viewModel.onEvent(RecipeDetailsIntent.UndoMadeToday(made))
            assertThat(repo.lastUndoRecipeMadeCall).isEqualTo("test-recipe" to made)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun aSecondTapWhileSavingIsIgnored() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        repo.recordRecipeMadeGate = gate
        viewModel.testWithInternalState(this, initialState = loadedState()) {
            viewModel.onEvent(RecipeDetailsIntent.MarkMadeToday)
            viewModel.onEvent(RecipeDetailsIntent.MarkMadeToday)
            gate.complete(Unit)

            awaitSideEffectSkippingStates()
            assertThat(repo.recordRecipeMadeCallCount).isEqualTo(1)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun failingToMarkOrUndoShowsAMessage() = runTest(testDispatcher) {
        repo.recordRecipeMadeResult = Either.Left(RecipesError.UpdateError)
        repo.undoRecipeMadeResult = Either.Left(RecipesError.UpdateError)
        viewModel.testWithInternalState(this, initialState = loadedState()) {
            viewModel.onEvent(RecipeDetailsIntent.MarkMadeToday)
            assertThat(awaitSideEffectSkippingStates()).isEqualTo(
                RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.RecipeMadeFailed))
            )
            viewModel.onEvent(RecipeDetailsIntent.UndoMadeToday(RecipeMade("event-1", null)))
            assertThat(awaitSideEffectSkippingStates()).isEqualTo(
                RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.RecipeMadeUndoFailed))
            )
            cancelAndIgnoreRemainingItems()
        }
    }

    // endregion

    // region Duplicate

    @Test
    fun duplicatingOpensTheCopyUnderItsTrimmedName() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = loadedState()) {
            viewModel.onEvent(RecipeDetailsIntent.RequestDuplicate)
            awaitStateMatching { it.duplicate != null }
            viewModel.onEvent(RecipeDetailsIntent.DuplicateNameChanged(" Weeknight\ntacos "))
            viewModel.onEvent(RecipeDetailsIntent.ConfirmDuplicate)

            assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeDetailsSideEffect.RecipeDuplicated("copy-1"))
            assertThat(repo.duplicateRecipeCalls).containsExactly("test-recipe" to "Weeknight tacos")
            assertThat(viewModel.container.stateFlow.value.duplicate).isNull()
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun aBlankNameIsNotSent() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = loadedState().copy(duplicate = DuplicateState("  "))) {
            viewModel.onEvent(RecipeDetailsIntent.ConfirmDuplicate)
            assertThat(repo.duplicateRecipeCalls.isEmpty()).isTrue()
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun aFailedDuplicateKeepsTheDialogAndItsName() = runTest(testDispatcher) {
        repo.duplicateRecipeResult = Either.Left(RecipesError.UpdateError)
        viewModel.testWithInternalState(this, initialState = loadedState().copy(duplicate = DuplicateState("Mine"))) {
            viewModel.onEvent(RecipeDetailsIntent.ConfirmDuplicate)
            val dialog = awaitStateMatching { it.duplicate?.failed == true }.duplicate
            assertThat(dialog).isEqualTo(DuplicateState("Mine", isSubmitting = false, failed = true))
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun offlineDuplicateShowsAMessageInsteadOfTheDialog() = runTest(testDispatcher) {
        importer.reachable = false
        viewModel.testWithInternalState(this, initialState = loadedState()) {
            viewModel.onEvent(RecipeDetailsIntent.RequestDuplicate)
            assertThat(awaitSideEffectSkippingStates()).isEqualTo(
                RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.RecipeDuplicateOffline))
            )
            assertThat(viewModel.container.stateFlow.value.duplicate).isNull()
            cancelAndIgnoreRemainingItems()
        }
    }

    // endregion

    // region Tabs

    private suspend fun loadedTabs(recipe: dev.juanrincon.opensimmer.recipes.domain.model.RecipeDetail) =
        kotlinx.coroutines.test.TestScope(testDispatcher).let { scope ->
            var tabs = emptyList<RecipeTab>()
            viewModel.testWithInternalState(scope, initialState = RecipeDetailsState(loading = false)) {
                runOnCreate()
                repo.recipeDetailsFlow().emit(Either.Right(LoadingResult.Loading))
                awaitInternalState()
                repo.recipeDetailsFlow().emit(Either.Right(LoadingResult.Loaded(recipe)))
                tabs = awaitInternalState().mobileTabs
                cancelAndIgnoreRemainingItems()
            }
            tabs
        }

    @Test
    fun tabsAreOverviewIngredientsInstructionsWhenNoNotesOrNutrition() = runTest(testDispatcher) {
        assertThat(loadedTabs(aRecipeDetail())).isEqualTo(
            listOf(RecipeTab.Overview, RecipeTab.Ingredients, RecipeTab.Instructions)
        )
    }

    @Test
    fun tabsIncludeNotesAndNutritionWhenPresent() = runTest(testDispatcher) {
        val recipe = aRecipeDetail(
            notes = listOf(Note(id = 1, title = "Tip", text = "Salt early")),
            settings = aSettings(showNutrition = true)
        )
        assertThat(loadedTabs(recipe)).isEqualTo(
            listOf(
                RecipeTab.Overview, RecipeTab.Ingredients, RecipeTab.Instructions,
                RecipeTab.Notes, RecipeTab.Nutrition
            )
        )
    }

    // endregion

    // region Serving updates

    @Test
    fun addServingIncrementsServingsAndScalesIngredients() = runTest(testDispatcher) {
        val loadedState = RecipeDetailsState(
            loading = false,
            recipe = aRecipeDetailUi(
                servings = 4.0,
                ingredients = listOf(anIngredientUi(quantity = 100.0))
            )
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(RecipeDetailsIntent.AddServing)
            val state = awaitInternalState()
            assertThat(state.recipe.servings).isEqualTo(5.0)
            assertThat(state.recipe.ingredients[0].quantity).isEqualTo(125.0)
        }
    }

    @Test
    fun removeServingDecrementsServings() = runTest(testDispatcher) {
        val loadedState = RecipeDetailsState(
            loading = false,
            recipe = aRecipeDetailUi(servings = 4.0)
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(RecipeDetailsIntent.RemoveServing)
            assertThat(awaitInternalState().recipe.servings).isEqualTo(3.0)
        }
    }

    @Test
    fun removeServingClampsAtOneAndEmitsNoStateChange() = runTest(testDispatcher) {
        val loadedState = RecipeDetailsState(
            loading = false,
            recipe = aRecipeDetailUi(servings = 1.0)
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(RecipeDetailsIntent.RemoveServing)
            // clamped (1.0) == current (1.0) → early return, no reduce called
        }
        assertThat(viewModel.container.stateFlow.value.recipe.servings).isEqualTo(1.0)
    }

    // endregion

    // region Settings UI

    @Test
    fun showSettingsSetsShowSettingsTrue() = runTest(testDispatcher) {
        val loadedState = RecipeDetailsState(loading = false, recipe = aRecipeDetailUi())
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(RecipeDetailsIntent.ShowSettings)
            assertThat(awaitInternalState().showSettings).isTrue()
        }
    }

    @Test
    fun dismissSettingsSetsShowSettingsFalse() = runTest(testDispatcher) {
        val loadedState = RecipeDetailsState(
            loading = false,
            recipe = aRecipeDetailUi(),
            showSettings = true
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(RecipeDetailsIntent.DismissSettings)
            assertThat(awaitInternalState().showSettings).isFalse()
        }
    }

    // endregion

    // region UpdateSettings

    @Test
    fun updateSettingsOptimisticallyUpdatesRecipeSettingsInState() = runTest(testDispatcher) {
        val newSettings = aSettings(showNutrition = true, disableComments = false)
        val loadedState = RecipeDetailsState(loading = false, recipe = aRecipeDetailUi())
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(RecipeDetailsIntent.UpdateSettings(newSettings))
            assertThat(awaitInternalState().recipe.settings).isEqualTo(newSettings)
        }
    }

    @Test
    fun updateSettingsCallsRepository() = runTest(testDispatcher) {
        val newSettings = aSettings(showNutrition = true)
        val loadedState = RecipeDetailsState(
            loading = false,
            recipe = aRecipeDetailUi(id = "test-recipe")
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(RecipeDetailsIntent.UpdateSettings(newSettings))
            awaitInternalState() // optimistic update
        }
        assertThat(repo.lastUpdateSettingsCall?.first).isEqualTo("test-recipe")
        assertThat(repo.lastUpdateSettingsCall?.second).isEqualTo(newSettings)
    }

    // endregion
}
