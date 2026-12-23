package dev.juanrincon.simmerly.recipes.presentation.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.BackHandler
import dev.juanrincon.simmerly.core.presentation.ErrorMessage
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditError
import dev.juanrincon.simmerly.recipes.edit.presentation.RecipeEditViewModel
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.EditMessage
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ParseMode
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditSideEffect
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditState
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

/** The editor's four parts, as tabs on a phone. */
internal enum class EditTab(val label: String) { Details("Details"), Ingredients("Ingredients"), Steps("Steps"), More("More") }

/**
 * The recipe editor. Nothing reaches the server until Save; the draft is kept on the device as
 * it changes, so closing the app loses nothing. Closing with changes asks first.
 */
@Composable
fun RecipeEditScreen(
    recipeId: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** Opens on the ingredients and matches the plain text ones to foods, as its button would. */
    startMatching: Boolean = false,
    viewModel: RecipeEditViewModel = koinViewModel { parametersOf(recipeId) },
) {
    val state by viewModel.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    viewModel.collectSideEffect { effect ->
        when (effect) {
            is RecipeEditSideEffect.ShowMessage -> scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = effect.message.text(),
                    actionLabel = if (effect.message.undo) "Undo" else null,
                    duration = if (effect.message.undo) SnackbarDuration.Long else SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.onEvent(RecipeEditIntent.Undo)
            }
            RecipeEditSideEffect.Close -> onClose()
        }
    }
    val wide = rememberEditLayout().wide
    var matchPending by rememberSaveable { mutableStateOf(startMatching) }
    val ready = !state.isLoading && state.loadError == null
    LaunchedEffect(ready) {
        if (ready && matchPending) {
            matchPending = false
            if (state.draft.plainTextCount > 0) viewModel.onEvent(CheckIntent.ReadPlainText(openFirst = wide))
        }
    }
    RecipeEditContent(state, viewModel::onEvent, onClose, snackbarHostState, modifier, startOnIngredients = startMatching)
}

@Composable
internal fun RecipeEditContent(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    onClose: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    startOnIngredients: Boolean = false,
) {
    val layout = rememberEditLayout()
    var tab by rememberSaveable { mutableStateOf(if (startOnIngredients) EditTab.Ingredients else EditTab.Details) }
    var wideTab by rememberSaveable { mutableStateOf(if (startOnIngredients) WideEditTab.Cook else WideEditTab.Details) }
    var selectedStep by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<EditSheet?>(null) }
    // Kept while the pasted lines are checked, so Back returns to them.
    var pasteText by rememberSaveable { mutableStateOf("") }
    val editing = sheet == null && state.check == null

    // A clean close still clears any stored copy, so the next edit starts from the server.
    val requestClose = {
        if (state.isDirty) confirmDiscard = true else onEvent(RecipeEditIntent.Discard)
    }
    BackHandler(enabled = editing, onBack = requestClose)
    // On the wide layouts back first closes an open step, then the editor.
    BackHandler(enabled = editing && layout.wide && selectedStep != null) { selectedStep = null }

    if (confirmDiscard) DiscardDialog(
        onKeepEditing = { confirmDiscard = false },
        onDiscard = {
            confirmDiscard = false
            onEvent(RecipeEditIntent.Discard)
        },
    )
    state.conflict?.let { conflict ->
        ConflictDialog(
            savedAt = conflict.savedAt,
            onSaveAnyway = { onEvent(RecipeEditIntent.SaveAnyway) },
            onDiscardMine = { onEvent(RecipeEditIntent.DiscardForLatest) },
            onKeepEditing = { onEvent(RecipeEditIntent.DismissConflict) },
        )
    }
    // A failed name check sends the cook to the field that needs it. The desktop always shows it.
    if (state.nameMissing && tab != EditTab.Details && sheet == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { tab = EditTab.Details }
    }
    if (state.nameMissing && wideTab != WideEditTab.Details && layout == EditLayout.Fold && sheet == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { wideTab = WideEditTab.Details }
    }

    CompositionLocalProvider(LocalEditLayout provides layout) {
        Box(Modifier.fillMaxSize()) {
            // Checking covers the editor, so a screen reader shouldn't find it underneath.
            Box(if (state.check != null) Modifier.clearAndSetSemantics {} else Modifier) {
                if (layout.wide) {
                    WideEditScaffold(
                        state, onEvent, requestClose, snackbarHostState, layout,
                        tab = wideTab, onTab = { wideTab = it },
                        selectedStep = selectedStep, onSelectStep = { selectedStep = it },
                        onOpenSheet = { sheet = it },
                        modifier = modifier,
                    )
                } else {
                    PhoneEditScaffold(state, onEvent, requestClose, onClose, snackbarHostState, tab, { tab = it }, { sheet = it }, modifier)
                }
            }
            CheckIngredients(
                state, onEvent, snackbarHostState,
                onClose = { mode ->
                    onEvent(CheckIntent.Close)
                    if (mode == ParseMode.Paste) sheet = EditSheet.Paste
                },
                onDone = { pasteText = "" },
            )
        }
        EditSheets(state, onEvent, sheet, onSheetChange = { sheet = it }, pasteText, onPasteTextChange = { pasteText = it })
    }
}

@Composable
private fun PhoneEditScaffold(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    requestClose: () -> Unit,
    onClose: () -> Unit,
    snackbarHostState: SnackbarHostState,
    tab: EditTab,
    onTab: (EditTab) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    modifier: Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Edit recipe") },
                navigationIcon = {
                    IconButton(onClick = requestClose) { Icon(Icons.Default.Close, contentDescription = "Close") }
                },
                actions = {
                    Button(
                        onClick = { onEvent(RecipeEditIntent.Save) },
                        enabled = state.canSave,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Saving", Modifier.padding(start = 8.dp))
                        } else {
                            Text("Save")
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.loadError != null -> ErrorMessage(
                    message = when (state.loadError) {
                        RecipeEditError.Offline -> "This recipe isn't on this device yet. Connect to your server to edit it."
                        else -> "Couldn't open this recipe for editing."
                    },
                    onAction = onClose,
                    actionLabel = "Close",
                )
                else -> {
                    if (state.isOffline) OfflineBanner()
                    EditTabs(tab, state, onSelect = onTab)
                    Box(Modifier.weight(1f)) {
                        when (tab) {
                            EditTab.Details -> EditDetailsTab(state, onEvent, onOpenSheet)
                            EditTab.Ingredients -> EditIngredientsTab(state, onEvent, onOpenSheet)
                            EditTab.Steps -> EditStepsTab(state, onEvent, onOpenSheet)
                            EditTab.More -> EditMoreTab(state, onEvent)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The foldable and desktop editor, beside the rail. On desktop Esc closes and Ctrl+S (⌘S on a
 * Mac) saves.
 */
@Composable
private fun WideEditScaffold(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    requestClose: () -> Unit,
    snackbarHostState: SnackbarHostState,
    layout: EditLayout,
    tab: WideEditTab,
    onTab: (WideEditTab) -> Unit,
    selectedStep: String?,
    onSelectStep: (String?) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    modifier: Modifier,
) {
    val save = { if (state.canSave) onEvent(RecipeEditIntent.Save) }
    val shortcuts = if (layout == EditLayout.Desk) {
        Modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.S if (event.isCtrlPressed || event.isMetaPressed) -> { save(); true }
                Key.Escape -> { requestClose(); true }
                else -> false
            }
        }
    } else Modifier
    Scaffold(
        modifier = modifier.then(shortcuts),
        topBar = { WideEditTopBar(state, onClose = requestClose, onSave = save) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.loadError != null -> ErrorMessage(
                    message = when (state.loadError) {
                        RecipeEditError.Offline -> "This recipe isn't on this device yet. Connect to your server to edit it."
                        else -> "Couldn't open this recipe for editing."
                    },
                    onAction = requestClose,
                    actionLabel = "Close",
                )
                else -> {
                    if (state.isOffline) OfflineBanner(device = "device")
                    Box(Modifier.weight(1f)) {
                        if (layout == EditLayout.Desk) {
                            DeskEditBody(state, onEvent, onOpenSheet, tab, onTab, selectedStep, onSelectStep)
                        } else {
                            FoldEditBody(state, onEvent, onOpenSheet, tab, onTab, selectedStep, onSelectStep)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditTabs(selected: EditTab, state: RecipeEditState, onSelect: (EditTab) -> Unit) {
    PrimaryScrollableTabRow(selectedTabIndex = selected.ordinal, edgePadding = 8.dp) {
        EditTab.entries.forEach { tab ->
            val badge = when (tab) {
                EditTab.Details -> if (state.nameMissing) "!" else null
                EditTab.Ingredients -> state.draft.plainTextCount.takeIf { it > 0 }?.toString()
                else -> null
            }
            val badgeDescription = when (tab) {
                EditTab.Details -> "Needs attention"
                else -> "$badge plain text"
            }
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                text = {
                    if (badge == null) Text(tab.label)
                    else BadgedBox(badge = {
                        Badge(Modifier.semantics { contentDescription = badgeDescription }) { Text(badge) }
                    }) { Text(tab.label, Modifier.padding(end = 6.dp)) }
                },
            )
        }
    }
}

@Composable
private fun OfflineBanner(device: String = "phone") {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
                "You’re offline. Keep editing: your changes stay on this $device, and you can save when you’re back online.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun DiscardDialog(onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = { Text("Discard your changes?") },
        text = { Text("The recipe stays as it was before you started editing.") },
        confirmButton = {
            TextButton(onClick = onDiscard) { Text("Discard", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onKeepEditing) { Text("Keep editing") } },
    )
}

/** Mealie doesn't say who saved, only when, so the dialog names the time. */
@Composable
private fun ConflictDialog(
    savedAt: Instant?,
    onSaveAnyway: () -> Unit,
    onDiscardMine: () -> Unit,
    onKeepEditing: () -> Unit,
) {
    val whenSaved = savedAt?.let { " ${it.agoText()}" }.orEmpty()
    AlertDialog(
        onDismissRequest = onKeepEditing,
        icon = { Icon(Icons.Outlined.SyncProblem, contentDescription = null) },
        title = { Text("This recipe changed while you were editing") },
        text = {
            Text("Someone saved changes$whenSaved. Your server keeps one version, so saving yours replaces theirs.")
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onSaveAnyway) { Text("Save mine anyway") }
                TextButton(onClick = onDiscardMine) { Text("Discard mine and see theirs") }
                TextButton(onClick = onKeepEditing) { Text("Keep editing") }
            }
        },
    )
}

private fun Instant.agoText(now: Instant = Clock.System.now()): String {
    val minutes = (now - this).inWholeMinutes
    return when {
        minutes < 1 -> "just now"
        minutes == 1L -> "a minute ago"
        minutes < 60 -> "$minutes minutes ago"
        minutes < 120 -> "an hour ago"
        minutes < 24 * 60 -> "${minutes / 60} hours ago"
        else -> "${minutes / (24 * 60)} days ago"
    }
}

internal fun EditMessage.text(): String = when (this) {
    EditMessage.NameRequired -> "Add a name to save."
    EditMessage.Saved -> "Saved. Everyone in your household sees the changes."
    EditMessage.SavedWithoutAliases -> "Saved, but your server didn’t keep the new names for foods."
    EditMessage.Resumed -> "Picked up your unsaved changes."
    EditMessage.IngredientDeleted -> "Ingredient deleted."
    EditMessage.StepDeleted -> "Step deleted."
    EditMessage.PhotoRemoved -> "Photo will be removed when you save."
    EditMessage.PhotoReady -> "Photo ready. It uploads when you save."
    is EditMessage.IngredientsAdded -> "Added $count ${if (count == 1) "ingredient" else "ingredients"}."
    is EditMessage.IngredientsMatched -> "Matched $count ${if (count == 1) "ingredient" else "ingredients"} to foods."
    EditMessage.SaveFailed -> "Couldn’t save. Your changes are still here, so try again."
    EditMessage.SaveOffline -> "You’re offline. Your changes stay on this phone until you can save."
    EditMessage.Forbidden -> "This recipe’s household only lets its own members edit it."
    EditMessage.NeedsConnection -> "That needs your server. Try again when you’re back online."
    EditMessage.ReadFailed -> "Couldn’t read that again. Nothing changed."
}
