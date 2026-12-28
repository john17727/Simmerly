package dev.juanrincon.opensimmer.cookbooks.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookIntent
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookSideEffect
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookState
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import dev.juanrincon.opensimmer.recipes.presentation.list.RecipeListViewModel
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FilterSheetsHost
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FiltersBody
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.OpenFilterSheet
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.rememberFilterSheetState
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_clear_all
import opensimmer.shared.generated.resources.common_save
import opensimmer.shared.generated.resources.cookbooks_change_filters
import opensimmer.shared.generated.resources.cookbooks_close_without_saving
import opensimmer.shared.generated.resources.cookbooks_couldnt_save_check_your_connection_and
import opensimmer.shared.generated.resources.cookbooks_ingredient_filtering_needs_your_server_try

/**
 * Change filters: the Filters sheet's body on a cookbook's own filters, counting as they change.
 * Save sends them to the server, which refills the cookbook.
 */
@Composable
fun CookbookFiltersRoute(
    cookbookId: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CookbookViewModel = koinViewModel { parametersOf(cookbookId) },
    // Not scoped to the cookbook: the count is what the new filters would hold on their own.
    listViewModel: RecipeListViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val listState by listViewModel.stateFlow.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var started by rememberSaveable { mutableStateOf(false) }
    val cookbook = state.cookbook

    // Starts from the cookbook's filters, once; after that the edits are the user's.
    LaunchedEffect(cookbook?.filters) {
        val filters = cookbook?.filters ?: return@LaunchedEffect
        if (!started) {
            listViewModel.onEvent(RecipeListIntent.OnFiltersChanged(filters))
            started = true
        }
    }
    LaunchedEffect(state.loaded, cookbook) {
        if (state.loaded && (cookbook == null || cookbook.isAdvanced || !cookbook.isMine)) onClose()
    }
    LaunchedEffect(viewModel) {
        viewModel.sideEffectFlow.collect { effect ->
            when (effect) {
                CookbookSideEffect.FiltersSaved -> onClose()
                CookbookSideEffect.SaveFailed ->
                    snackbar.showSnackbar(getString(Res.string.cookbooks_couldnt_save_check_your_connection_and))
                else -> Unit
            }
        }
    }
    CookbookFiltersScreen(
        state = state,
        listState = listState,
        started = started,
        onEvent = viewModel::onEvent,
        onListEvent = listViewModel::onEvent,
        onIngredientsOffline = {
            scope.launch {
                snackbar.showSnackbar(getString(Res.string.cookbooks_ingredient_filtering_needs_your_server_try))
            }
        },
        onClose = onClose,
        snackbarHostState = snackbar,
        modifier = modifier,
    )
}

@Composable
internal fun CookbookFiltersScreen(
    state: CookbookState,
    listState: RecipeListState,
    /** Whether [listState] holds the cookbook's filters yet; until then there's nothing to edit. */
    started: Boolean,
    onEvent: (CookbookIntent) -> Unit,
    onListEvent: (RecipeListIntent) -> Unit,
    onIngredientsOffline: () -> Unit,
    onClose: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val sheets = rememberFilterSheetState()
    val cookbook = state.cookbook

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.cookbooks_change_filters)) },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.cookbooks_close_without_saving)) }
                },
                actions = {
                    if (!listState.filters.isEmpty) {
                        TextButton(onClick = { onListEvent(RecipeListIntent.OnClearFilters) }) { Text(stringResource(Res.string.common_clear_all)) }
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    if (cookbook != null) {
                        Text(
                            filterComparison(listState.resultCount, cookbook.name, cookbook.total),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    Button(
                        onClick = { onEvent(CookbookIntent.OnSaveFilters(listState.filters)) },
                        enabled = started && !listState.filters.isEmpty && listState.filters != cookbook?.filters && !state.isSaving,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(Res.string.common_save)) }
                }
            }
        },
        modifier = modifier,
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            if (started) {
                FiltersBody(
                    state = listState,
                    onEvent = onListEvent,
                    onOpenPicker = { sheets.open = OpenFilterSheet.Picker(it, fromFilters = false) },
                    onOpenShortcuts = { sheets.open = OpenFilterSheet.Shortcuts(fromFilters = false) },
                    onIngredientsOffline = onIngredientsOffline,
                    recordUse = false,
                )
            }
        }
    }
    FilterSheetsHost(sheets, listState, onListEvent, onIngredientsOffline = onIngredientsOffline, recordUse = false)
}

/** "12 recipes would be in Quick dinners (now 9)." */
@Composable
internal fun filterComparison(count: Int?, name: String, now: Int?): String =
    CookbookText.filterComparison(count, name, now).asString()

@Preview
@Composable
private fun CookbookFiltersPreview() = OpenSimmerTheme {
    CookbookFiltersScreen(
        state = CookbookState(cookbook = previewCookbook(), loaded = true),
        listState = RecipeListState(
            query = RecipeQuery(filters = RecipeFilters(favoritesOnly = true, readyIn = ReadyIn.Within30)),
            resultCount = 4,
        ),
        started = true,
        onEvent = {}, onListEvent = {}, onIngredientsOffline = {}, onClose = {},
        snackbarHostState = remember { SnackbarHostState() },
    )
}
