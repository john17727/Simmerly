package dev.juanrincon.simmerly.cookbooks.presentation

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
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.cookbooks.domain.Cookbook
import dev.juanrincon.simmerly.cookbooks.presentation.orbit.CookbooksIntent
import dev.juanrincon.simmerly.cookbooks.presentation.orbit.CookbooksSideEffect
import dev.juanrincon.simmerly.cookbooks.presentation.orbit.CookbooksState
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AllCookbooksScreen(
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
    DeletedCookbookSnackbar(deleted, snackbar, viewModel::onEvent, onDeletedShown)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to recipes")
                    }
                },
                actions = {
                    if (state.isReordering) {
                        Button(onClick = { viewModel.onEvent(CookbooksIntent.OnDoneReorder) }, modifier = Modifier.padding(end = 8.dp)) {
                            Text("Done")
                        }
                    } else if (state.mine.size > 1) {
                        TextButton(onClick = { viewModel.onEvent(CookbooksIntent.OnStartReorder) }) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                            Box(Modifier.width(6.dp))
                            Text("Reorder")
                        }
                    }
                },
            )
        },
        modifier = modifier,
    ) { padding ->
        AllCookbooksList(
            state = state,
            onEvent = viewModel::onEvent,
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
                "Cookbooks",
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp).semantics { heading() },
            )
            Text(
                if (state.isReordering) {
                    "Use the arrows to move them. The shelf on Recipes follows this order for everyone in your household."
                } else {
                    "Saved filters that fill themselves. New recipes that match show up on their own."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
        item(key = "mine-title") { SectionLabel("Your household") }
        if (state.mine.isEmpty() && state.loaded) {
            item(key = "mine-empty") {
                Text(
                    "None yet. Pick filters on Recipes, then tap Save to make one.",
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
                    Text("New cookbook")
                }
            }
            if (state.others.isNotEmpty()) {
                item(key = "others-title") { SectionLabel("Other households", Modifier.padding(top = 12.dp)) }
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
                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move ${cookbook.name} up")
            }
            IconButton(onClick = { onEvent(CookbooksIntent.OnMove(cookbook.id, 1)) }, enabled = index < count - 1) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move ${cookbook.name} down")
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
                    CookbooksSideEffect.OrderSaved -> "Order saved."
                    CookbooksSideEffect.OrderSaveFailed -> "Couldn’t save the order. Check your connection and try again."
                    CookbooksSideEffect.DeleteFailed -> "Couldn’t delete the cookbook. It’s back in your list."
                }
            )
        }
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
            val result = snackbar.showSnackbar("Deleted “${deleted.name}”.", actionLabel = "Undo")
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
