package dev.juanrincon.opensimmer.recipes.presentation.list.filters

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.domain.query.FilterAtom
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcut
import dev.juanrincon.opensimmer.recipes.domain.query.atomsWithout
import dev.juanrincon.opensimmer.recipes.domain.query.isOn
import dev.juanrincon.opensimmer.recipes.domain.query.without
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_back
import opensimmer.shared.generated.resources.common_cancel
import opensimmer.shared.generated.resources.common_clear_all
import opensimmer.shared.generated.resources.common_save
import opensimmer.shared.generated.resources.filters_all_filters
import opensimmer.shared.generated.resources.filters_all_filters_on
import opensimmer.shared.generated.resources.filters_close_filters
import opensimmer.shared.generated.resources.filters_edit_all_shortcuts
import opensimmer.shared.generated.resources.filters_pin_so_it_always_stays
import opensimmer.shared.generated.resources.filters_remove
import opensimmer.shared.generated.resources.filters_remove_from_shortcuts
import opensimmer.shared.generated.resources.filters_save_as_a_cookbook
import opensimmer.shared.generated.resources.filters_shortcut_options
import opensimmer.shared.generated.resources.filters_sort_by
import opensimmer.shared.generated.resources.filters_state_off
import opensimmer.shared.generated.resources.filters_state_on
import opensimmer.shared.generated.resources.filters_unpin
import opensimmer.shared.generated.resources.library_save_as_cookbook

/** Opens and closes the Filters pane from beside search. Its badge counts the filters that are on. */
@Composable
internal fun WideFiltersButton(count: Int, open: Boolean, size: Dp, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val active = open || count > 0
    BadgedBox(
        // The button's own label says the count.
        badge = { if (count > 0) Badge(Modifier.clearAndSetSemantics {}) { Text("$count") } },
        modifier = modifier,
    ) {
        FilledIconButton(
            onClick = onToggle,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (active) colors.secondaryContainer else colors.surfaceContainerHigh,
                contentColor = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant,
            ),
            modifier = Modifier.size(size).semantics {
                if (open) collapse { onToggle(); true } else expand { onToggle(); true }
            },
        ) {
            Icon(
                Icons.Rounded.Tune,
                contentDescription = if (count > 0) stringResource(Res.string.filters_all_filters_on, count) else stringResource(Res.string.filters_all_filters),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** "5 of 14 recipes": [lead] is the part of [text] that stands out. */
internal data class ListCount(val text: String, val lead: String)

/**
 * What sits between search and the recipes on foldables and desktop: one line of shortcuts, Sort,
 * the count, and a chip for each filter that no shortcut shows. Adding filters happens in the
 * Filters pane.
 *
 * Shortcuts that don't fit on their line are left out, last ones first; one that's on then shows
 * among the removable chips instead, so no filter is ever on without a sign of it here.
 *
 * On desktop the count and Sort have their own line. On a foldable Sort ends the shortcuts' line
 * and [count] leads the removable chips.
 */
@Composable
internal fun WideFilterBar(
    state: RecipeListState,
    desktop: Boolean,
    count: ListCount?,
    /** Whether to list the filters that are on; not while a cookbook's own filters are being changed. */
    showActive: Boolean,
    onEvent: (RecipeListIntent) -> Unit,
    onEditShortcuts: () -> Unit,
    clearLabel: String,
    /** Save as cookbook, or null where that isn't offered. */
    onSave: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val height = if (desktop) 36.dp else 40.dp
    val gap = if (desktop) 6.dp else 8.dp
    val chipPadding = if (desktop) 12.dp else 14.dp
    val typography = MaterialTheme.typography
    val chipStyle = if (desktop) typography.labelLarge.copy(fontSize = 13.sp) else typography.labelLarge
    val sortStyle = typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)

    val shortcuts = state.shortcuts.shortcuts
    val labels = shortcuts.map { FilterText.shortcut(it).asString() }
    val sortLabel = FilterText.sortChip(state.query.sort).asString()
    val measurer = rememberTextMeasurer()

    // The bar is denser than a 48dp touch target: its controls are as tall as they look.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides height) {
        BoxWithConstraints(modifier.fillMaxWidth()) {
            val fitting = with(LocalDensity.current) {
                val sortWidth = if (desktop) 0 else {
                    measurer.measure(sortLabel, sortStyle, maxLines = 1).size.width + SortButtonExtra.roundToPx() + gap.roundToPx()
                }
                fittingCount(
                    widths = labels.map { measurer.measure(it, chipStyle, maxLines = 1).size.width + 2 * chipPadding.roundToPx() },
                    available = constraints.maxWidth - sortWidth,
                    gap = gap.roundToPx(),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (fitting > 0 || !desktop) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        shortcuts.take(fitting).forEachIndexed { index, shortcut ->
                            ShortcutChip(
                                shortcut = shortcut,
                                label = labels[index],
                                on = shortcut.isOn(state.filters),
                                autoUpdate = state.shortcuts.autoUpdate,
                                style = chipStyle,
                                height = height,
                                padding = chipPadding,
                                onEvent = onEvent,
                                onEditAll = onEditShortcuts,
                            )
                        }
                        if (!desktop) {
                            Spacer(Modifier.weight(1f))
                            SortButton(sortLabel, sortStyle, height, state, onEvent)
                        }
                    }
                }
                if (desktop) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CountText(count, Modifier.weight(1f).padding(start = 4.dp))
                        SortButton(sortLabel, sortStyle, height, state, onEvent)
                    }
                }
                val active = showActive && !state.filters.isEmpty
                if (active || (!desktop && count != null)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalArrangement = Arrangement.spacedBy(gap),
                        itemVerticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (!desktop) CountText(count, Modifier.padding(horizontal = 4.dp))
                        if (active) {
                            state.filters.atomsWithout(shortcuts.take(fitting)).forEach { atom ->
                                ActiveFilterChip(atom, state, if (desktop) 32.dp else 40.dp) {
                                    onEvent(RecipeListIntent.OnFiltersChanged(state.filters.without(atom)))
                                }
                            }
                            // Ends the last line, and only wraps as a whole.
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.weight(1f).wrapContentWidth(Alignment.End).width(IntrinsicSize.Max),
                            ) {
                                onSave?.let { BarAction(stringResource(Res.string.library_save_as_cookbook), height, it) }
                                BarAction(clearLabel, height) { onEvent(RecipeListIntent.OnClearFilters) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** How many of [widths], from the first, fit in [available] with [gap] between them. */
internal fun fittingCount(widths: List<Int>, available: Int, gap: Int): Int {
    var used = 0
    widths.forEachIndexed { index, width ->
        used += width + if (index == 0) 0 else gap
        if (used > available) return index
    }
    return widths.size
}

@Composable
private fun CountText(count: ListCount?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Text(
        buildAnnotatedString {
            val text = count?.text.orEmpty()
            append(text)
            val start = count?.lead?.takeIf { it.isNotEmpty() }?.let(text::indexOf) ?: -1
            if (start >= 0) {
                addStyle(SpanStyle(color = colors.onSurface, fontWeight = FontWeight.SemiBold), start, start + count!!.lead.length)
            }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurfaceVariant,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** A text-only shortcut. A long press or right-click opens its menu. */
@Composable
private fun ShortcutChip(
    shortcut: RecipeShortcut,
    label: String,
    on: Boolean,
    autoUpdate: Boolean,
    style: TextStyle,
    height: Dp,
    padding: Dp,
    onEvent: (RecipeListIntent) -> Unit,
    onEditAll: () -> Unit,
) = Box {
    val colors = MaterialTheme.colorScheme
    var menu by remember(shortcut.key) { mutableStateOf(false) }
    val stateText = stringResource(if (on) Res.string.filters_state_on else Res.string.filters_state_off)
    Surface(
        shape = CircleShape,
        color = if (on) colors.secondaryContainer else Color.Transparent,
        contentColor = if (on) colors.onSecondaryContainer else colors.onSurfaceVariant,
        border = when {
            shortcut.isNew -> BorderStroke(2.dp, colors.primary)
            on -> null
            else -> BorderStroke(1.dp, colors.outline)
        },
        modifier = Modifier
            .height(height)
            .clip(CircleShape)
            .onSecondaryClick { menu = true }
            .combinedClickable(
                role = Role.Checkbox,
                onClick = { onEvent(RecipeListIntent.OnShortcutTapped(shortcut.key)) },
                onLongClick = { menu = true },
                onLongClickLabel = stringResource(Res.string.filters_shortcut_options),
            )
            .semantics { stateDescription = stateText },
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = padding)) {
            Text(label, style = style, maxLines = 1)
        }
    }
    ShortcutMenu(
        expanded = menu,
        shortcut = shortcut,
        autoUpdate = autoUpdate,
        onEvent = onEvent,
        onEditAll = {
            menu = false
            onEditAll()
        },
        onDismiss = { menu = false },
    )
}

/** What [SortButton] adds to its label's width: 12dp before, 2dp and the 20dp arrow, 4dp after. */
private val SortButtonExtra = 38.dp

@Composable
private fun SortButton(
    label: String,
    style: TextStyle,
    height: Dp,
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
) = Box {
    var open by remember { mutableStateOf(false) }
    Surface(
        onClick = { open = true },
        shape = CircleShape,
        color = if (open) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.height(height).semantics { role = Role.DropdownList },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp),
        ) {
            Text(label, style = style, maxLines = 1)
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
    SortMenu(expanded = open, state = state, onEvent = onEvent, onDismiss = { open = false })
}

/** A filter that's on and that no shortcut shows. A tap takes it off; tags are green, as on recipes. */
@Composable
private fun ActiveFilterChip(atom: FilterAtom, names: FilterNames, height: Dp, onRemove: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tag = atom is FilterAtom.Organizer && atom.group == OrganizerGroup.Tags
    val content = if (tag) colors.onTertiaryContainer else colors.onSecondaryContainer
    val label = FilterText.atom(atom, names).asString()
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.filters_remove, label), modifier = Modifier.size(18.dp)) },
        colors = InputChipDefaults.inputChipColors(
            selectedContainerColor = if (tag) colors.tertiaryContainer else colors.secondaryContainer,
            selectedLabelColor = content,
            selectedTrailingIconColor = content,
        ),
        modifier = Modifier.height(height),
    )
}

@Composable
private fun BarAction(text: String, height: Dp, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.height(height)) {
        Text(text, maxLines = 1)
    }
}

/** Calls [onClick] on a right-click (a press with the secondary button), before a click can see it. */
private fun Modifier.onSecondaryClick(onClick: () -> Unit): Modifier = pointerInput(onClick) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                event.changes.forEach { it.consume() }
                onClick()
            }
        }
    }
}

/** Sort as a menu under its button: the same options as the phone's sheet. */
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
