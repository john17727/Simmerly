package dev.juanrincon.simmerly.recipes.presentation.list.filters

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.asString
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerGroup
import dev.juanrincon.simmerly.recipes.domain.query.RecipeShortcut
import dev.juanrincon.simmerly.recipes.domain.query.get
import dev.juanrincon.simmerly.recipes.domain.query.isOn
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListState
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.common_back
import simmerly.shared.generated.resources.common_cancel
import simmerly.shared.generated.resources.common_clear_all
import simmerly.shared.generated.resources.common_save
import simmerly.shared.generated.resources.filters_close_filters
import simmerly.shared.generated.resources.filters_edit_all_shortcuts
import simmerly.shared.generated.resources.filters_pin_so_it_always_stays
import simmerly.shared.generated.resources.filters_remove_from_shortcuts
import simmerly.shared.generated.resources.filters_save_as_a_cookbook
import simmerly.shared.generated.resources.filters_shortcut_options
import simmerly.shared.generated.resources.filters_sort_by
import simmerly.shared.generated.resources.filters_unpin

/**
 * The filter rail for the foldable and desktop library. It wraps onto a second line instead of
 * scrolling, so every chip shows. Sort and the shortcut menus are anchored to their chip, and a
 * shortcut's menu also opens on right-click.
 */
@Composable
internal fun WideFilterRail(
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onToggleFilters: () -> Unit,
    onOpenPicker: (OrganizerGroup) -> Unit,
    onEditShortcuts: () -> Unit,
    onIngredientsOffline: () -> Unit,
    chipHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val filters = state.filters
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(Modifier.align(Alignment.CenterVertically)) {
            FiltersButton(count = filters.activeCount, onClick = onToggleFilters)
        }
        Box(Modifier.align(Alignment.CenterVertically)) {
            var open by remember { mutableStateOf(false) }
            RailChip(
                label = FilterText.sortChip(state.query.sort).asString(),
                selected = open,
                leadingIcon = Icons.Rounded.SwapVert,
                dropdown = true,
                toggles = false,
                chipHeight = chipHeight,
                onClick = { open = true },
            )
            SortMenu(expanded = open, state = state, onEvent = onEvent, onDismiss = { open = false })
        }
        VerticalDivider(modifier = Modifier.height(24.dp).align(Alignment.CenterVertically))
        state.shortcuts.shortcuts.forEach { shortcut ->
            Box(Modifier.align(Alignment.CenterVertically)) {
                var menu by remember(shortcut.key) { mutableStateOf(false) }
                val on = shortcut.isOn(filters)
                RailChip(
                    label = FilterText.shortcut(shortcut).asString(),
                    selected = on,
                    leadingIcon = if (on) Icons.Rounded.Check else shortcutIcon(shortcut.key),
                    highlighted = shortcut.isNew,
                    chipHeight = chipHeight,
                    onClick = { onEvent(RecipeListIntent.OnShortcutTapped(shortcut.key)) },
                    onLongClick = { menu = true },
                    longClickLabel = stringResource(Res.string.filters_shortcut_options),
                    onSecondaryClick = { menu = true },
                )
                ShortcutMenu(
                    expanded = menu,
                    shortcut = shortcut,
                    autoUpdate = state.shortcuts.autoUpdate,
                    onEvent = onEvent,
                    onEditAll = {
                        menu = false
                        onEditShortcuts()
                    },
                    onDismiss = { menu = false },
                )
            }
        }
        OrganizerGroup.entries.forEach { group ->
            val disabled = group == OrganizerGroup.Foods && state.offline
            RailChip(
                label = FilterText.groupChip(group, filters[group], state).asString(),
                selected = filters[group].isActive,
                leadingIcon = if (disabled) Icons.Rounded.CloudOff else groupIcon(group),
                dropdown = true,
                enabled = !disabled,
                chipHeight = chipHeight,
                onClick = { if (disabled) onIngredientsOffline() else onOpenPicker(group) },
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
    }
}

/** Sort as a menu under its chip: the same options as the phone's sheet. */
@Composable
private fun SortMenu(
    expanded: Boolean,
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Column(Modifier.width(340.dp)) {
            Text(
                stringResource(Res.string.filters_sort_by),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            SortOptions(
                state = state,
                onEvent = onEvent,
                onShuffle = {
                    onEvent(RecipeListIntent.OnShuffle)
                    onDismiss()
                },
                rowColor = Color.Transparent,
            )
        }
    }
}

/** A shortcut's menu, anchored to its chip: why it's there, then pin, remove, or edit them all. */
@Composable
private fun ShortcutMenu(
    expanded: Boolean,
    shortcut: RecipeShortcut,
    autoUpdate: Boolean,
    onEvent: (RecipeListIntent) -> Unit,
    onEditAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Column(Modifier.width(300.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(FilterText.shortcut(shortcut).asString(), style = MaterialTheme.typography.titleSmall)
            Text(
                FilterText.shortcutWhy(shortcut, autoUpdate).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenuItem(
            text = { Text(if (shortcut.pinned) stringResource(Res.string.filters_unpin) else stringResource(Res.string.filters_pin_so_it_always_stays)) },
            leadingIcon = { Icon(if (shortcut.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin, contentDescription = null) },
            onClick = {
                onEvent(RecipeListIntent.OnShortcutPinToggled(shortcut.key, fromMenu = true))
                onDismiss()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.filters_remove_from_shortcuts)) },
            leadingIcon = { Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null) },
            onClick = {
                onEvent(RecipeListIntent.OnShortcutRemoved(shortcut.key, fromMenu = true))
                onDismiss()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.filters_edit_all_shortcuts)) },
            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
            onClick = onEditAll,
        )
    }
}

/** Save as cookbook, as a centered dialog. */
@Composable
internal fun SaveCookbookDialog(state: RecipeListState, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.filters_save_as_a_cookbook)) },
        text = { SaveCookbookFields(state, name, onNameChange = { name = it }) },
        confirmButton = {
            Button(onClick = { onSave(name) }, enabled = name.isNotBlank() && !state.isSavingCookbook) { Text(stringResource(Res.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
    )
}

/**
 * The Filters sheet as a side pane. There's no Show button: the list beside it changes as each
 * filter is picked. [note] says what the filters apply to; [footer] holds Save while a cookbook's
 * own filters are being changed.
 */
@Composable
internal fun FiltersPane(
    title: String,
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onClose: () -> Unit,
    closeIsBack: Boolean,
    onOpenPicker: (OrganizerGroup) -> Unit,
    onOpenShortcuts: () -> Unit,
    onIngredientsOffline: () -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
    footer: (@Composable () -> Unit)? = null,
    recordUse: Boolean = true,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 4.dp)) {
            IconButton(onClick = onClose) {
                if (closeIsBack) Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.common_back))
                else Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.filters_close_filters))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (!state.filters.isEmpty) {
                TextButton(onClick = { onEvent(RecipeListIntent.OnClearFilters) }) { Text(stringResource(Res.string.common_clear_all)) }
            }
        }
        note?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            FiltersBody(state, onEvent, onOpenPicker, onOpenShortcuts, onIngredientsOffline, recordUse = recordUse)
        }
        footer?.let { Box(Modifier.fillMaxWidth().padding(12.dp)) { it() } }
    }
}
