package dev.juanrincon.opensimmer.recipes.presentation.list

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.opensimmer.recipes.presentation.imports.ImportJobCards
import dev.juanrincon.opensimmer.recipes.presentation.imports.ImportWaysSheet
import dev.juanrincon.opensimmer.recipes.presentation.imports.RecipeImports
import dev.juanrincon.opensimmer.recipes.presentation.imports.haveCards
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FilterHeader
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FilterSheetsHost
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FilterText
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.NoMatches
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.OpenFilterSheet
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.rememberFilterSheetState
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExtendedFloatingActionButton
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
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.recipes_import
import opensimmer.shared.generated.resources.recipes_ingredient_filtering_needs_your_server_try
import opensimmer.shared.generated.resources.recipes_recipes
import opensimmer.shared.generated.resources.recipes_search

@Composable
internal fun CompactRecipeList(
    lazyPagingItems: LazyPagingItems<RecipeSummary>,
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onSearchClicked: () -> Unit,
    onRefreshed: () -> Unit,
    onRecipeSelected: (String) -> Unit,
    lazyGridState: LazyGridState,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    shelf: (@Composable () -> Unit)? = null,
    openFilters: Boolean = false,
    onOpenFiltersHandled: () -> Unit = {},
    imports: RecipeImports? = null,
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
            snackbarHostState.showSnackbar(getString(Res.string.recipes_ingredient_filtering_needs_your_server_try))
        }
    }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())

    var importSheetOpen by rememberSaveable { mutableStateOf(false) }
    val jobs = imports?.state?.jobs.orEmpty()
    val jobCards: (@Composable () -> Unit)? = if (imports != null && jobs.haveCards) {
        {
            ImportJobCards(imports)
        }
    } else null
    // The grid holds on to the recipe at the top, so a card added above it would be out of sight.
    LaunchedEffect(jobCards != null) {
        if (jobCards != null && lazyGridState.firstVisibleItemIndex <= 1) lazyGridState.scrollToItem(0)
    }
    if (importSheetOpen && imports != null) {
        ImportWaysSheet(
            ai = imports.state.ai,
            onDismiss = { importSheetOpen = false },
            onPick = { way, url ->
                importSheetOpen = false
                imports.onOpen(RecipeImportArgs(way, url))
            },
            onSetUpAi = {
                importSheetOpen = false
                imports.onSetUpAi()
            },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(Res.string.recipes_recipes)) },
                actions = {
                    IconButton(onClick = onSearchClicked) {
                        Icon(Icons.Rounded.Search, contentDescription = stringResource(Res.string.recipes_search))
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            if (imports != null) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(Res.string.recipes_import)) },
                    // The button hides its text from screen readers, so the icon says it.
                    icon = { Icon(Icons.Outlined.Download, contentDescription = stringResource(Res.string.recipes_import)) },
                    onClick = { importSheetOpen = true },
                )
            }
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
                    onRefreshed()
                },
                modifier = Modifier.fillMaxSize()
            ) {
                RecipeList(
                    lazyPagingItems = lazyPagingItems,
                    state = state,
                    shelf = shelf,
                    jobCards = jobCards,
                    bottomPadding = if (imports != null) FAB_CLEARANCE else 16.dp,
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

/** Room to scroll the last recipe clear of the Import button. */
private val FAB_CLEARANCE = 88.dp

@Composable
internal fun RecipeList(
    lazyPagingItems: LazyPagingItems<RecipeSummary>,
    state: RecipeListState,
    shelf: (@Composable () -> Unit)?,
    onEvent: (RecipeListIntent) -> Unit,
    onRecipeSelected: (String) -> Unit,
    lazyGridState: LazyGridState,
    modifier: Modifier = Modifier,
    /** The imports under way, above everything else. */
    jobCards: (@Composable () -> Unit)? = null,
    bottomPadding: Dp = 16.dp,
    sharedTransitionScope: SharedTransitionScope? = null,
) {
    val sortByMade = state.query.sort.key == RecipeSortKey.LastMade
    val now = remember(sortByMade) { Clock.System.now() }
    val noMatches = !state.filters.isEmpty && state.resultCount == 0 &&
        lazyPagingItems.itemCount == 0 && lazyPagingItems.loadState.refresh !is LoadState.Loading
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 320.dp),
        state = lazyGridState,
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.clip(shape = MaterialTheme.shapes.medium)
    ) {
        if (jobCards != null) {
            item(key = "import-jobs", span = { GridItemSpan(maxLineSpan) }, contentType = "import-jobs") { jobCards() }
        }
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
                    madeLabel = if (sortByMade) FilterText.madeAgo(item.lastMade, now).asString() else null,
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
