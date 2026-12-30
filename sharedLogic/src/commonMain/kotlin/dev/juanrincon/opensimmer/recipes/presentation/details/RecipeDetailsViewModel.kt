package dev.juanrincon.opensimmer.recipes.presentation.details

import androidx.lifecycle.ViewModel
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.initialload.domain.UserRepository
import dev.juanrincon.opensimmer.recipes.domain.LoadingResult
import dev.juanrincon.opensimmer.recipes.domain.model.Ingredient
import dev.juanrincon.opensimmer.recipes.domain.RecipeRepository
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeMade
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import dev.juanrincon.opensimmer.recipes.presentation.details.mappers.toRecipeDetailUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.withServings
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListRowUi
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListState
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListStep
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListTarget
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.DuplicateState
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsIntent
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsSideEffect
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsState
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeTab
import dev.juanrincon.opensimmer.shoppinglists.domain.ShoppingListRepository
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ShoppingList
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.orbit.ListFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withTimeoutOrNull
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/** How long Duplicate waits to hear whether the server is there before showing its dialog anyway. */
private val REACHABLE_WAIT = 1500.milliseconds

class RecipeDetailsViewModel(
    private val recipeId: String,
    private val repository: RecipeRepository,
    private val shoppingListRepository: ShoppingListRepository,
    private val userRepository: UserRepository,
    private val importer: RecipeImporter,
    private val clock: Clock = Clock.System,
) : OrbitContainerHost<RecipeDetailsState, RecipeDetailsState, RecipeDetailsSideEffect>,
    ViewModel() {

    override val container: OrbitContainer<RecipeDetailsState, RecipeDetailsState, RecipeDetailsSideEffect> =
        orbitContainer(initialState = RecipeDetailsState()) {
            observeRecipe()
            rememberAsViewed()
        }

    /** The lists as last observed, before the sheet's Mine/Household filter. */
    private var rawLists: List<ShoppingList> = emptyList()
    private var currentUserId: String? = null
    private var observingLists = false

    /** The recipe's ingredients as Mealie has them, unscaled; the shopping list API takes these back. */
    private var sourceIngredients: List<Ingredient> = emptyList()
    private var sourceName = ""

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    @Suppress("unused") // Used from Swift
    val stateFlow: StateFlow<RecipeDetailsState> get() = container.stateFlow
    @Suppress("unused") // Used from Swift
    val sideEffectFlow: Flow<RecipeDetailsSideEffect> get() = container.sideEffectFlow

    fun onEvent(event: RecipeDetailsIntent) {
        when (event) {
            RecipeDetailsIntent.AddServing -> updateServing(
                container.stateFlow.value.recipe.servings + 1
            )
            RecipeDetailsIntent.RemoveServing -> updateServing(
                container.stateFlow.value.recipe.servings - 1
            )
            RecipeDetailsIntent.Refresh -> refresh()
            RecipeDetailsIntent.ToggleFavorite -> toggleFavorite()
            is RecipeDetailsIntent.SetRating -> setRating(event.rating)
            RecipeDetailsIntent.ShowSettings -> intent {
                reduce { state.copy(showSettings = true) }
            }
            RecipeDetailsIntent.DismissSettings -> intent {
                reduce { state.copy(showSettings = false) }
            }
            is RecipeDetailsIntent.UpdateSettings -> updateSettings(event)
            RecipeDetailsIntent.RequestDelete -> intent {
                reduce { state.copy(showDeleteConfirm = true) }
            }
            RecipeDetailsIntent.DismissDelete -> intent {
                if (!state.isDeleting) reduce { state.copy(showDeleteConfirm = false) }
            }
            RecipeDetailsIntent.ConfirmDelete -> deleteRecipe()
            RecipeDetailsIntent.MarkMadeToday -> markMadeToday()
            is RecipeDetailsIntent.UndoMadeToday -> undoMadeToday(event.made)
            RecipeDetailsIntent.RequestDuplicate -> requestDuplicate()
            RecipeDetailsIntent.DismissDuplicate -> intent {
                if (state.duplicate?.isSubmitting != true) reduce { state.copy(duplicate = null) }
            }
            is RecipeDetailsIntent.DuplicateNameChanged -> intent {
                // One line only: a pasted line break would end up in the recipe's name.
                val name = event.name.replace('\n', ' ')
                reduce { state.copy(duplicate = state.duplicate?.copy(name = name)) }
            }
            RecipeDetailsIntent.ConfirmDuplicate -> confirmDuplicate()
            else -> onAddToListEvent(event)
        }
    }

    /** For search's "Recently viewed", however the recipe was opened. */
    private fun rememberAsViewed() = intent { repository.recordRecipeView(recipeId) }

    private fun observeRecipe() = intent {
        repository.recipeDetails(recipeId)
            .distinctUntilChanged()
            .collect { response ->
                response.fold(
                    ifLeft = { error ->
                        if (state.recipe == RecipeDetailUi.emptyRecipe) {
                            reduce { state.copy(loading = false, isRefreshing = false, error = error) }
                        } else {
                            // The cached recipe stays on screen; the failed refresh is only a message.
                            reduce { state.copy(isRefreshing = false) }
                            postSideEffect(
                                RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.SomethingWentWrong))
                            )
                        }
                    },
                    ifRight = { result ->
                        when (result) {
                            LoadingResult.Loading -> reduce { state.copy(loading = true) }
                            LoadingResult.Refreshing -> reduce { state.copy(isRefreshing = true) }
                            LoadingResult.RefreshComplete -> reduce { state.copy(isRefreshing = false) }
                            is LoadingResult.Loaded -> {
                                val recipe = result.data.toRecipeDetailUi()
                                sourceIngredients = result.data.ingredients
                                sourceName = result.data.name
                                val editLocked = result.data.settings.locked && result.data.userId != userId()
                                reduce {
                                    state.copy(
                                        loading = false,
                                        isRefreshing = false,
                                        error = null,
                                        recipe = recipe,
                                        baseServings = recipe.servings,
                                        editLocked = editLocked,
                                        mobileTabs = buildList {
                                            add(RecipeTab.Overview)
                                            add(RecipeTab.Ingredients)
                                            add(RecipeTab.Instructions)
                                            if (recipe.notes.isNotEmpty()) add(RecipeTab.Notes)
                                            if (recipe.settings.showNutrition) add(RecipeTab.Nutrition)
                                        },
                                    )
                                }
                            }
                        }
                    }
                )
            }
    }

    /** The signed-in user, remembered after the first ask; null when it can't be known. */
    private suspend fun userId(): String? =
        currentUserId ?: userRepository.currentUserId().getOrNull()?.also { currentUserId = it }

    /**
     * The one function exposed besides [onEvent], and only for SwiftUI: `.refreshable` keeps its
     * spinner up until the awaited call returns, and an event is fire-and-forget so it can't
     * report when the refresh finished. Compose sends [RecipeDetailsIntent.Refresh].
     */
    @Suppress("unused") // Used from Swift
    suspend fun refreshAndAwait() {
        refresh().join()
    }

    private fun refresh() = intent {
        if (state.isPullRefreshing) return@intent
        reduce { state.copy(isPullRefreshing = true) }
        // The new details arrive through observeRecipe; this only reports a failure, as a message
        // because the cached recipe is still on screen.
        repository.refreshRecipe(recipeId).onLeft {
            postSideEffect(RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.SomethingWentWrong)))
        }
        reduce { state.copy(isPullRefreshing = false) }
    }

    private fun deleteRecipe() = intent {
        if (state.isDeleting) return@intent
        reduce { state.copy(isDeleting = true, showDeleteConfirm = false) }
        repository.deleteRecipe(recipeId)
            .onRight { postSideEffect(RecipeDetailsSideEffect.RecipeDeleted) }
            .onLeft {
                reduce { state.copy(isDeleting = false) }
                postSideEffect(
                    RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.RecipeDeleteFailed))
                )
            }
    }

    private fun markMadeToday() = intent {
        if (state.isMarkingMade || state.recipe == RecipeDetailUi.emptyRecipe) return@intent
        reduce { state.copy(isMarkingMade = true) }
        val result = repository.recordRecipeMade(recipeId, clock.now(), note = null)
        reduce { state.copy(isMarkingMade = false) }
        postSideEffect(
            result.fold(
                ifLeft = { RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.RecipeMadeFailed)) },
                ifRight = { RecipeDetailsSideEffect.MarkedMade(UiText.Resource(StringKey.RecipeMadeToday), it) },
            )
        )
    }

    private fun undoMadeToday(made: RecipeMade) = intent {
        repository.undoRecipeMade(recipeId, made).onLeft {
            postSideEffect(RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.RecipeMadeUndoFailed)))
        }
    }

    private fun requestDuplicate() = intent {
        if (state.duplicate != null || state.recipe == RecipeDetailUi.emptyRecipe) return@intent
        // A device with no connection knows at once. A server that is slow to answer shouldn't hold
        // up the dialog, which reports a failure itself.
        val reachable = withTimeoutOrNull(REACHABLE_WAIT) { importer.isServerReachable() } ?: true
        if (!reachable) {
            postSideEffect(RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.RecipeDuplicateOffline)))
            return@intent
        }
        reduce {
            if (state.duplicate != null) state
            else state.copy(duplicate = DuplicateState(name = "${sourceName.trim()} (copy)"))
        }
    }

    private fun confirmDuplicate() = intent {
        val dialog = state.duplicate ?: return@intent
        if (dialog.isSubmitting || dialog.isNameMissing) return@intent
        reduce { state.copy(duplicate = dialog.copy(isSubmitting = true, failed = false)) }
        repository.duplicateRecipe(recipeId, dialog.name.trim()).fold(
            ifLeft = { reduce { state.copy(duplicate = dialog.copy(isSubmitting = false, failed = true)) } },
            ifRight = { copyId ->
                reduce { state.copy(duplicate = null) }
                postSideEffect(RecipeDetailsSideEffect.RecipeDuplicated(copyId))
            },
        )
    }

    private fun toggleFavorite() = intent {
        val current = state.recipe
        if (current == RecipeDetailUi.emptyRecipe) return@intent
        // The repository flips the stored preference first, then recipeDetails re-emits it.
        repository.setFavorite(recipeId, !current.favorite)
    }

    private fun setRating(rating: Double?) = intent {
        if (state.recipe == RecipeDetailUi.emptyRecipe) return@intent
        // Like favorites: the repository stores it, then recipeDetails re-emits the new rating.
        repository.setRating(recipeId, rating)
    }

    private fun updateServing(newServings: Double) = intent {
        val current = state.recipe
        if (current == RecipeDetailUi.emptyRecipe) return@intent

        val updated = current.withServings(newServings)
        if (updated == current) return@intent

        reduce { state.copy(recipe = updated) }
    }

    private fun updateSettings(event: RecipeDetailsIntent.UpdateSettings) = intent {
        // Optimistic update — reflect the toggle immediately in the UI
        reduce { state.copy(recipe = state.recipe.copy(settings = event.settings)) }
        repository.updateSettings(state.recipe.id, event.settings)
        // On error the next recipeDetails emission will reconcile the state
    }
    // region Add to shopping list

    private fun onAddToListEvent(event: RecipeDetailsIntent) {
        when (event) {
            RecipeDetailsIntent.OpenAddToList -> openAddToList()
            RecipeDetailsIntent.DismissAddToList -> intent {
                if (state.addToList?.isSubmitting == true) return@intent
                reduce { state.copy(addToList = null) }
            }
            RecipeDetailsIntent.AddToListBack -> intent {
                val sheet = state.addToList ?: return@intent
                val previous = when (sheet.step) {
                    AddToListStep.ChooseList -> null
                    AddToListStep.NewListName -> AddToListStep.ChooseList
                    AddToListStep.PickIngredients ->
                        if (sheet.target is AddToListTarget.New) AddToListStep.NewListName
                        else AddToListStep.ChooseList
                }
                if (previous != null && !sheet.isSubmitting) {
                    reduce { state.updateSheet { copy(step = previous) } }
                }
            }
            is RecipeDetailsIntent.AddToListFilterChanged -> intent {
                reduce { state.updateSheet { copy(filter = event.filter) }.withVisibleRows() }
            }
            is RecipeDetailsIntent.AddToListListChosen -> intent {
                val list = rawLists.firstOrNull { it.id == event.listId } ?: return@intent
                reduce {
                    state.updateSheet {
                        copy(
                            step = AddToListStep.PickIngredients,
                            target = AddToListTarget.Existing(list.id, list.name),
                        )
                    }
                }
            }
            is RecipeDetailsIntent.AddToListSelectExisting -> intent {
                val list = rawLists.firstOrNull { it.id == event.listId } ?: return@intent
                reduce {
                    state.updateSheet {
                        copy(target = AddToListTarget.Existing(list.id, list.name), creatingNew = false)
                    }
                }
            }
            RecipeDetailsIntent.AddToListSelectNew -> intent {
                reduce { state.updateSheet { copy(target = null, creatingNew = true) } }
            }
            RecipeDetailsIntent.AddToListNewListClicked -> intent {
                reduce { state.updateSheet { copy(step = AddToListStep.NewListName) } }
            }
            is RecipeDetailsIntent.AddToListNameChanged -> intent {
                reduce { state.updateSheet { copy(newListName = event.name) } }
            }
            RecipeDetailsIntent.AddToListNameConfirmed -> intent {
                val name = state.addToList?.newListName?.trim().orEmpty()
                if (name.isEmpty()) return@intent
                reduce {
                    state.updateSheet {
                        copy(step = AddToListStep.PickIngredients, target = AddToListTarget.New(name))
                    }
                }
            }
            RecipeDetailsIntent.AddToListAddServing -> intent {
                reduce { state.updateSheet { copy(servings = servings + 1) } }
            }
            RecipeDetailsIntent.AddToListRemoveServing -> intent {
                reduce { state.updateSheet { copy(servings = (servings - 1).coerceAtLeast(1.0)) } }
            }
            is RecipeDetailsIntent.AddToListToggleIngredient -> intent {
                reduce {
                    state.updateSheet {
                        copy(selected = if (event.index in selected) selected - event.index else selected + event.index)
                    }
                }
            }
            RecipeDetailsIntent.AddToListToggleAll -> intent {
                val all = state.recipe.ingredients.indices.toSet()
                reduce {
                    state.updateSheet { copy(selected = if (selected == all) emptySet() else all) }
                }
            }
            RecipeDetailsIntent.AddToListConfirm -> confirmAddToList()
            else -> Unit
        }
    }

    private fun openAddToList() = intent {
        if (state.addToList != null || state.recipe == RecipeDetailUi.emptyRecipe) return@intent
        reduce {
            state.copy(
                addToList = AddToListState(
                    servings = state.recipe.servings,
                    selected = state.recipe.ingredients.indices.toSet(),
                )
            ).withVisibleRows()
        }
        if (!observingLists) {
            observingLists = true
            observeShoppingLists()
        }
        if (currentUserId == null) {
            userRepository.currentUserId().onRight { id ->
                currentUserId = id
                reduce { state.withVisibleRows() }
            }
        }
        shoppingListRepository.refreshLists().onLeft {
            postSideEffect(RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.ShoppingListLoadFailed)))
        }
    }

    private fun observeShoppingLists() = intent {
        shoppingListRepository.observeLists().collect { lists ->
            rawLists = lists.orEmpty()
            reduce { state.withVisibleRows(loaded = lists != null) }
        }
    }

    /** "Mine" shows everything until the signed-in user is known, as the shopping lists overview does. */
    private fun RecipeDetailsState.withVisibleRows(loaded: Boolean = rawLists.isNotEmpty()): RecipeDetailsState {
        val sheet = addToList ?: return this
        val rows = rawLists
            .filter { sheet.filter == ListFilter.Household || currentUserId == null || it.userId == currentUserId }
            .map { list ->
                AddToListRowUi(
                    id = list.id,
                    name = list.name,
                    itemCount = list.items.size,
                    alreadyHasRecipe = list.recipes.any { it.recipeId == recipeId },
                )
            }
        return copy(addToList = sheet.copy(lists = if (loaded || rows.isNotEmpty()) rows else sheet.lists))
    }

    private fun RecipeDetailsState.updateSheet(transform: AddToListState.() -> AddToListState): RecipeDetailsState =
        copy(addToList = addToList?.transform())

    private fun confirmAddToList() = intent {
        val sheet = state.addToList ?: return@intent
        val target = when {
            sheet.creatingNew -> sheet.newListName.trim().takeIf { it.isNotEmpty() }?.let { AddToListTarget.New(it) }
            else -> sheet.target
        } ?: return@intent
        if (sheet.isSubmitting || sheet.selected.isEmpty()) return@intent
        reduce { state.updateSheet { copy(isSubmitting = true) } }

        val recipe = state.recipe
        val baseServings = state.baseServings

        val listId = when (target) {
            is AddToListTarget.Existing -> target.id
            is AddToListTarget.New -> shoppingListRepository.createList(target.name).fold(
                ifLeft = {
                    reduce { state.updateSheet { copy(isSubmitting = false) } }
                    postSideEffect(updateFailed())
                    return@intent
                },
                ifRight = { it.id },
            )
        }

        // The recipe is linked either way, as in Mealie's web app. Mealie scales by a multiple of the
        // recipe's own servings and takes just the ingredients to add when not every one is ticked.
        val ticked = recipe.ingredients.filterIndexed { index, _ -> index in sheet.selected }
            .map { it.referenceId }.toSet()
        val chosen = sourceIngredients.filter { it.referenceId in ticked }
        val result = shoppingListRepository.addRecipe(
            listId = listId,
            recipeId = recipeId,
            scale = if (baseServings > 0) sheet.servings / baseServings else 1.0,
            ingredients = chosen.takeUnless { sheet.selected.size == recipe.ingredients.size },
        )

        result.fold(
            ifLeft = {
                // A list we just created stays; the next attempt adds to it rather than creating another.
                reduce {
                    state.updateSheet {
                        copy(
                            isSubmitting = false,
                            target = AddToListTarget.Existing(listId, target.name),
                            creatingNew = false,
                            step = AddToListStep.PickIngredients,
                        )
                    }
                }
                postSideEffect(updateFailed())
            },
            ifRight = {
                reduce { state.copy(addToList = null) }
                postSideEffect(RecipeDetailsSideEffect.ItemsAdded(addedMessage(target, sheet.selected.size), listId))
            },
        )
    }

    private fun addedMessage(target: AddToListTarget, count: Int): UiText = when (target) {
        is AddToListTarget.Existing ->
            if (count == 1) uiText(StringKey.ItemAddedToList, target.name)
            else uiText(StringKey.ItemsAddedToList, count, target.name)
        is AddToListTarget.New ->
            if (count == 1) uiText(StringKey.ListCreatedWithItem, target.name)
            else uiText(StringKey.ListCreatedWithItems, target.name, count)
    }

    private fun updateFailed() =
        RecipeDetailsSideEffect.ShowMessage(UiText.Resource(StringKey.ShoppingListUpdateFailed))

    // endregion
}
