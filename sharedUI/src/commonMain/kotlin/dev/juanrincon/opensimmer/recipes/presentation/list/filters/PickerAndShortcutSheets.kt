package dev.juanrincon.opensimmer.recipes.presentation.list.filters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcut
import dev.juanrincon.opensimmer.recipes.domain.query.ShortcutKeys
import dev.juanrincon.opensimmer.recipes.domain.query.get
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_cancel
import opensimmer.shared.generated.resources.common_clear
import opensimmer.shared.generated.resources.common_close
import opensimmer.shared.generated.resources.common_done
import opensimmer.shared.generated.resources.common_save
import opensimmer.shared.generated.resources.filters_add
import opensimmer.shared.generated.resources.filters_add_a_shortcut
import opensimmer.shared.generated.resources.filters_adds_a_filter_after_you_pick
import opensimmer.shared.generated.resources.filters_all_of_these
import opensimmer.shared.generated.resources.filters_any_of_these
import opensimmer.shared.generated.resources.filters_back_to_filters
import opensimmer.shared.generated.resources.filters_cookbook_preview
import opensimmer.shared.generated.resources.filters_couldnt_reach_your_server_try_again
import opensimmer.shared.generated.resources.filters_edit_all_shortcuts
import opensimmer.shared.generated.resources.filters_in_your_row_of
import opensimmer.shared.generated.resources.filters_it_fills_itself_new_recipes_that
import opensimmer.shared.generated.resources.filters_name
import opensimmer.shared.generated.resources.filters_no_match
import opensimmer.shared.generated.resources.filters_no_yet
import opensimmer.shared.generated.resources.filters_off_your_row_only_changes_when
import opensimmer.shared.generated.resources.filters_pin
import opensimmer.shared.generated.resources.filters_pin_so_it_always_stays
import opensimmer.shared.generated.resources.filters_remove
import opensimmer.shared.generated.resources.filters_remove_from_shortcuts
import opensimmer.shared.generated.resources.filters_reset_to_defaults
import opensimmer.shared.generated.resources.filters_save_as_a_cookbook
import opensimmer.shared.generated.resources.filters_search
import opensimmer.shared.generated.resources.filters_shortcuts
import opensimmer.shared.generated.resources.filters_shows
import opensimmer.shared.generated.resources.filters_the_chips_next_to_sort_opensimmer
import opensimmer.shared.generated.resources.filters_unpin
import opensimmer.shared.generated.resources.filters_update_shortcuts_on_their_own
import opensimmer.shared.generated.resources.filters_your_row_is_full_remove_one

@Composable
private fun BackOrClose(back: Boolean, onClick: () -> Unit, backLabel: String) {
    IconButton(onClick = onClick) {
        if (back) Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = backLabel)
        else Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.common_close))
    }
}

// region Picker

/**
 * A full-height list of one group's organizers to tick. Ingredients are searched on the server;
 * the rest come from this device. [fromFilters] puts a back arrow to the Filters sheet in place
 * of the close button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrganizerPickerSheet(
    group: OrganizerGroup,
    fromFilters: Boolean,
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onBack: () -> Unit,
    onDone: () -> Unit,
    recordUse: Boolean = true,
) {
    ModalBottomSheet(
        onDismissRequest = onBack,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxHeight(0.92f).navigationBarsPadding()) {
            OrganizerPickerBody(
                group = group,
                back = fromFilters,
                state = state,
                onEvent = onEvent,
                onBack = onBack,
                recordUse = recordUse,
                modifier = Modifier.weight(1f),
            )
            ShowRecipesButton(
                count = state.resultCount.takeIf { !state.filters.isEmpty } ?: state.libraryCount,
                onClick = onDone,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
    }
}

/**
 * The picker without its sheet: header, search, Any/All, and the rows. The foldable and desktop
 * library show it in their side pane, where the list beside it updates as rows are ticked.
 */
@Composable
internal fun OrganizerPickerBody(
    group: OrganizerGroup,
    back: Boolean,
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    /** Whether ticks count toward learning shortcuts; not while editing a cookbook. */
    recordUse: Boolean = true,
) {
    val isFoods = group == OrganizerGroup.Foods
    var localQuery by rememberSaveable(group) { mutableStateOf("") }
    val query = if (isFoods) state.foodSearch.query else localQuery
    LaunchedEffect(group) { if (isFoods) onEvent(RecipeListIntent.OnFoodSearchChanged("")) }

    val filter = state.filters[group]
    val rows: List<Organizer> = remember(group, state.organizers, state.foodSearch, state.foodNames, filter.ids, localQuery) {
        val selected = filter.ids.map { Organizer(it, state.organizer(group, it)) }.sortedBy { it.name.lowercase() }
        val candidates = if (isFoods) state.foodSearch.results
        else state.organizers[group].orEmpty().filter { localQuery.isBlank() || it.name.contains(localQuery.trim(), ignoreCase = true) }
        val matchingSelected = if (query.isBlank()) selected else selected.filter { it.name.contains(query.trim(), ignoreCase = true) }
        matchingSelected + candidates.filterNot { it.id in filter.ids }
    }

    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            BackOrClose(back = back, onClick = onBack, backLabel = stringResource(Res.string.filters_back_to_filters))
            Text(FilterText.groupTitle(group).asString(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (filter.isActive) TextButton(onClick = { onEvent(RecipeListIntent.OnGroupCleared(group)) }) { Text(stringResource(Res.string.common_clear)) }
        }
        SyncedOutlinedTextField(
            value = query,
            onValueChange = { if (isFoods) onEvent(RecipeListIntent.OnFoodSearchChanged(it)) else localQuery = it },
            placeholder = { Text(stringResource(Res.string.filters_search, FilterText.groupTitle(group).asString().lowercase())) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
        )
        FilterText.pickerHint(group)?.let {
            Text(
                it.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
            listOf(false, true).forEachIndexed { index, all ->
                SegmentedButton(
                    selected = filter.matchAll == all,
                    onClick = { onEvent(RecipeListIntent.OnMatchAllChanged(group, all)) },
                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                ) { Text(if (all) stringResource(Res.string.filters_all_of_these) else stringResource(Res.string.filters_any_of_these)) }
            }
        }
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 4.dp)) {
            if (isFoods && state.foodSearch.isLoading && rows.isEmpty()) {
                item { Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator() } }
            }
            items(rows, key = { it.id }) { organizer ->
                val on = organizer.id in filter.ids
                ListItem(
                    checked = on,
                    onCheckedChange = { onEvent(RecipeListIntent.OnOrganizerToggled(group, organizer, fromSheet = recordUse)) },
                    leadingContent = { Checkbox(checked = on, onCheckedChange = null) },
                    colors = ListItemDefaults.colors(containerColor = containerColor),
                ) {
                    Text(organizer.name)
                }
            }
            if (rows.isEmpty() && !(isFoods && state.foodSearch.isLoading)) {
                item {
                    val text = when {
                        isFoods && state.foodSearch.failed -> stringResource(Res.string.filters_couldnt_reach_your_server_try_again)
                        query.isNotBlank() -> stringResource(Res.string.filters_no_match, FilterText.groupTitle(group).asString().lowercase(), query.trim())
                        else -> stringResource(Res.string.filters_no_yet, FilterText.groupTitle(group).asString().lowercase())
                    }
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        }
    }
}

// endregion

// region Save as cookbook

@Composable
internal fun SaveCookbookSheet(state: RecipeListState, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    FilterSheet(
        onDismiss = onDismiss,
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SecondaryAction(stringResource(Res.string.common_cancel), onDismiss, Modifier.weight(1f))
                Button(
                    onClick = { onSave(name) },
                    enabled = name.isNotBlank() && !state.isSavingCookbook,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(Res.string.common_save)) }
            }
        },
    ) {
        SheetTitle(stringResource(Res.string.filters_save_as_a_cookbook))
        SaveCookbookFields(state, name, onNameChange = { name = it }, modifier = Modifier.padding(horizontal = 24.dp))
    }
}

/** The name field and what the new cookbook will show, for the sheet and the dialog alike. */
@Composable
internal fun SaveCookbookFields(
    state: RecipeListState,
    name: String,
    onNameChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            stringResource(Res.string.filters_it_fills_itself_new_recipes_that),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SyncedOutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(stringResource(Res.string.filters_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.filters_shows), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(FilterText.summary(state.filters, state).asString(), style = MaterialTheme.typography.bodyLarge)
            Text(
                pluralStringResource(Res.plurals.filters_cookbook_preview, state.resultCount ?: 0, state.resultCount?.toString() ?: "…"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// endregion

// region Shortcuts

/** Long-pressing a shortcut: why it's there, and pin, remove or edit them all. */
@Composable
internal fun ShortcutMenuSheet(
    shortcut: RecipeShortcut,
    autoUpdate: Boolean,
    onEvent: (RecipeListIntent) -> Unit,
    onEditAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    FilterSheet(onDismiss = onDismiss) {
        SheetTitle(FilterText.shortcut(shortcut).asString())
        Text(
            FilterText.shortcutWhy(shortcut, autoUpdate).asString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        MenuRow(if (shortcut.pinned) stringResource(Res.string.filters_unpin) else stringResource(Res.string.filters_pin_so_it_always_stays), if (shortcut.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin) {
            onEvent(RecipeListIntent.OnShortcutPinToggled(shortcut.key, fromMenu = true))
            onDismiss()
        }
        MenuRow(stringResource(Res.string.filters_remove_from_shortcuts), Icons.Rounded.RemoveCircleOutline) {
            onEvent(RecipeListIntent.OnShortcutRemoved(shortcut.key, fromMenu = true))
            onDismiss()
        }
        MenuRow(stringResource(Res.string.filters_edit_all_shortcuts), Icons.Rounded.Tune, onEditAll)
        Spacer(Modifier.size(8.dp))
    }
}

@Composable
private fun MenuRow(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Text(text)
    }
}

/** Shortcuts: the row in order, pin or remove each, add the built-in ones, and the auto switch. */
@Composable
internal fun ShortcutsSheet(
    state: RecipeListState,
    fromFilters: Boolean,
    onEvent: (RecipeListIntent) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    FilterSheet(
        onDismiss = onDismiss,
        footer = { ShortcutsFooter(onEvent, onDone = onDismiss) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            BackOrClose(back = fromFilters, onClick = onBack, backLabel = stringResource(Res.string.filters_back_to_filters))
            Text(stringResource(Res.string.filters_shortcuts), style = MaterialTheme.typography.titleLarge)
        }
        ShortcutsList(state, onEvent)
    }
}

/** Shortcuts without their sheet, for the library's side pane. */
@Composable
internal fun ShortcutsPane(
    state: RecipeListState,
    back: Boolean,
    onEvent: (RecipeListIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            BackOrClose(back = back, onClick = onBack, backLabel = stringResource(Res.string.filters_back_to_filters))
            Text(stringResource(Res.string.filters_shortcuts), style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ShortcutsList(state, onEvent, containerColor)
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            ShortcutsFooter(onEvent, onDone = onBack)
        }
    }
}

@Composable
private fun ShortcutsFooter(onEvent: (RecipeListIntent) -> Unit, onDone: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = { onEvent(RecipeListIntent.OnShortcutsReset) }) { Text(stringResource(Res.string.filters_reset_to_defaults)) }
        Spacer(Modifier.weight(1f))
        Button(onClick = onDone) { Text(stringResource(Res.string.common_done)) }
    }
}

@Composable
private fun ShortcutsList(
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    val settings = state.shortcuts
    Text(
        stringResource(Res.string.filters_the_chips_next_to_sort_opensimmer),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
    Text(
        stringResource(Res.string.filters_in_your_row_of, settings.shortcuts.size, ShortcutKeys.MAX),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
    settings.shortcuts.forEach { shortcut ->
        val label = FilterText.shortcut(shortcut).asString()
        ListItem(
            supportingContent = {
                Text(
                    FilterText.shortcutKind(shortcut).asString(),
                    color = if (shortcut.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            leadingContent = { Icon(shortcutIcon(shortcut.key), contentDescription = null) },
            trailingContent = {
                Row {
                    IconToggleButton(
                        checked = shortcut.pinned,
                        onCheckedChange = { onEvent(RecipeListIntent.OnShortcutPinToggled(shortcut.key, fromMenu = false)) },
                    ) {
                        Icon(
                            if (shortcut.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(Res.string.filters_pin, label),
                        )
                    }
                    IconButton(onClick = { onEvent(RecipeListIntent.OnShortcutRemoved(shortcut.key, fromMenu = false)) }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.filters_remove, label))
                    }
                }
            },
            colors = ListItemDefaults.colors(containerColor = containerColor),
        ) {
            Text(label)
        }
    }
    // Until OpenSimmer learns from use, the built-in shortcuts that aren't in the row can be added back.
    val missing = BUILT_IN.filter { key -> settings.shortcuts.none { it.key == key } }
    if (missing.isNotEmpty()) {
        Text(
            stringResource(Res.string.filters_add_a_shortcut),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
        )
        missing.forEach { key ->
            val shortcut = RecipeShortcut(key, pinned = true)
            val label = FilterText.shortcut(shortcut).asString()
            ListItem(
                leadingContent = { Icon(shortcutIcon(key), contentDescription = null) },
                trailingContent = {
                    IconButton(
                        onClick = { onEvent(RecipeListIntent.OnShortcutRestored(settings.shortcuts.size, shortcut)) },
                        enabled = !settings.isFull,
                    ) { Icon(Icons.Rounded.AddCircle, contentDescription = stringResource(Res.string.filters_add, label)) }
                },
                colors = ListItemDefaults.colors(containerColor = containerColor),
            ) {
                Text(label)
            }
        }
        if (settings.isFull) {
            Text(
                stringResource(Res.string.filters_your_row_is_full_remove_one),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .toggleable(value = settings.autoUpdate, role = Role.Switch) { onEvent(RecipeListIntent.OnAutoShortcutsToggled) }
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.filters_update_shortcuts_on_their_own), style = MaterialTheme.typography.bodyLarge)
            Text(
                if (settings.autoUpdate) stringResource(Res.string.filters_adds_a_filter_after_you_pick)
                else stringResource(Res.string.filters_off_your_row_only_changes_when),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = settings.autoUpdate, onCheckedChange = null)
    }
}

private val BUILT_IN = listOf(ShortcutKeys.FAVORITES, ShortcutKeys.QUICK, ShortcutKeys.NOT_LATELY, ShortcutKeys.TOP_RATED)

// endregion
