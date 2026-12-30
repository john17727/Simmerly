package dev.juanrincon.opensimmer.shoppinglists.presentation.detail

import androidx.lifecycle.ViewModel
import arrow.core.Either
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.settings.domain.AmountFormat
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import dev.juanrincon.opensimmer.shoppinglists.domain.ShoppingListError
import dev.juanrincon.opensimmer.shoppinglists.domain.ShoppingListRepository
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ShoppingFood
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ShoppingList
import dev.juanrincon.opensimmer.shoppinglists.domain.model.ShoppingUnit
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ItemEditorUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.DetailDialog
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailIntent
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailSideEffect
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailState
import dev.juanrincon.opensimmer.shoppinglists.presentation.mappers.addItemQuery
import dev.juanrincon.opensimmer.shoppinglists.presentation.mappers.checkedItemsUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.mappers.formatEditableQuantity
import dev.juanrincon.opensimmer.shoppinglists.presentation.mappers.isNamed
import dev.juanrincon.opensimmer.shoppinglists.presentation.mappers.toLinkedRecipesUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.mappers.toOptionUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.mappers.toSections
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** How long the food search waits after the last keystroke before querying the server. */
private const val FOOD_SEARCH_DEBOUNCE_MS = 300L

/** How long the add-item suggestions wait after the last keystroke. */
private const val ADD_SEARCH_DEBOUNCE_MS = 250L

/** How long to wait for a list to load before giving up on showing one of its items. */
private val SHOW_ITEM_WAIT = 15.seconds

/** How long an item stays marked after it was brought into view. */
private val HIGHLIGHT = 2.5.seconds

class ShoppingListDetailViewModel(
    private val listId: String,
    private val repository: ShoppingListRepository,
    private val settings: SettingsRepository,
) : OrbitContainerHost<ShoppingListDetailState, ShoppingListDetailState, ShoppingListDetailSideEffect>,
    ViewModel() {

    /** The list as last observed — the state only holds its display form, and item updates
     * need the full items to build their request bodies. */
    private var list: ShoppingList? = null
    private var units: List<ShoppingUnit> = emptyList()
    private var foodResults: List<ShoppingFood> = emptyList()
    private var foodSearch: Job? = null

    /** The raw name of the food chosen in the editor, to tell when typing has changed it. */
    private var editorFoodName: String? = null
    private var addResults: List<ShoppingFood> = emptyList()
    private var addSearch: Job? = null

    /** The items the last Check all checked, so Undo unchecks exactly those. */
    private var lastCheckedAll: Set<String> = emptySet()

    /** How quantities are written, from the Amounts setting. */
    private var amountFormat = AmountFormat()

    override val container: OrbitContainer<ShoppingListDetailState, ShoppingListDetailState, ShoppingListDetailSideEffect> =
        orbitContainer(initialState = ShoppingListDetailState()) {
            observeList()
            observeAmountFormat()
            refresh()
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<ShoppingListDetailState> get() = container.stateFlow
    @Suppress("unused") // Used from Swift
    val sideEffectFlow: Flow<ShoppingListDetailSideEffect> get() = container.sideEffectFlow

    fun onEvent(event: ShoppingListDetailIntent) {
        when (event) {
            ShoppingListDetailIntent.OnRefresh -> refresh()

            is ShoppingListDetailIntent.OnGroupingSelected -> intent {
                reduce { state.copy(grouping = event.grouping).withList(list) }
            }

            is ShoppingListDetailIntent.OnItemCheckedChanged -> intent {
                repository.setChecked(listId, setOf(event.itemId), event.checked)
                    .onLeft { postSideEffect(updateFailed()) }
            }

            ShoppingListDetailIntent.OnUncheckAllClicked -> intent {
                val checked = list?.items.orEmpty().filter { it.checked }.map { it.id }.toSet()
                repository.setChecked(listId, checked, false).onLeft { postSideEffect(updateFailed()) }
            }

            ShoppingListDetailIntent.OnCheckAllClicked -> intent {
                val unchecked = list?.items.orEmpty().filterNot { it.checked }.map { it.id }.toSet()
                if (unchecked.isEmpty()) return@intent
                repository.setChecked(listId, unchecked, true).fold(
                    ifLeft = { postSideEffect(updateFailed()) },
                    ifRight = {
                        lastCheckedAll = unchecked
                        postSideEffect(ShoppingListDetailSideEffect.ShowCheckedAll(unchecked.size))
                    }
                )
            }

            ShoppingListDetailIntent.OnUndoCheckAllClicked -> intent {
                val ids = lastCheckedAll.takeIf { it.isNotEmpty() } ?: return@intent
                lastCheckedAll = emptySet()
                repository.setChecked(listId, ids, false).onLeft { postSideEffect(updateFailed()) }
            }

            ShoppingListDetailIntent.OnDeleteCheckedClicked -> intent {
                val checked = list?.items.orEmpty().filter { it.checked }.map { it.id }.toSet()
                repository.deleteItems(listId, checked).onLeft { postSideEffect(updateFailed()) }
            }

            ShoppingListDetailIntent.OnCheckedExpandedToggled -> intent {
                reduce { state.copy(checkedExpanded = !state.checkedExpanded) }
            }

            ShoppingListDetailIntent.OnToggleAllSectionsClicked -> intent {
                // Only the current grouping's sections change, so switching grouping keeps the
                // other grouping's sections as the user left them.
                val keys = state.sections.map { it.key }.toSet()
                reduce {
                    state.copy(
                        collapsedSections = if (state.anySectionExpanded) state.collapsedSections + keys
                        else state.collapsedSections - keys
                    )
                }
            }

            is ShoppingListDetailIntent.OnShowItem -> showItem(event.itemId)

            is ShoppingListDetailIntent.OnSectionToggled -> intent {
                val collapsed = state.collapsedSections
                reduce {
                    state.copy(
                        collapsedSections = if (event.sectionKey in collapsed) collapsed - event.sectionKey
                        else collapsed + event.sectionKey
                    )
                }
            }

            is ShoppingListDetailIntent.OnAddTextChanged -> {
                intent { reduce { state.copy(addText = event.text) } }
                searchAddSuggestions(event.text)
            }

            ShoppingListDetailIntent.OnAddItemSubmitted -> addItem(picked = null)

            is ShoppingListDetailIntent.OnAddSuggestionPicked -> {
                addResults.firstOrNull { it.id == event.food.id }?.let { addItem(picked = it) }
            }

            is ShoppingListDetailIntent.OnRecipeQuantityChanged -> intent {
                repository.changeRecipeQuantity(listId, event.recipeId, event.delta)
                    .onLeft { postSideEffect(updateFailed()) }
            }

            is ShoppingListDetailIntent.OnEditItemClicked -> openEditor(event.itemId)

            is ShoppingListDetailIntent.OnEditorQuantityChanged -> intent {
                reduce { state.copy(editor = state.editor?.copy(quantity = event.quantity)) }
            }

            is ShoppingListDetailIntent.OnEditorUnitSelected -> intent {
                reduce { state.copy(editor = state.editor?.copy(unitId = event.unitId)) }
            }

            is ShoppingListDetailIntent.OnEditorFoodQueryChanged -> searchFoods(event.query)

            is ShoppingListDetailIntent.OnEditorFoodSelected -> intent {
                foodSearch?.cancel()
                editorFoodName = event.food?.let { chosen -> foodResults.firstOrNull { it.id == chosen.id }?.name }
                reduce {
                    state.copy(
                        editor = state.editor?.copy(food = event.food, foodQuery = editorFoodName.orEmpty()),
                        foodSuggestions = emptyList(),
                    )
                }
            }

            is ShoppingListDetailIntent.OnEditorNoteChanged -> intent {
                reduce { state.copy(editor = state.editor?.copy(note = event.note)) }
            }

            ShoppingListDetailIntent.OnEditorSaveClicked -> saveEditor()

            ShoppingListDetailIntent.OnEditorDeleteClicked -> intent {
                val editor = state.editor ?: return@intent
                reduce { state.copy(editor = null, foodSuggestions = emptyList()) }
                repository.deleteItems(listId, setOf(editor.itemId)).onLeft { postSideEffect(updateFailed()) }
            }

            ShoppingListDetailIntent.OnEditorDismissed -> intent {
                foodSearch?.cancel()
                reduce { state.copy(editor = null, foodSuggestions = emptyList()) }
            }

            ShoppingListDetailIntent.OnRenameClicked -> intent {
                val name = list?.name ?: return@intent
                reduce { state.copy(dialog = DetailDialog.Rename(name)) }
            }

            ShoppingListDetailIntent.OnDeleteListClicked -> intent {
                reduce { state.copy(dialog = DetailDialog.ConfirmDelete) }
            }

            ShoppingListDetailIntent.OnDialogDismissed -> intent {
                reduce { state.copy(dialog = DetailDialog.None) }
            }

            is ShoppingListDetailIntent.OnRenameConfirmed -> intent {
                reduce { state.copy(dialog = DetailDialog.None) }
                val name = event.name.trim()
                if (name.isEmpty() || name == list?.name) return@intent
                repository.renameList(listId, name).onLeft { postSideEffect(updateFailed()) }
            }

            ShoppingListDetailIntent.OnDeleteListConfirmed -> intent {
                reduce { state.copy(dialog = DetailDialog.None) }
                repository.deleteList(listId).fold(
                    ifLeft = { postSideEffect(updateFailed()) },
                    ifRight = { postSideEffect(ShoppingListDetailSideEffect.NavigateBack) }
                )
            }
        }
    }

    private fun showItem(itemId: String) = intent {
        // The list may still be loading. An item deleted since the search never turns up.
        val found = withTimeoutOrNull(SHOW_ITEM_WAIT) {
            repository.observeList(listId).filterNotNull().first { list -> list.items.any { it.id == itemId } }
        } ?: return@intent
        reduce {
            val shown = state.withList(found)
            val section = shown.sections.firstOrNull { section -> section.items.any { it.id == itemId } }
            shown.copy(
                collapsedSections = if (section == null) shown.collapsedSections else shown.collapsedSections - section.key,
                checkedExpanded = shown.checkedExpanded || section == null,
                highlightedItemId = itemId,
            )
        }
        delay(HIGHLIGHT)
        reduce { if (state.highlightedItemId == itemId) state.copy(highlightedItemId = null) else state }
    }

    private fun observeAmountFormat() = intent {
        settings.observe().map { it.amountFormat to it.checkedToBottom }.distinctUntilChanged()
            .collect { [format, toBottom] ->
                if (format == amountFormat && toBottom == state.checkedToBottom) return@collect
                amountFormat = format
                reduce { state.copy(checkedToBottom = toBottom).withList(list) }
            }
    }

    private fun observeList() = intent {
        repository.observeList(listId).collect { observed ->
            list = observed
            reduce { state.withList(observed) }
        }
    }

    /**
     * The one function exposed besides [onEvent], and only for SwiftUI: `.refreshable` keeps its
     * spinner up until the awaited call returns, and an event is fire-and-forget so it can't
     * report when the refresh finished. Compose sends [ShoppingListDetailIntent.OnRefresh].
     */
    @Suppress("unused") // Used from Swift
    suspend fun refreshAndAwait() {
        refresh().join()
    }

    private fun refresh() = intent {
        reduce { state.copy(isLoading = list == null, isRefreshing = list != null, error = null) }
        repository.refreshList(listId).fold(
            ifLeft = {
                val failed = UiText.Resource(StringKey.ShoppingListLoadFailed)
                // Blocks the screen only when there is no list to show; otherwise it's a message.
                if (list == null) {
                    reduce { state.copy(isLoading = false, isRefreshing = false, error = failed) }
                } else {
                    reduce { state.copy(isLoading = false, isRefreshing = false) }
                    postSideEffect(ShoppingListDetailSideEffect.ShowMessage(failed))
                }
            },
            ifRight = { reduce { state.copy(isLoading = false, isRefreshing = false) } }
        )
    }

    private fun searchAddSuggestions(text: String) {
        addSearch?.cancel()
        addSearch = intent {
            delay(ADD_SEARCH_DEBOUNCE_MS.milliseconds)
            val query = addItemQuery(text, loadUnits())
            if (query.term.isBlank()) {
                addResults = emptyList()
                reduce {
                    state.copy(addSuggestions = emptyList(), addHighlightedId = null, addSuggestionQuery = "")
                }
                return@intent
            }
            repository.searchFoods(query.term).onRight { foods ->
                addResults = foods
                reduce {
                    state.copy(
                        addSuggestions = foods.map { it.toOptionUi() },
                        addHighlightedId = foods.firstOrNull { it.isNamed(query.term) }?.id,
                        addSuggestionQuery = query.term,
                    )
                }
            }
        }
    }

    /** Adds what's typed, as [picked] when the user chose a suggestion. */
    private fun addItem(picked: ShoppingFood?) = intent {
        val text = state.addText.trim()
        if (text.isEmpty() || state.isAdding) return@intent
        addSearch?.cancel()
        reduce { state.copy(isAdding = true) }
        resolveAndAdd(text, picked).fold(
            ifLeft = {
                reduce { state.copy(isAdding = false) }
                postSideEffect(updateFailed())
            },
            ifRight = {
                addResults = emptyList()
                reduce {
                    state.copy(
                        isAdding = false,
                        addText = "",
                        addSuggestions = emptyList(),
                        addHighlightedId = null,
                        addSuggestionQuery = "",
                    )
                }
            }
        )
    }

    /**
     * Text that just names a food (picked, or an exact suggestion) adds that food. Anything more,
     * like "2 cups milk", goes through Mealie's ingredient parser for its quantity, unit and food;
     * if the parser is unavailable or finds no known food, the text is kept as a plain note.
     */
    private suspend fun resolveAndAdd(
        text: String,
        picked: ShoppingFood?
    ): Either<ShoppingListError, Unit> {
        val query = addItemQuery(text, loadUnits())
        if (!query.hasExtras) {
            val food = picked ?: addResults.firstOrNull { it.isNamed(query.term) }
            if (food != null) return repository.addFoodItem(listId, food, 1.0, null, "")
        }
        val parsed = repository.parseIngredient(text).getOrNull()
            ?: return if (picked != null) {
                repository.addFoodItem(listId, picked, 1.0, null, "")
            } else {
                repository.addItem(listId, text)
            }
        val food = picked ?: parsed.food ?: parsed.foodName?.let { findFoodNamed(it) }
            ?: return repository.addItem(listId, text)
        // A unit the server doesn't know can't be linked, so it stays readable in the note.
        val note = listOfNotNull(
            parsed.unitName?.takeIf { parsed.unit == null && it.isNotBlank() },
            parsed.note.takeIf { it.isNotBlank() },
        ).joinToString(" ")
        return repository.addFoodItem(
            listId = listId,
            food = food,
            quantity = parsed.quantity?.takeIf { it > 0 } ?: 1.0,
            unit = parsed.unit,
            note = note,
        )
    }

    private suspend fun findFoodNamed(name: String): ShoppingFood? =
        addResults.firstOrNull { it.isNamed(name) }
            ?: repository.searchFoods(name).getOrNull()?.firstOrNull { it.isNamed(name) }

    /** Units are only needed to read a typed unit, so they're fetched on first use. */
    private suspend fun loadUnits(): List<ShoppingUnit> {
        if (units.isEmpty()) repository.units().onRight { units = it }
        return units
    }

    private fun openEditor(itemId: String) = intent {
        val item = list?.items?.firstOrNull { it.id == itemId } ?: return@intent
        editorFoodName = item.food?.name
        reduce {
            state.copy(
                editor = ItemEditorUi(
                    itemId = item.id,
                    quantity = formatEditableQuantity(item.quantity),
                    unitId = item.unit?.id,
                    foodQuery = item.food?.name.orEmpty(),
                    food = item.food?.toOptionUi(),
                    note = item.note,
                ),
                foodSuggestions = emptyList(),
            )
        }
        val loaded = loadUnits()
        reduce { state.copy(units = loaded.map { it.toOptionUi() }) }
    }

    private fun searchFoods(query: String) {
        foodSearch?.cancel()
        foodSearch = intent {
            reduce {
                val editor = state.editor
                // Typing over a chosen food un-chooses it, so what's saved matches what's shown.
                val food = editor?.food?.takeIf { editorFoodName == query }
                if (food == null) editorFoodName = null
                state.copy(editor = editor?.copy(foodQuery = query, food = food))
            }
            if (query.isBlank()) {
                reduce { state.copy(foodSuggestions = emptyList()) }
                return@intent
            }
            delay(FOOD_SEARCH_DEBOUNCE_MS.milliseconds)
            repository.searchFoods(query.trim()).onRight { foods ->
                foodResults = foods
                reduce { state.copy(foodSuggestions = foods.map { it.toOptionUi() }) }
            }
        }
    }

    private fun saveEditor() = intent {
        val editor = state.editor ?: return@intent
        val item = list?.items?.firstOrNull { it.id == editor.itemId } ?: return@intent
        val food = when (val chosen = editor.food) {
            null -> null
            else -> foodResults.firstOrNull { it.id == chosen.id }
                ?: item.food?.takeIf { it.id == chosen.id }
        }
        val foodChanged = food?.id != item.food?.id
        val updated = item.copy(
            quantity = editor.quantity.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0)
                ?: item.quantity,
            unit = units.firstOrNull { it.id == editor.unitId }
                ?: item.unit?.takeIf { it.id == editor.unitId },
            food = food,
            note = editor.note.trim(),
            // A new food brings its own aisle, as it does in Mealie's own editor.
            labelId = if (foodChanged && food?.labelId != null) food.labelId else item.labelId,
            label = if (foodChanged && food?.labelId != null) null else item.label,
        )
        reduce { state.copy(editor = editor.copy(isSaving = true)) }
        repository.updateItem(updated).fold(
            ifLeft = {
                reduce { state.copy(editor = state.editor?.copy(isSaving = false)) }
                postSideEffect(updateFailed())
            },
            ifRight = { reduce { state.copy(editor = null, foodSuggestions = emptyList()) } }
        )
    }

    private fun ShoppingListDetailState.withList(list: ShoppingList?): ShoppingListDetailState {
        if (list == null) return this
        val checked = list.items.count { it.checked }
        return copy(
            name = UiText.Dynamic(list.name),
            remainingCount = list.items.size - checked,
            checkedCount = checked,
            progress = if (list.items.isEmpty()) 0f else checked.toFloat() / list.items.size,
            linkedRecipes = list.toLinkedRecipesUi(),
            sections = list.toSections(grouping, amountFormat, checkedToBottom),
            checkedItems = list.checkedItemsUi(amountFormat, checkedToBottom),
        )
    }

    private fun updateFailed() =
        ShoppingListDetailSideEffect.ShowMessage(UiText.Resource(StringKey.ShoppingListUpdateFailed))
}
