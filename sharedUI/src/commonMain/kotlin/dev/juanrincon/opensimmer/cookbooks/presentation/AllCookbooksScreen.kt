package dev.juanrincon.opensimmer.cookbooks.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksIntent
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksSideEffect
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksState
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_done
import opensimmer.shared.generated.resources.common_undo
import opensimmer.shared.generated.resources.cookbooks_back_to_recipes
import opensimmer.shared.generated.resources.cookbooks_cookbooks
import opensimmer.shared.generated.resources.cookbooks_couldnt_delete_the_cookbook_its_back
import opensimmer.shared.generated.resources.cookbooks_couldnt_save_the_order_check_your
import opensimmer.shared.generated.resources.cookbooks_deleted
import opensimmer.shared.generated.resources.cookbooks_move_down
import opensimmer.shared.generated.resources.cookbooks_move_up
import opensimmer.shared.generated.resources.cookbooks_new_cookbook
import opensimmer.shared.generated.resources.cookbooks_none_yet_pick_filters_on_recipes
import opensimmer.shared.generated.resources.cookbooks_order_saved
import opensimmer.shared.generated.resources.cookbooks_other_households
import opensimmer.shared.generated.resources.cookbooks_reorder
import opensimmer.shared.generated.resources.cookbooks_saved_filters_that_fill_themselves_new
import opensimmer.shared.generated.resources.cookbooks_use_the_arrows_to_move_them
import opensimmer.shared.generated.resources.cookbooks_your_household

@Composable
fun AllCookbooksRoute(
    startReordering: Boolean,
    onOpenCookbook: (String) -> Unit,
    onNewCookbook: () -> Unit,
    onNavigateBack: () -> Unit,
    /** A cookbook just deleted from its own screen, waiting on this screen's Undo snackbar. */
    deleted: DeletedCookbook?,
    onDeletedShown: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CookbooksViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(startReordering) {
        if (startReordering) viewModel.onEvent(CookbooksIntent.OnStartReorder)
    }
    CollectCookbooksEffects(viewModel, snackbar)
    RefreshCookbooksOnResume(viewModel)
    DeletedCookbookSnackbar(deleted, snackbar, viewModel::onEvent, onDeletedShown)
    AllCookbooksScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onOpenCookbook = onOpenCookbook,
        onNewCookbook = onNewCookbook,
        onNavigateBack = onNavigateBack,
        snackbarHostState = snackbar,
        modifier = modifier,
    )
}

@Composable
internal fun AllCookbooksScreen(
    state: CookbooksState,
    onEvent: (CookbooksIntent) -> Unit,
    onOpenCookbook: (String) -> Unit,
    onNewCookbook: () -> Unit,
    onNavigateBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.cookbooks_back_to_recipes))
                    }
                },
                actions = {
                    if (state.isReordering) {
                        Button(onClick = { onEvent(CookbooksIntent.OnDoneReorder) }, modifier = Modifier.padding(end = 8.dp)) {
                            Text(stringResource(Res.string.common_done))
                        }
                    } else if (state.mine.size > 1) {
                        TextButton(onClick = { onEvent(CookbooksIntent.OnStartReorder) }) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                            Box(Modifier.width(6.dp))
                            Text(stringResource(Res.string.cookbooks_reorder))
                        }
                    }
                },
            )
        },
        modifier = modifier,
    ) { padding ->
        AllCookbooksList(
            state = state,
            onEvent = onEvent,
            onOpenCookbook = onOpenCookbook,
            onNewCookbook = onNewCookbook,
            contentPadding = padding,
        )
    }
}

@Composable
private fun AllCookbooksList(
    state: CookbooksState,
    onEvent: (CookbooksIntent) -> Unit,
    onOpenCookbook: (String) -> Unit,
    onNewCookbook: () -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        item(key = "title") {
            Text(
                stringResource(Res.string.cookbooks_cookbooks),
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp).semantics { heading() },
            )
            Text(
                if (state.isReordering) {
                    stringResource(Res.string.cookbooks_use_the_arrows_to_move_them)
                } else {
                    stringResource(Res.string.cookbooks_saved_filters_that_fill_themselves_new)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
        item(key = "mine-title") { SectionLabel(stringResource(Res.string.cookbooks_your_household)) }
        if (state.mine.isEmpty() && state.loaded) {
            item(key = "mine-empty") {
                Text(
                    stringResource(Res.string.cookbooks_none_yet_pick_filters_on_recipes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        items(state.mine, key = { it.id }) { cookbook ->
            val index = state.mine.indexOf(cookbook)
            if (state.isReordering) {
                ReorderRow(cookbook, index, state.mine.size, onEvent, Modifier.animateItem())
            } else {
                CookbookRow(cookbook, onClick = { onOpenCookbook(cookbook.id) }, modifier = Modifier.animateItem())
            }
        }
        if (!state.isReordering) {
            item(key = "new") {
                TextButton(onClick = onNewCookbook, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Box(Modifier.width(6.dp))
                    Text(stringResource(Res.string.cookbooks_new_cookbook))
                }
            }
            if (state.others.isNotEmpty()) {
                item(key = "others-title") { SectionLabel(stringResource(Res.string.cookbooks_other_households), Modifier.padding(top = 12.dp)) }
                items(state.others, key = { it.id }) { cookbook ->
                    CookbookRow(cookbook, onClick = { onOpenCookbook(cookbook.id) })
                }
            }
        }
        item(key = "bottom") { Box(Modifier.padding(bottom = 24.dp)) }
    }
}

@Composable
private fun ReorderRow(cookbook: Cookbook, index: Int, count: Int, onEvent: (CookbooksIntent) -> Unit, modifier: Modifier) {
    CookbookRow(
        cookbook = cookbook,
        onClick = null,
        modifier = modifier,
        leading = {
            Icon(
                Icons.Rounded.DragIndicator,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.width(40.dp).size(20.dp),
            )
        },
        trailing = {
            IconButton(onClick = { onEvent(CookbooksIntent.OnMove(cookbook.id, -1)) }, enabled = index > 0) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(Res.string.cookbooks_move_up, cookbook.name))
            }
            IconButton(onClick = { onEvent(CookbooksIntent.OnMove(cookbook.id, 1)) }, enabled = index < count - 1) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(Res.string.cookbooks_move_down, cookbook.name))
            }
        },
    )
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** Messages about the cookbook list: the order saved, or a delete the server refused. */
@Composable
internal fun CollectCookbooksEffects(viewModel: CookbooksViewModel, snackbar: SnackbarHostState) {
    LaunchedEffect(viewModel) {
        viewModel.sideEffectFlow.collect { effect ->
            snackbar.showSnackbar(
                when (effect) {
                    CookbooksSideEffect.OrderSaved -> getString(Res.string.cookbooks_order_saved)
                    CookbooksSideEffect.OrderSaveFailed -> getString(Res.string.cookbooks_couldnt_save_the_order_check_your)
                    CookbooksSideEffect.DeleteFailed -> getString(Res.string.cookbooks_couldnt_delete_the_cookbook_its_back)
                }
            )
        }
    }
}

/** Picks up cookbooks changed on other devices whenever the screen is looked at again. */
@Composable
internal fun RefreshCookbooksOnResume(viewModel: CookbooksViewModel) {
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(CookbooksIntent.OnResumed)
        onPauseOrDispose { }
    }
}

/** A cookbook deleted from its screen; the screen shown next offers Undo, then commits. */
data class DeletedCookbook(val id: String, val name: String)

/**
 * Shows "Deleted …" with Undo for [deleted]. Undo brings it back; anything else, including the
 * screen going away mid-snackbar, tells the server, so a delete is never left hanging.
 */
@Composable
internal fun DeletedCookbookSnackbar(
    deleted: DeletedCookbook?,
    snackbar: SnackbarHostState,
    onEvent: (CookbooksIntent) -> Unit,
    onShown: () -> Unit,
) {
    LaunchedEffect(deleted) {
        if (deleted == null) return@LaunchedEffect
        var undone = false
        try {
            val result = snackbar.showSnackbar(
                getString(Res.string.cookbooks_deleted, deleted.name),
                actionLabel = getString(Res.string.common_undo),
                // With an action the default is to stay until tapped, and the server would wait too.
                duration = SnackbarDuration.Long,
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                undone = true
                onEvent(CookbooksIntent.OnUndoDelete(deleted.id))
            }
        } finally {
            if (!undone) onEvent(CookbooksIntent.OnCommitDelete(deleted.id))
            // Cleared only now: clearing it earlier would cancel this effect.
            onShown()
        }
    }
}

@Preview
@Composable
private fun AllCookbooksPreview() = AllCookbooksPreview(previewCookbooks)

@Preview
@Composable
private fun AllCookbooksReorderPreview() = AllCookbooksPreview(previewCookbooks.copy(isReordering = true))

@Preview
@Composable
private fun AllCookbooksEmptyPreview() = AllCookbooksPreview(CookbooksState(loaded = true))

@Composable
private fun AllCookbooksPreview(state: CookbooksState) = OpenSimmerTheme {
    AllCookbooksScreen(
        state = state,
        onEvent = {}, onOpenCookbook = {}, onNewCookbook = {}, onNavigateBack = {},
        snackbarHostState = remember { SnackbarHostState() },
    )
}

private val previewCookbooks = CookbooksState(
    loaded = true,
    mine = listOf(previewCookbook(), previewCookbook(id = "2", name = "Sunday baking").copy(isNew = true)),
    others = listOf(previewCookbook(id = "3", name = "Grandma's favorites").copy(isMine = false)),
)

/** A cookbook for this package's previews. */
internal fun previewCookbook(id: String = "1", name: String = "Quick dinners") = Cookbook(
    id = id,
    slug = id,
    name = name,
    description = "On the table in half an hour",
    public = false,
    position = 0,
    householdId = "h",
    householdName = "Home",
    isMine = true,
    filters = RecipeFilters(favoritesOnly = true),
    total = 9,
    coverImages = emptyList(),
    isNew = false,
)
