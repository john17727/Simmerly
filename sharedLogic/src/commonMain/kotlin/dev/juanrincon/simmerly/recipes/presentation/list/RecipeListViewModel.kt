package dev.juanrincon.simmerly.recipes.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dev.juanrincon.simmerly.cookbooks.domain.CookbookRepository
import dev.juanrincon.simmerly.profile.domain.MembersRepository
import dev.juanrincon.simmerly.recipes.domain.RecipeRepository
import dev.juanrincon.simmerly.recipes.domain.model.RecipeSummary
import dev.juanrincon.simmerly.recipes.domain.query.Organizer
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerGroup
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerRepository
import dev.juanrincon.simmerly.recipes.domain.query.RecipeFilters
import dev.juanrincon.simmerly.recipes.domain.query.RecipeQuery
import dev.juanrincon.simmerly.recipes.domain.query.RecipeQueryRepository
import dev.juanrincon.simmerly.recipes.domain.query.RecipeShortcutsRepository
import dev.juanrincon.simmerly.recipes.domain.query.RecipeSort
import dev.juanrincon.simmerly.recipes.domain.query.RecipeSortKey
import dev.juanrincon.simmerly.recipes.domain.query.ShortcutKeys
import dev.juanrincon.simmerly.recipes.domain.query.atoms
import dev.juanrincon.simmerly.recipes.domain.query.get
import dev.juanrincon.simmerly.recipes.domain.query.toggle
import dev.juanrincon.simmerly.recipes.domain.query.with
import dev.juanrincon.simmerly.recipes.domain.query.without
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.FoodSearch
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.LoosenSuggestion
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListSideEffect
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeListViewModel(
    private val repository: RecipeRepository,
    private val queries: RecipeQueryRepository,
    private val organizers: OrganizerRepository,
    private val shortcuts: RecipeShortcutsRepository,
    private val cookbooks: CookbookRepository,
    private val members: MembersRepository,
    /** Set when this list is a cookbook's: every query is scoped to it, and counts are its own. */
    private val cookbookId: String? = null,
) : OrbitContainerHost<RecipeListState, RecipeListState, RecipeListSideEffect>, ViewModel() {

    override val container: OrbitContainer<RecipeListState, RecipeListState, RecipeListSideEffect> =
        orbitContainer(initialState = RecipeListState(query = RecipeQuery(cookbookId = cookbookId))) {
            observePickers()
            observeShortcuts()
            observeCounts()
            countLibrary()
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<RecipeListState> get() = container.stateFlow
    val sideEffectFlow: Flow<RecipeListSideEffect> get() = container.sideEffectFlow

    // The plain list is the repository's cached, preference-merged stream; any filter or sort
    // switches to that query's own cached list. Switching back reuses the plain list's cache.
    val recipes: Flow<PagingData<RecipeSummary>> = container.stateFlow
        .map { it.query }
        .distinctUntilChanged()
        .flatMapLatest { query ->
            if (query.isDefault) repository.recipeList() else queries.filteredRecipes(query)
        }
        .cachedIn(viewModelScope)

    // Swift-friendly paging facade — PagingData/collectAsLazyPagingItems are Compose-only.
    // Only the iOS list reads this. Collected lazily, so Android/desktop never run the extra
    // query over every recipe (and its tag/category relations) that feeds it.
    val pagedRecipes: StateFlow<List<RecipeSummary>> = repository.observeAllRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _endReached = MutableStateFlow(false)
    val endReached: StateFlow<Boolean> = _endReached.asStateFlow()

    /**
     * The one function exposed besides [onEvent], and only for SwiftUI: `.refreshable` keeps its
     * spinner up until the awaited call returns, and an event is fire-and-forget so it can't
     * report when the refresh finished. Everything else, including Compose's refresh, goes
     * through [onEvent]. Returns false when the refresh failed, so the screen can say so.
     */
    suspend fun refreshAndAwait(): Boolean {
        if (_isLoadingMore.value) return true
        _isLoadingMore.value = true
        _endReached.value = false
        val result = repository.refreshRecipeList()
        result.onRight { hasMore -> _endReached.value = !hasMore }
        _isLoadingMore.value = false
        return result.isRight()
    }

    private suspend fun loadNextPage() {
        if (_isLoadingMore.value || _endReached.value) return
        _isLoadingMore.value = true
        repository.loadNextRecipePage().onRight { hasMore -> _endReached.value = !hasMore }
        _isLoadingMore.value = false
    }

    fun onEvent(event: RecipeListIntent) {
        when (event) {
            is RecipeListIntent.OnFavoriteToggled -> intent {
                repository.setFavorite(event.recipeId, event.favorite)
            }
            is RecipeListIntent.OnRatingChanged -> intent {
                repository.setRating(event.recipeId, event.rating)
            }
            RecipeListIntent.OnLoadMore -> intent { loadNextPage() }
            RecipeListIntent.OnRefresh -> intent {
                if (state.query.sort.key == RecipeSortKey.Random) shuffle() else refreshAndAwait()
            }
            is RecipeListIntent.OnSearchQueryChanged -> intent {
                reduce { state.copy(searchQuery = event.query) }
            }

            is RecipeListIntent.OnSortPicked -> intent {
                val current = state.query.sort
                val sort = when {
                    event.key == current.key -> current
                    event.key == RecipeSortKey.Random -> RecipeSort(event.key, seed = newSeed())
                    else -> RecipeSort(event.key)
                }
                reduce { state.copy(query = state.query.copy(sort = sort)) }
            }
            is RecipeListIntent.OnSortDirectionPicked -> intent {
                val sort = state.query.sort
                if (sort.key != RecipeSortKey.Random) {
                    reduce { state.copy(query = state.query.copy(sort = sort.copy(reversed = event.reversed))) }
                }
            }
            RecipeListIntent.OnShuffle -> intent {
                shuffle()
                postSideEffect(RecipeListSideEffect.Shuffled)
            }

            is RecipeListIntent.OnFiltersChanged -> setFilters { event.filters }
            is RecipeListIntent.OnOrganizerToggled -> intent {
                if (event.group == OrganizerGroup.Foods) {
                    reduce { state.copy(foodNames = state.foodNames + (event.organizer.id to event.organizer.name)) }
                }
                reduce { state.withFilters(state.filters.toggle(event.group, event.organizer.id)) }
            }
            is RecipeListIntent.OnMatchAllChanged -> setFilters {
                it.with(event.group, it[event.group].copy(matchAll = event.matchAll))
            }
            is RecipeListIntent.OnGroupCleared -> setFilters {
                it.with(event.group, it[event.group].copy(ids = emptySet(), matchAll = false))
            }
            RecipeListIntent.OnClearFilters -> setFilters { RecipeFilters() }
            is RecipeListIntent.OnFoodSearchChanged -> searchFoods(event.query)

            is RecipeListIntent.OnShortcutTapped -> intent {
                val shortcut = state.shortcuts.shortcuts.firstOrNull { it.key == event.key } ?: return@intent
                reduce { state.withFilters(shortcut.toggle(state.filters)) }
                // Tapping clears every "new" ring, as on the board.
                if (state.shortcuts.shortcuts.any { it.isNew }) {
                    shortcuts.update { it.copy(shortcuts = it.shortcuts.map { s -> s.copy(isNew = false) }) }
                }
            }
            is RecipeListIntent.OnShortcutPinToggled -> intent {
                val wasPinned = state.shortcuts.shortcuts.firstOrNull { it.key == event.key }?.pinned ?: return@intent
                shortcuts.update { settings ->
                    settings.copy(shortcuts = settings.shortcuts.map {
                        if (it.key == event.key) it.copy(pinned = !it.pinned, isNew = false) else it
                    })
                }
                if (event.fromMenu && !wasPinned) postSideEffect(RecipeListSideEffect.ShortcutPinned)
            }
            is RecipeListIntent.OnShortcutRemoved -> intent {
                val list = state.shortcuts.shortcuts
                val index = list.indexOfFirst { it.key == event.key }
                if (index < 0) return@intent
                shortcuts.update { settings -> settings.copy(shortcuts = settings.shortcuts.filterNot { it.key == event.key }) }
                if (event.fromMenu) postSideEffect(RecipeListSideEffect.ShortcutRemoved(index, list[index]))
            }
            is RecipeListIntent.OnShortcutRestored -> intent {
                shortcuts.update { settings ->
                    if (settings.isFull || settings.shortcuts.any { it.key == event.shortcut.key }) settings
                    else settings.copy(
                        shortcuts = settings.shortcuts.toMutableList().apply {
                            add(event.index.coerceIn(0, size), event.shortcut)
                        }
                    )
                }
            }
            RecipeListIntent.OnShortcutsReset -> intent {
                shortcuts.update { it.copy(shortcuts = ShortcutKeys.defaults) }
            }
            RecipeListIntent.OnAutoShortcutsToggled -> intent {
                shortcuts.update { it.copy(autoUpdate = !it.autoUpdate) }
            }

            is RecipeListIntent.OnSaveAsCookbook -> intent {
                val name = event.name.trim()
                if (name.isEmpty() || state.isSavingCookbook || state.filters.isEmpty) return@intent
                reduce { state.copy(isSavingCookbook = true) }
                cookbooks.create(name, description = "", filters = state.filters, public = false)
                    .onRight { postSideEffect(RecipeListSideEffect.CookbookSaved(it.name, it.id)) }
                    .onLeft { postSideEffect(RecipeListSideEffect.CookbookSaveFailed) }
                reduce { state.copy(isSavingCookbook = false) }
            }
        }
    }

    private fun setFilters(transform: (RecipeFilters) -> RecipeFilters) = intent {
        reduce { state.withFilters(transform(state.filters)) }
    }

    private fun RecipeListState.withFilters(filters: RecipeFilters): RecipeListState =
        copy(query = query.copy(filters = filters))

    private suspend fun Syntax<RecipeListState, RecipeListSideEffect>.shuffle() {
        val sort = state.query.sort
        if (sort.key != RecipeSortKey.Random) return
        reduce { state.copy(query = state.query.copy(sort = sort.copy(seed = newSeed()))) }
    }

    private fun newSeed(): String = Random.nextLong().toULong().toString(36)

    private fun searchFoods(query: String) = intent {
        reduce { state.copy(foodSearch = state.foodSearch.copy(query = query, isLoading = true, failed = false)) }
        // Typing restarts the wait, so only a pause in typing reaches the server.
        delay(SEARCH_DEBOUNCE_MS.milliseconds)
        if (state.foodSearch.query != query) return@intent
        val result = organizers.searchFoods(query.trim())
        if (state.foodSearch.query != query) return@intent
        reduce {
            state.copy(
                foodSearch = FoodSearch(
                    query = query,
                    results = result.getOrNull().orEmpty(),
                    failed = result.isLeft(),
                )
            )
        }
    }

    private fun observePickers() = intent {
        combine(
            organizers.observeCategories(),
            organizers.observeTags(),
            organizers.observeTools(),
            members.observe(),
        ) { categories, tags, tools, household ->
            val groups = mapOf(
                OrganizerGroup.Categories to categories,
                OrganizerGroup.Tags to tags,
                OrganizerGroup.Tools to tools,
            )
            groups to household.members.map { Organizer(it.id, it.fullName) }
        }.collect { [groups, people] ->
            reduce { state.copy(organizers = groups, members = people) }
        }
    }

    private fun observeShortcuts() = intent {
        shortcuts.observe().collect { reduce { state.copy(shortcuts = it) } }
    }

    /**
     * Counts what the current filters match, once they settle. When nothing matches it also
     * counts what giving up each filter would bring back, for the no-matches suggestions.
     */
    private fun observeCounts() = intent {
        container.stateFlow
            .map { it.query.copy(sort = RecipeSort()) }
            .distinctUntilChanged()
            .collectLatest { query ->
                if (query.filters.isEmpty && query.cookbookId == null) {
                    reduce { state.copy(resultCount = null, suggestions = emptyList(), offline = false) }
                    return@collectLatest
                }
                delay(COUNT_DEBOUNCE_MS.milliseconds)
                val match = queries.matchCount(query)
                val suggestions = if (match.count > 0) emptyList() else suggestionsFor(query)
                reduce { state.copy(resultCount = match.count, offline = match.onDevice, suggestions = suggestions) }
            }
    }

    private suspend fun suggestionsFor(query: RecipeQuery): List<LoosenSuggestion> =
        query.filters.atoms()
            .map { atom ->
                val looser = query.filters.without(atom)
                LoosenSuggestion(atom, queries.matchCount(query.copy(filters = looser)).count, looser)
            }
            .sortedByDescending { it.count }
            .take(MAX_SUGGESTIONS)

    private fun countLibrary() = intent {
        val all = queries.matchCount(RecipeQuery(cookbookId = cookbookId))
        reduce { state.copy(libraryCount = all.count) }
        // The household list is only for "Added by"; failing to refresh it keeps what's stored.
        members.refresh(detailed = false)
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
        const val COUNT_DEBOUNCE_MS = 250L
        const val MAX_SUGGESTIONS = 4
    }
}
