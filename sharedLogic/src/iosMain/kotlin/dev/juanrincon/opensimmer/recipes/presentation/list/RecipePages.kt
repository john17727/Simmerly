package dev.juanrincon.opensimmer.recipes.presentation.list

import androidx.lifecycle.viewModelScope
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.PagingDataEvent
import androidx.paging.PagingDataPresenter
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * [RecipeListViewModel.recipes] for SwiftUI, which has no `collectAsLazyPagingItems`: the loaded
 * recipes as a plain list, and what's loading. It follows the view model's query (plain list,
 * filters, sort, cookbook) and lives as long as the view model does.
 *
 * Call [loadAround] as rows come on screen so the next page loads, the way reading an item from
 * `LazyPagingItems` does.
 */
@Suppress("unused") // Used from Swift
class RecipePages(viewModel: RecipeListViewModel) {

    private val _items = MutableStateFlow<List<RecipeSummary>>(emptyList())
    val items: StateFlow<List<RecipeSummary>> = _items.asStateFlow()

    private val _status = MutableStateFlow(PageStatus())
    val status: StateFlow<PageStatus> = _status.asStateFlow()

    private val presenter = object : PagingDataPresenter<RecipeSummary>(mainContext = Dispatchers.Main) {
        override suspend fun presentPagingDataEvent(event: PagingDataEvent<RecipeSummary>) {
            _items.value = snapshot().items
        }
    }

    init {
        viewModel.viewModelScope.launch(Dispatchers.Main) {
            launch { viewModel.recipes.collectLatest(presenter::collectFrom) }
            presenter.loadStateFlow.filterNotNull().collect { _status.value = it.toStatus() }
        }
    }

    /** Tells the pager row [index] is on screen; near the end, that loads the next page. */
    fun loadAround(index: Int) {
        if (index in 0 until presenter.size) presenter[index]
    }

    /**
     * Pull to refresh: asks the server again and returns once the list has its answer. False when
     * that failed, and the recipes already on screen stay.
     */
    suspend fun refresh(): Boolean {
        presenter.refresh()
        val done = withTimeoutOrNull(30.seconds) {
            presenter.loadStateFlow.filterNotNull()
                .dropWhile { it.refresh !is LoadState.Loading }
                .first { it.refresh !is LoadState.Loading }
        } ?: return false
        return done.refresh !is LoadState.Error
    }

    private fun CombinedLoadStates.toStatus() = PageStatus(
        isRefreshing = refresh is LoadState.Loading,
        isAppending = append is LoadState.Loading,
        endReached = append.endOfPaginationReached,
    )
}

/** What [RecipePages] is doing, as plain flags. */
data class PageStatus(
    @Suppress("unused") // Used from Swift
    val isRefreshing: Boolean = true,
    @Suppress("unused") // Used from Swift
    val isAppending: Boolean = false,
    val endReached: Boolean = false,
)
