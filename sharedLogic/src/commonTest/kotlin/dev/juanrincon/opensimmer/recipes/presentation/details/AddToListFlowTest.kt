package dev.juanrincon.opensimmer.recipes.presentation.details

import arrow.core.Either
import arrow.core.left
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.initialload.FakeUserRepository
import dev.juanrincon.opensimmer.recipes.aRecipeDetail
import dev.juanrincon.opensimmer.recipes.aRecipeDetailUi
import dev.juanrincon.opensimmer.recipes.anIngredient
import dev.juanrincon.opensimmer.recipes.anIngredientUi
import dev.juanrincon.opensimmer.recipes.domain.LoadingResult
import dev.juanrincon.opensimmer.recipes.domain.model.Ingredient
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListState
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListStep
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListTarget
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsIntent
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsSideEffect
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsState
import dev.juanrincon.opensimmer.recipes.FakeRecipeRepository
import dev.juanrincon.opensimmer.recipes.imports.FakeRecipeImporter
import dev.juanrincon.opensimmer.shoppinglists.FakeShoppingListRepository
import dev.juanrincon.opensimmer.shoppinglists.aRecipe
import dev.juanrincon.opensimmer.shoppinglists.aShoppingList
import dev.juanrincon.opensimmer.shoppinglists.awaitSideEffectSkippingStates
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
import dev.juanrincon.opensimmer.shoppinglists.domain.ShoppingListError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private typealias DetailsTestContext = OrbitScopedTestContextInternal<
    RecipeDetailsState, RecipeDetailsState, RecipeDetailsSideEffect, RecipeDetailsViewModel>

/** The recipe's "Add to shopping list" sheet: choosing a list, picking ingredients, adding them. */
@OptIn(ExperimentalCoroutinesApi::class)
class AddToListFlowTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var shoppingRepo: FakeShoppingListRepository
    private lateinit var recipeRepo: FakeRecipeRepository
    private lateinit var viewModel: RecipeDetailsViewModel

    private val pasta = anIngredient(referenceId = "i-1", display = "1 pound pasta", quantity = 1.0)
    private val salt = anIngredient(referenceId = "i-2", display = "salt", quantity = null, note = "to taste")

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        shoppingRepo = FakeShoppingListRepository()
        shoppingRepo.lists.value = listOf(aShoppingList(id = "list-1", name = "Sunday brunch"))
        recipeRepo = FakeRecipeRepository()
        viewModel = RecipeDetailsViewModel(
            recipeId = "test-recipe",
            repository = recipeRepo,
            shoppingListRepository = shoppingRepo,
            userRepository = FakeUserRepository(),
            importer = FakeRecipeImporter(),
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** The sheet already on its ingredient step; [loadRecipe] supplies the recipe it is for. */
    private fun pickingState(
        selected: Set<Int> = setOf(0, 1),
        target: AddToListTarget = AddToListTarget.Existing("list-1", "Sunday brunch"),
        servings: Double = 4.0,
    ) = RecipeDetailsState(
        loading = false,
        addToList = AddToListState(
            step = AddToListStep.PickIngredients,
            target = target,
            servings = servings,
            selected = selected,
        ),
    )

    /** Loads the recipe the way the screen does, so the ViewModel holds its source ingredients. */
    private suspend fun DetailsTestContext.loadRecipe(ingredients: List<Ingredient> = listOf(pasta, salt)) {
        runOnCreate()
        recipeRepo.recipeDetailsFlow()
            .emit(Either.Right(LoadingResult.Loaded(aRecipeDetail(id = "test-recipe", ingredients = ingredients))))
        awaitStateMatching { it.recipe.ingredients.size == ingredients.size }
    }

    @Test
    fun openingTheSheetListsShoppingListsAndFlagsOnesWithThisRecipe() = runTest(testDispatcher) {
        shoppingRepo.lists.value = listOf(
            aShoppingList(id = "list-1", name = "Sunday brunch"),
            aShoppingList(id = "list-2", name = "Weeknights", recipes = listOf(aRecipe(id = "test-recipe"))),
        )
        val loaded = RecipeDetailsState(loading = false, recipe = aRecipeDetailUi(id = "test-recipe", ingredients = listOf(anIngredientUi())))
        viewModel.testWithInternalState(this, initialState = loaded) {
            viewModel.onEvent(RecipeDetailsIntent.OpenAddToList)
            val state = awaitStateMatching { it.addToList?.lists?.size == 2 }
            val rows = state.addToList!!.lists!!
            assertThat(rows.map { it.alreadyHasRecipe }).containsExactly(false, true)
            assertThat(state.addToList.selected).isEqualTo(setOf(0))
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun addingEveryIngredientLinksTheWholeRecipe() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = pickingState()) {
            loadRecipe()
            viewModel.onEvent(RecipeDetailsIntent.AddToListConfirm)
            val effect = awaitSideEffectSkippingStates()
            assertThat(effect).isInstanceOf<RecipeDetailsSideEffect.ItemsAdded>()
            effect as RecipeDetailsSideEffect.ItemsAdded
            assertThat(effect.listId).isEqualTo("list-1")
            assertThat(effect.message)
                .isEqualTo(uiText(StringKey.ItemsAddedToList, "2", "Sunday brunch"))
            cancelAndIgnoreRemainingItems()
        }
        assertThat(shoppingRepo.addedRecipes)
            .containsExactly(FakeShoppingListRepository.AddedRecipe("list-1", "test-recipe", 1.0, null))
    }

    @Test
    fun aPartialSelectionStillLinksTheRecipeWithJustTheTickedIngredients() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = pickingState(selected = setOf(1))) {
            loadRecipe()
            viewModel.onEvent(RecipeDetailsIntent.AddToListConfirm)
            val effect = awaitSideEffectSkippingStates()
            assertThat((effect as RecipeDetailsSideEffect.ItemsAdded).message)
                .isEqualTo(uiText(StringKey.ItemAddedToList, "Sunday brunch"))
            cancelAndIgnoreRemainingItems()
        }
        assertThat(shoppingRepo.addedRecipes)
            .containsExactly(FakeShoppingListRepository.AddedRecipe("list-1", "test-recipe", 1.0, listOf(salt)))
    }

    @Test
    fun changedServingsScaleTheRecipeByAMultipleOfItsOwnServings() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = pickingState(servings = 6.0)) {
            loadRecipe()
            viewModel.onEvent(RecipeDetailsIntent.AddToListConfirm)
            awaitSideEffectSkippingStates()
            cancelAndIgnoreRemainingItems()
        }
        assertThat(shoppingRepo.addedRecipes.single().scale).isEqualTo(1.5)
    }

    @Test
    fun confirmingWithNothingSelectedDoesNothing() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = pickingState(selected = emptySet())) {
            loadRecipe()
            viewModel.onEvent(RecipeDetailsIntent.AddToListConfirm)
            cancelAndIgnoreRemainingItems()
        }
        assertThat(shoppingRepo.addedRecipes).isEmpty()
    }

    @Test
    fun aNewListIsCreatedBeforeTheRecipeIsAdded() = runTest(testDispatcher) {
        viewModel.testWithInternalState(
            this,
            initialState = pickingState(target = AddToListTarget.New("Weeknight dinners")),
        ) {
            loadRecipe()
            viewModel.onEvent(RecipeDetailsIntent.AddToListConfirm)
            val effect = awaitSideEffectSkippingStates() as RecipeDetailsSideEffect.ItemsAdded
            assertThat(effect.listId).isEqualTo("new-list")
            assertThat(effect.message)
                .isEqualTo(uiText(StringKey.ListCreatedWithItems, "Weeknight dinners", "2"))
            cancelAndIgnoreRemainingItems()
        }
        assertThat(shoppingRepo.createdNames).containsExactly("Weeknight dinners")
        assertThat(shoppingRepo.addedRecipes.single().listId).isEqualTo("new-list")
    }

    @Test
    fun aFailedAddKeepsTheSheetOpenAndShowsAMessage() = runTest(testDispatcher) {
        shoppingRepo.writeResult = ShoppingListError.UpdateError.left()
        viewModel.testWithInternalState(this, initialState = pickingState()) {
            loadRecipe()
            viewModel.onEvent(RecipeDetailsIntent.AddToListConfirm)
            val effect = awaitSideEffectSkippingStates()
            assertThat(effect).isEqualTo(
                RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.ShoppingListUpdateFailed))
            )
            cancelAndIgnoreRemainingItems()
        }
        val sheet = viewModel.container.stateFlow.value.addToList
        assertThat(sheet).isNotNull()
        assertThat(sheet!!.isSubmitting).isEqualTo(false)
    }

    @Test
    fun backFromIngredientsOfANewListReturnsToItsName() = runTest(testDispatcher) {
        viewModel.testWithInternalState(
            this,
            initialState = pickingState(target = AddToListTarget.New("Weeknight dinners")),
        ) {
            viewModel.onEvent(RecipeDetailsIntent.AddToListBack)
            assertThat(awaitStateMatching { true }.addToList!!.step).isEqualTo(AddToListStep.NewListName)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun desktopDialogSelectingAnExistingListKeepsTheStep() = runTest(testDispatcher) {
        shoppingRepo.lists.value = listOf(aShoppingList(id = "list-1", name = "Sunday brunch"))
        val loaded = RecipeDetailsState(loading = false, recipe = aRecipeDetailUi(id = "test-recipe", ingredients = listOf(anIngredientUi())))
        viewModel.testWithInternalState(this, initialState = loaded) {
            viewModel.onEvent(RecipeDetailsIntent.OpenAddToList)
            awaitStateMatching { it.addToList?.lists?.size == 1 }
            viewModel.onEvent(RecipeDetailsIntent.AddToListSelectNew)
            assertThat(awaitStateMatching { it.addToList?.creatingNew == true }.addToList!!.target).isEqualTo(null)
            viewModel.onEvent(RecipeDetailsIntent.AddToListSelectExisting("list-1"))
            val sheet = awaitStateMatching { it.addToList?.target != null }.addToList!!
            assertThat(sheet.target).isEqualTo(AddToListTarget.Existing("list-1", "Sunday brunch"))
            assertThat(sheet.creatingNew).isEqualTo(false)
            assertThat(sheet.step).isEqualTo(AddToListStep.ChooseList)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun desktopDialogCreatesTheNamedListOnConfirm() = runTest(testDispatcher) {
        val state = RecipeDetailsState(
            loading = false,
            addToList = AddToListState(creatingNew = true, newListName = "  Weeknight dinners ", servings = 4.0, selected = setOf(0, 1)),
        )
        viewModel.testWithInternalState(this, initialState = state) {
            loadRecipe()
            viewModel.onEvent(RecipeDetailsIntent.AddToListConfirm)
            val effect = awaitSideEffectSkippingStates() as RecipeDetailsSideEffect.ItemsAdded
            assertThat(effect.listId).isEqualTo("new-list")
            cancelAndIgnoreRemainingItems()
        }
        assertThat(shoppingRepo.createdNames).containsExactly("Weeknight dinners")
    }

    @Test
    fun desktopDialogWithABlankNewListNameDoesNothing() = runTest(testDispatcher) {
        val state = RecipeDetailsState(
            loading = false,
            addToList = AddToListState(creatingNew = true, newListName = "  ", servings = 4.0, selected = setOf(0, 1)),
        )
        viewModel.testWithInternalState(this, initialState = state) {
            loadRecipe()
            viewModel.onEvent(RecipeDetailsIntent.AddToListConfirm)
            cancelAndIgnoreRemainingItems()
        }
        assertThat(shoppingRepo.createdNames).isEmpty()
    }
}
