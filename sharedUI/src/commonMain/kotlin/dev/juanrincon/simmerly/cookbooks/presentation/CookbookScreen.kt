package dev.juanrincon.simmerly.cookbooks.presentation

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import dev.juanrincon.simmerly.cookbooks.domain.Cookbook
import dev.juanrincon.simmerly.cookbooks.presentation.orbit.CookbookSideEffect
import dev.juanrincon.simmerly.core.presentation.plainTextClipEntry
import dev.juanrincon.simmerly.recipes.domain.model.RecipeSummary
import dev.juanrincon.simmerly.recipes.domain.query.ReadyIn
import dev.juanrincon.simmerly.recipes.domain.query.RecipeSortKey
import dev.juanrincon.simmerly.recipes.presentation.list.RecipeCard
import dev.juanrincon.simmerly.recipes.presentation.list.RecipeCardSkeleton
import dev.juanrincon.simmerly.recipes.presentation.list.RecipeListViewModel
import dev.juanrincon.simmerly.recipes.presentation.list.filters.FilterSheetsHost
import dev.juanrincon.simmerly.recipes.presentation.list.filters.FilterText
import dev.juanrincon.simmerly.recipes.presentation.list.filters.OpenFilterSheet
import dev.juanrincon.simmerly.recipes.presentation.list.filters.RailChip
import dev.juanrincon.simmerly.recipes.presentation.list.filters.rememberFilterSheetState
import dev.juanrincon.simmerly.recipes.presentation.list.isRefreshingExistingItems
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListSideEffect
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListState
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock

/** Which of the cookbook's own sheets is open (the sort and filter sheets have their own state). */
internal enum class CookbookSheet { Menu, Edit, Delete }

/**
 * One cookbook: its header, chips that narrow it for this user only, and its recipes. The list is
 * a cookbook-scoped recipe list, so sorting and filtering work as they do on Recipes.
 */
@Composable
fun CookbookScreen(
    cookbookId: String,
    onNavigateBack: () -> Unit,
    onRecipeSelected: (String) -> Unit,
    onChangeFilters: (String) -> Unit,
    onReorder: () -> Unit,
    onDeleted: (DeletedCookbook) -> Unit,
    onOpenCookbook: (String) -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    viewModel: CookbookViewModel = koinViewModel { parametersOf(cookbookId) },
    listViewModel: RecipeListViewModel = koinViewModel { parametersOf(cookbookId) },
) {
    val state by viewModel.stateFlow.collectAsState()
    val listState by listViewModel.stateFlow.collectAsState()
    val recipes = listViewModel.recipes.collectAsLazyPagingItems()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf<CookbookSheet?>(null) }
    val filterSheets = rememberFilterSheetState()

    // Deleted from another device, or here: nothing left to show.
    LaunchedEffect(state.loaded, state.cookbook) {
        if (state.loaded && state.cookbook == null) onNavigateBack()
    }
    CollectCookbookEffects(viewModel, snackbar, onDeleted, onOpenCookbook)
    LaunchedEffect(listViewModel) {
        listViewModel.sideEffectFlow.collect { effect ->
            if (effect == RecipeListSideEffect.Shuffled) {
                scope.launch { snackbar.showSnackbar("Shuffled. Pull down on the list to shuffle again.") }
            }
        }
    }

    val ingredientsOffline: () -> Unit = {
        scope.launch {
            snackbar.showSnackbar("Ingredient filtering needs your server. Try again when you’re back online.")
        }
    }
    val cookbook = state.cookbook

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (cookbook != null) {
                        IconButton(onClick = { sheet = CookbookSheet.Menu }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More for ${cookbook.name}")
                        }
                    }
                },
            )
        },
        modifier = modifier,
    ) { padding ->
        if (cookbook == null) return@Scaffold
        PullToRefreshBox(
            isRefreshing = recipes.isRefreshingExistingItems,
            onRefresh = {
                if (listState.query.sort.key == RecipeSortKey.Random) listViewModel.onEvent(RecipeListIntent.OnRefresh)
                else recipes.refresh()
            },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            CookbookContent(
                cookbook = cookbook,
                listState = listState,
                recipes = recipes,
                onListEvent = listViewModel::onEvent,
                onRecipeSelected = onRecipeSelected,
                onOpenSort = { filterSheets.open = OpenFilterSheet.Sort },
                onOpenFilters = { filterSheets.open = OpenFilterSheet.Filters },
                onChangeFilters = { onChangeFilters(cookbook.id) },
                sharedTransitionScope = sharedTransitionScope,
            )
        }
    }

    if (cookbook != null) {
        CookbookSheets(
            sheet = sheet,
            cookbook = cookbook,
            state = state,
            listState = listState,
            onEvent = viewModel::onEvent,
            onChangeFilters = { onChangeFilters(cookbook.id) },
            onReorder = onReorder,
            onOpenSheet = { sheet = it },
            onDismiss = { sheet = null },
        )
    }
    FilterSheetsHost(filterSheets, listState, listViewModel::onEvent, onIngredientsOffline = ingredientsOffline)
}

@Composable
private fun CookbookContent(
    cookbook: Cookbook,
    listState: RecipeListState,
    recipes: LazyPagingItems<RecipeSummary>,
    onListEvent: (RecipeListIntent) -> Unit,
    onRecipeSelected: (String) -> Unit,
    onOpenSort: () -> Unit,
    onOpenFilters: () -> Unit,
    onChangeFilters: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
) {
    val narrowed = !listState.filters.isEmpty
    // Everything the cookbook holds: counted for this cookbook alone, or its cover's count.
    val base = listState.libraryCount ?: cookbook.total
    val loading = recipes.loadState.refresh is LoadState.Loading
    val empty = recipes.itemCount == 0 && !loading &&
        (if (narrowed) listState.resultCount == 0 else base == 0)
    val sortByMade = listState.query.sort.key == RecipeSortKey.LastMade
    val now = remember(sortByMade) { Clock.System.now() }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 320.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        fullWidth("header") {
            Column {
                if (listState.offline) OfflineNote()
                CookbookHeader(cookbook, listState)
                NarrowChips(listState, onListEvent, onOpenSort, onOpenFilters)
                CountLine(
                    text = when {
                        !narrowed -> recipeCount(base)
                        listState.resultCount == null -> "Counting…"
                        base == null -> recipeCount(listState.resultCount)
                        else -> "${listState.resultCount} of ${recipeCount(base)}"
                    },
                    narrowed = narrowed,
                    onClear = { onListEvent(RecipeListIntent.OnClearFilters) },
                )
            }
        }
        when {
            empty -> fullWidth("empty") {
                EmptyCookbook(
                    base = base ?: 0,
                    narrowed = narrowed,
                    canChangeFilters = (base ?: 0) == 0 && cookbook.isMine && !cookbook.isAdvanced && !listState.offline,
                    onChangeFilters = onChangeFilters,
                    onClear = { onListEvent(RecipeListIntent.OnClearFilters) },
                )
            }
            loading && recipes.itemCount == 0 -> items(4, key = { "skeleton-$it" }, contentType = { "skeleton" }) {
                RecipeCardSkeleton(modifier = Modifier.fillMaxWidth())
            }
            else -> {
                items(
                    count = recipes.itemCount,
                    key = { index -> recipes.peek(index)?.id ?: "placeholder-$index" },
                    contentType = { "recipe" },
                ) { index ->
                    val item = recipes[index] ?: return@items
                    RecipeCard(
                        item,
                        onClick = { onRecipeSelected(item.id) },
                        onFavoriteClick = { onListEvent(RecipeListIntent.OnFavoriteToggled(item.id, it)) },
                        sharedTransitionScope = sharedTransitionScope,
                        madeLabel = if (sortByMade) FilterText.madeAgo(item.lastMade, now) else null,
                        modifier = Modifier.fillMaxWidth().animateItem(),
                    )
                }
                if (recipes.loadState.append is LoadState.Loading) {
                    fullWidth("append") { RecipeCardSkeleton(modifier = Modifier.fillMaxWidth()) }
                }
            }
        }
    }
}

/** The cookbook's messages and the things it asks the screen to do (open a link, copy one). */
@Composable
internal fun CollectCookbookEffects(
    viewModel: CookbookViewModel,
    snackbar: SnackbarHostState,
    onDeleted: (DeletedCookbook) -> Unit,
    onOpenCookbook: (String) -> Unit,
    onFiltersSaved: () -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    LaunchedEffect(viewModel) {
        val effects = this
        viewModel.sideEffectFlow.collect { effect ->
            effects.launch {
                when (effect) {
                    CookbookSideEffect.DetailsSaved -> snackbar.showSnackbar("Saved.")
                    CookbookSideEffect.FiltersSaved -> {
                        onFiltersSaved()
                        snackbar.showSnackbar("Filters saved.")
                    }
                    CookbookSideEffect.SaveFailed ->
                        snackbar.showSnackbar("Couldn’t save. Check your connection and try again.")
                    is CookbookSideEffect.Deleted -> onDeleted(DeletedCookbook(effect.id, effect.name))
                    is CookbookSideEffect.Copied -> {
                        val result = snackbar.showSnackbar(
                            "“${effect.name}” copied to your cookbooks. Your copy is yours to change.",
                            actionLabel = "Open",
                        )
                        if (result == SnackbarResult.ActionPerformed) onOpenCookbook(effect.id)
                    }
                    CookbookSideEffect.CopyFailed ->
                        snackbar.showSnackbar("Couldn’t copy the cookbook. Check your connection and try again.")
                    // No browser to open it in is nothing to report, on any platform.
                    is CookbookSideEffect.OpenUrl -> {
                        val _ = runCatching { uriHandler.openUri(effect.url) }
                    }
                    is CookbookSideEffect.CopyLink -> {
                        clipboard.setClipEntry(plainTextClipEntry(effect.url))
                        snackbar.showSnackbar("Link copied.")
                    }
                    CookbookSideEffect.MealieUnreachable ->
                        snackbar.showSnackbar("Couldn’t reach your server. Try again when you’re back online.")
                }
            }
        }
    }
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

/** What the cookbook shows, in words; a cookbook built in Mealie says so instead. */
internal fun cookbookSummary(cookbook: Cookbook, listState: RecipeListState): String =
    CookbookText.summary(cookbook, listState)

@Composable
private fun CookbookHeader(cookbook: Cookbook, listState: RecipeListState) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(bottom = 12.dp)) {
        if (!cookbook.isMine) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.tertiaryContainer)
                    .padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(16.dp))
                Text(
                    "From ${cookbook.householdName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
        Text(cookbook.name, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        if (cookbook.description.isNotBlank()) {
            Text(cookbook.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                Icons.Rounded.FilterAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp).padding(top = 1.dp),
            )
            Text(
                cookbookSummary(cookbook, listState),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Sort, then chips that narrow the cookbook for this user only; Mealie ANDs them with its filter. */
@Composable
private fun NarrowChips(
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onOpenSort: () -> Unit,
    onOpenFilters: () -> Unit,
) {
    val filters = state.filters
    val quick = filters.readyIn == ReadyIn.Within30
    // Filters beyond the two chips, so the Filters chip shows when it holds something.
    val others = filters.activeCount - (if (filters.favoritesOnly) 1 else 0) - (if (quick) 1 else 0)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
    ) {
        RailChip(
            label = FilterText.sortChip(state.query.sort),
            selected = false,
            onClick = onOpenSort,
            leadingIcon = Icons.Rounded.SwapVert,
            dropdown = true,
            toggles = false,
        )
        VerticalDivider(modifier = Modifier.height(24.dp))
        RailChip(
            label = "Favorites",
            selected = filters.favoritesOnly,
            leadingIcon = if (filters.favoritesOnly) Icons.Rounded.Check else Icons.Rounded.Favorite,
            onClick = { onEvent(RecipeListIntent.OnFiltersChanged(filters.copy(favoritesOnly = !filters.favoritesOnly))) },
        )
        RailChip(
            label = "30 min or less",
            selected = quick,
            leadingIcon = if (quick) Icons.Rounded.Check else Icons.Rounded.Timer,
            onClick = {
                onEvent(RecipeListIntent.OnFiltersChanged(filters.copy(readyIn = if (quick) ReadyIn.Any else ReadyIn.Within30)))
            },
        )
        RailChip(
            label = if (others > 0) "Filters · $others" else "Filters",
            selected = others > 0,
            leadingIcon = Icons.Rounded.Tune,
            onClick = onOpenFilters,
            toggles = false,
        )
    }
}

@Composable
private fun CountLine(text: String, narrowed: Boolean, onClear: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 4.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (narrowed) TextButton(onClick = onClear) { Text("Clear") }
    }
}

@Composable
internal fun OfflineNote() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(
            "You’re offline. These are the recipes from the last time you opened this cookbook.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun EmptyCookbook(
    base: Int,
    narrowed: Boolean,
    canChangeFilters: Boolean,
    onChangeFilters: () -> Unit,
    onClear: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
        }
        Text(
            if (base > 0) "None of these match" else "Nothing here yet",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            if (base > 0) "This cookbook has ${recipeCount(base)}, but none fit the chips you picked."
            else "No recipes match this cookbook right now. Ones that do will show up here on their own.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (canChangeFilters) {
            FilledTonalButton(onClick = onChangeFilters) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                Box(Modifier.size(6.dp))
                Text("Change filters")
            }
        }
        if (narrowed) FilledTonalButton(onClick = onClear) { Text("Clear") }
    }
}
