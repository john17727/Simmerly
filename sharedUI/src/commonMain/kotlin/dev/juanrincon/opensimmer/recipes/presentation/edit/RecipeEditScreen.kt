package dev.juanrincon.opensimmer.recipes.presentation.edit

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
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.ErrorMessage
import dev.juanrincon.opensimmer.recipes.edit.domain.RecipeEditError
import dev.juanrincon.opensimmer.recipes.edit.presentation.RecipeEditViewModel
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.EditMessage
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.ParseMode
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditSideEffect
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditState
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_close
import opensimmer.shared.generated.resources.common_save
import opensimmer.shared.generated.resources.common_undo
import opensimmer.shared.generated.resources.edit_a_minute_ago
import opensimmer.shared.generated.resources.edit_an_hour_ago
import opensimmer.shared.generated.resources.edit_conflict_body
import opensimmer.shared.generated.resources.edit_conflict_body_when
import opensimmer.shared.generated.resources.edit_couldnt_open_this_recipe_for_editing
import opensimmer.shared.generated.resources.edit_days_ago
import opensimmer.shared.generated.resources.edit_discard
import opensimmer.shared.generated.resources.edit_discard_mine_and_see_theirs
import opensimmer.shared.generated.resources.edit_discard_your_changes
import opensimmer.shared.generated.resources.edit_edit_recipe
import opensimmer.shared.generated.resources.edit_hours_ago
import opensimmer.shared.generated.resources.edit_just_now
import opensimmer.shared.generated.resources.edit_keep_editing
import opensimmer.shared.generated.resources.edit_message_forbidden
import opensimmer.shared.generated.resources.edit_message_ingredient_deleted
import opensimmer.shared.generated.resources.edit_message_ingredients_added
import opensimmer.shared.generated.resources.edit_message_ingredients_matched
import opensimmer.shared.generated.resources.edit_message_name_required
import opensimmer.shared.generated.resources.edit_message_needs_connection
import opensimmer.shared.generated.resources.edit_message_photo_ready
import opensimmer.shared.generated.resources.edit_message_photo_removed
import opensimmer.shared.generated.resources.edit_message_read_failed
import opensimmer.shared.generated.resources.edit_message_resumed
import opensimmer.shared.generated.resources.edit_message_save_failed
import opensimmer.shared.generated.resources.edit_message_save_offline
import opensimmer.shared.generated.resources.edit_message_saved
import opensimmer.shared.generated.resources.edit_message_saved_without_aliases
import opensimmer.shared.generated.resources.edit_message_step_deleted
import opensimmer.shared.generated.resources.edit_minutes_ago
import opensimmer.shared.generated.resources.edit_needs_attention
import opensimmer.shared.generated.resources.edit_offline_device
import opensimmer.shared.generated.resources.edit_offline_phone
import opensimmer.shared.generated.resources.edit_plain_text_count
import opensimmer.shared.generated.resources.edit_save_mine_anyway
import opensimmer.shared.generated.resources.edit_saving
import opensimmer.shared.generated.resources.edit_tab_details
import opensimmer.shared.generated.resources.edit_tab_ingredients
import opensimmer.shared.generated.resources.edit_tab_more
import opensimmer.shared.generated.resources.edit_tab_steps
import opensimmer.shared.generated.resources.edit_the_recipe_stays_as_it_was
import opensimmer.shared.generated.resources.edit_this_recipe_changed_while_you_were
import opensimmer.shared.generated.resources.edit_this_recipe_isnt_on_this_device

/** The editor's four parts, as tabs on a phone. */
internal enum class EditTab(val label: StringResource) {
    Details(Res.string.edit_tab_details),
    Ingredients(Res.string.edit_tab_ingredients),
    Steps(Res.string.edit_tab_steps),
    More(Res.string.edit_tab_more),
}

/**
 * The recipe editor. Nothing reaches the server until Save; the draft is kept on the device as
 * it changes, so closing the app loses nothing. Closing with changes asks first.
 */
@Composable
fun RecipeEditRoute(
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
                    actionLabel = if (effect.message.undo) getString(Res.string.common_undo) else null,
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
    RecipeEditScreen(state, viewModel::onEvent, onClose, snackbarHostState, modifier, startOnIngredients = startMatching)
}

@Composable
internal fun RecipeEditScreen(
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
                title = { Text(stringResource(Res.string.edit_edit_recipe)) },
                navigationIcon = {
                    IconButton(onClick = requestClose) { Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.common_close)) }
                },
                actions = {
                    Button(
                        onClick = { onEvent(RecipeEditIntent.Save) },
                        enabled = state.canSave,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(stringResource(Res.string.edit_saving), Modifier.padding(start = 8.dp))
                        } else {
                            Text(stringResource(Res.string.common_save))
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
                        RecipeEditError.Offline -> stringResource(Res.string.edit_this_recipe_isnt_on_this_device)
                        else -> stringResource(Res.string.edit_couldnt_open_this_recipe_for_editing)
                    },
                    onAction = onClose,
                    actionLabel = stringResource(Res.string.common_close),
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
                        RecipeEditError.Offline -> stringResource(Res.string.edit_this_recipe_isnt_on_this_device)
                        else -> stringResource(Res.string.edit_couldnt_open_this_recipe_for_editing)
                    },
                    onAction = requestClose,
                    actionLabel = stringResource(Res.string.common_close),
                )
                else -> {
                    if (state.isOffline) OfflineBanner(wide = true)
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
                EditTab.Details -> stringResource(Res.string.edit_needs_attention)
                else -> stringResource(Res.string.edit_plain_text_count, badge.orEmpty())
            }
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                text = {
                    if (badge == null) Text(stringResource(tab.label))
                    else BadgedBox(badge = {
                        Badge(Modifier.semantics { contentDescription = badgeDescription }) { Text(badge) }
                    }) { Text(stringResource(tab.label), Modifier.padding(end = 6.dp)) }
                },
            )
        }
    }
}

@Composable
private fun OfflineBanner(wide: Boolean = false) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
                if (wide) stringResource(Res.string.edit_offline_device)
                else stringResource(Res.string.edit_offline_phone),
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
        title = { Text(stringResource(Res.string.edit_discard_your_changes)) },
        text = { Text(stringResource(Res.string.edit_the_recipe_stays_as_it_was)) },
        confirmButton = {
            TextButton(onClick = onDiscard) { Text(stringResource(Res.string.edit_discard), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onKeepEditing) { Text(stringResource(Res.string.edit_keep_editing)) } },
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
    val whenSaved = savedAt?.agoText()
    AlertDialog(
        onDismissRequest = onKeepEditing,
        icon = { Icon(Icons.Outlined.SyncProblem, contentDescription = null) },
        title = { Text(stringResource(Res.string.edit_this_recipe_changed_while_you_were)) },
        text = {
            Text(
                if (whenSaved == null) stringResource(Res.string.edit_conflict_body)
                else stringResource(Res.string.edit_conflict_body_when, whenSaved)
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onSaveAnyway) { Text(stringResource(Res.string.edit_save_mine_anyway)) }
                TextButton(onClick = onDiscardMine) { Text(stringResource(Res.string.edit_discard_mine_and_see_theirs)) }
                TextButton(onClick = onKeepEditing) { Text(stringResource(Res.string.edit_keep_editing)) }
            }
        },
    )
}

@Composable
private fun Instant.agoText(now: Instant = Clock.System.now()): String {
    val minutes = (now - this).inWholeMinutes
    return when {
        minutes < 1 -> stringResource(Res.string.edit_just_now)
        minutes == 1L -> stringResource(Res.string.edit_a_minute_ago)
        minutes < 60 -> pluralStringResource(Res.plurals.edit_minutes_ago, minutes.toInt(), minutes.toInt())
        minutes < 120 -> stringResource(Res.string.edit_an_hour_ago)
        minutes < 24 * 60 -> pluralStringResource(Res.plurals.edit_hours_ago, (minutes / 60).toInt(), (minutes / 60).toInt())
        else -> pluralStringResource(Res.plurals.edit_days_ago, (minutes / (24 * 60)).toInt(), (minutes / (24 * 60)).toInt())
    }
}

internal suspend fun EditMessage.text(): String = when (this) {
    EditMessage.NameRequired -> getString(Res.string.edit_message_name_required)
    EditMessage.Saved -> getString(Res.string.edit_message_saved)
    EditMessage.SavedWithoutAliases -> getString(Res.string.edit_message_saved_without_aliases)
    EditMessage.Resumed -> getString(Res.string.edit_message_resumed)
    EditMessage.IngredientDeleted -> getString(Res.string.edit_message_ingredient_deleted)
    EditMessage.StepDeleted -> getString(Res.string.edit_message_step_deleted)
    EditMessage.PhotoRemoved -> getString(Res.string.edit_message_photo_removed)
    EditMessage.PhotoReady -> getString(Res.string.edit_message_photo_ready)
    is EditMessage.IngredientsAdded -> getPluralString(Res.plurals.edit_message_ingredients_added, count, count)
    is EditMessage.IngredientsMatched -> getPluralString(Res.plurals.edit_message_ingredients_matched, count, count)
    EditMessage.SaveFailed -> getString(Res.string.edit_message_save_failed)
    EditMessage.SaveOffline -> getString(Res.string.edit_message_save_offline)
    EditMessage.Forbidden -> getString(Res.string.edit_message_forbidden)
    EditMessage.NeedsConnection -> getString(Res.string.edit_message_needs_connection)
    EditMessage.ReadFailed -> getString(Res.string.edit_message_read_failed)
}
