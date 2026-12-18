package dev.juanrincon.simmerly.recipes.presentation.list

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.rememberCoroutineScope
import dev.juanrincon.simmerly.recipes.domain.query.RecipeSortKey
import dev.juanrincon.simmerly.recipes.presentation.list.filters.FilterHeader
import dev.juanrincon.simmerly.recipes.presentation.list.filters.FilterSheetsHost
import dev.juanrincon.simmerly.recipes.presentation.list.filters.FilterText
import dev.juanrincon.simmerly.recipes.presentation.list.filters.NoMatches
import dev.juanrincon.simmerly.recipes.presentation.list.filters.OpenFilterSheet
import dev.juanrincon.simmerly.recipes.presentation.list.filters.rememberFilterSheetState
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListState
import kotlinx.coroutines.launch
import kotlin.time.Clock
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import dev.juanrincon.simmerly.recipes.domain.model.RecipeSummary

@Composable
internal fun CompactRecipeList(
    lazyPagingItems: LazyPagingItems<RecipeSummary>,
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onSearchClicked: () -> Unit,
    onRecipeSelected: (String) -> Unit,
    lazyGridState: LazyGridState,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    shelf: (@Composable () -> Unit)? = null,
    openFilters: Boolean = false,
    onOpenFiltersHandled: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
) {
    val sheets = rememberFilterSheetState()
    LaunchedEffect(openFilters) {
        if (openFilters) {
            sheets.open = OpenFilterSheet.Filters
            onOpenFiltersHandled()
        }
    }
    val scope = rememberCoroutineScope()
    val ingredientsOffline: () -> Unit = {
        scope.launch {
            snackbarHostState.showSnackbar("Ingredient filtering needs your server. Try again when you’re back online.")
        }
    }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Recipes") },
                actions = {
                    IconButton(onClick = onSearchClicked) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            FilterHeader(
                state = state,
                onOpenFilters = { sheets.open = OpenFilterSheet.Filters },
                onOpenSort = { sheets.open = OpenFilterSheet.Sort },
                onShortcutTapped = { onEvent(RecipeListIntent.OnShortcutTapped(it)) },
                onShortcutHeld = { sheets.open = OpenFilterSheet.ShortcutMenu(it) },
                onOpenPicker = { sheets.open = OpenFilterSheet.Picker(it, fromFilters = false) },
                onIngredientsOffline = ingredientsOffline,
                onSave = { sheets.open = OpenFilterSheet.Save },
                onClearAll = { onEvent(RecipeListIntent.OnClearFilters) },
            )
            // Pull-to-refresh always asks the server, whatever the list's age; opening the screen
            // only refreshes a stale list. Under "Surprise me" it deals a new order instead.
            PullToRefreshBox(
                isRefreshing = lazyPagingItems.isRefreshingExistingItems,
                onRefresh = {
                    if (state.query.sort.key == RecipeSortKey.Random) onEvent(RecipeListIntent.OnRefresh)
                    else lazyPagingItems.refresh()
                },
                modifier = Modifier.fillMaxSize()
            ) {
                RecipeList(
                    lazyPagingItems = lazyPagingItems,
                    state = state,
                    shelf = shelf,
                    onEvent = onEvent,
                    onRecipeSelected = onRecipeSelected,
                    sharedTransitionScope = sharedTransitionScope,
                    lazyGridState = lazyGridState,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
    FilterSheetsHost(sheets, state, onEvent, onIngredientsOffline = ingredientsOffline)
}

@Composable
internal fun RecipeList(
    lazyPagingItems: LazyPagingItems<RecipeSummary>,
    state: RecipeListState,
    shelf: (@Composable () -> Unit)?,
    onEvent: (RecipeListIntent) -> Unit,
    onRecipeSelected: (String) -> Unit,
    lazyGridState: LazyGridState,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
) {
    val sortByMade = state.query.sort.key == RecipeSortKey.LastMade
    val now = remember(sortByMade) { Clock.System.now() }
    val noMatches = !state.filters.isEmpty && state.resultCount == 0 &&
        lazyPagingItems.itemCount == 0 && lazyPagingItems.loadState.refresh !is LoadState.Loading
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 320.dp),
        state = lazyGridState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.clip(shape = MaterialTheme.shapes.medium)
    ) {
        // The shelf scrolls away with the list (edge to edge, so it takes back the grid's padding).
        if (shelf != null) {
            item(key = "cookbook-shelf", span = { GridItemSpan(maxLineSpan) }, contentType = "shelf") {
                Box(Modifier.layout { measurable, constraints ->
                    val extra = 32.dp.roundToPx()
                    val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra, minWidth = constraints.maxWidth + extra))
                    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
                }) { shelf() }
            }
        }
        // Skeletons are for the first load only; a refresh over existing items keeps them (and the
        // scroll position) instead of swapping the whole grid out.
        if (noMatches) {
            item(key = "no-matches", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                NoMatches(state, onEvent)
            }
        } else if (lazyPagingItems.loadState.refresh is LoadState.Loading && lazyPagingItems.itemCount == 0) {
            items(6, key = { "skeleton-$it" }, contentType = { "skeleton" }) {
                RecipeCardSkeleton(modifier = Modifier.fillMaxWidth())
            }
        } else {
            items(
                count = lazyPagingItems.itemCount,
                key = { index -> lazyPagingItems.peek(index)?.id ?: "placeholder-$index" },
                contentType = { "recipe" }
            ) { index ->
                val item = lazyPagingItems[index] ?: return@items
                RecipeCard(
                    item,
                    onClick = { onRecipeSelected(item.id) },
                    onFavoriteClick = { onEvent(RecipeListIntent.OnFavoriteToggled(item.id, it)) },
                    sharedTransitionScope = sharedTransitionScope,
                    madeLabel = if (sortByMade) FilterText.madeAgo(item.lastMade, now) else null,
                    modifier = Modifier.fillMaxWidth().animateItem()
                )
            }
            if (lazyPagingItems.loadState.append is LoadState.Loading) {
                item(key = "append-skeleton", span = { GridItemSpan(maxLineSpan) }, contentType = "skeleton") {
                    RecipeCardSkeleton(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
