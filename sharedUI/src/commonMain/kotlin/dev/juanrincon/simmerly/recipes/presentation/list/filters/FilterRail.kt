package dev.juanrincon.simmerly.recipes.presentation.list.filters

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.unit.Dp
import dev.juanrincon.simmerly.core.presentation.asString
import dev.juanrincon.simmerly.recipes.domain.query.OrganizerGroup
import dev.juanrincon.simmerly.recipes.domain.query.get
import dev.juanrincon.simmerly.recipes.domain.query.isOn
import dev.juanrincon.simmerly.recipes.presentation.list.orbit.RecipeListState
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.common_clear_all
import simmerly.shared.generated.resources.common_recipes
import simmerly.shared.generated.resources.common_save
import simmerly.shared.generated.resources.filters_all_filters
import simmerly.shared.generated.resources.filters_all_filters_on
import simmerly.shared.generated.resources.filters_counting
import simmerly.shared.generated.resources.filters_of_recipes
import simmerly.shared.generated.resources.filters_shortcut_options
import simmerly.shared.generated.resources.filters_state_off
import simmerly.shared.generated.resources.filters_state_on
import simmerly.shared.generated.resources.filters_unavailable_offline
import simmerly.shared.generated.resources.filters_youre_offline_filters_work_on_the

/**
 * The row under the title: the Filters button with its count, the Sort chip, the shortcuts, then
 * a chip per organizer group that opens its picker straight away.
 */
@Composable
internal fun FilterRail(
    state: RecipeListState,
    onOpenFilters: () -> Unit,
    onOpenSort: () -> Unit,
    onShortcutTapped: (key: String) -> Unit,
    onShortcutHeld: (key: String) -> Unit,
    onOpenPicker: (OrganizerGroup) -> Unit,
    onIngredientsOffline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filters = state.filters
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        FiltersButton(count = filters.activeCount, onClick = onOpenFilters)
        RailChip(
            label = FilterText.sortChip(state.query.sort).asString(),
            selected = false,
            leadingIcon = Icons.Rounded.SwapVert,
            dropdown = true,
            toggles = false,
            onClick = onOpenSort,
        )
        VerticalDivider(modifier = Modifier.height(24.dp))
        state.shortcuts.shortcuts.forEach { shortcut ->
            val on = shortcut.isOn(filters)
            RailChip(
                label = FilterText.shortcut(shortcut).asString(),
                selected = on,
                leadingIcon = if (on) Icons.Rounded.Check else shortcutIcon(shortcut.key),
                highlighted = shortcut.isNew,
                onClick = { onShortcutTapped(shortcut.key) },
                onLongClick = { onShortcutHeld(shortcut.key) },
                longClickLabel = stringResource(Res.string.filters_shortcut_options),
            )
        }
        OrganizerGroup.entries.forEach { group ->
            val disabled = group == OrganizerGroup.Foods && state.offline
            RailChip(
                label = FilterText.groupChip(group, filters[group], state).asString(),
                selected = filters[group].isActive,
                leadingIcon = if (disabled) Icons.Rounded.CloudOff else groupIcon(group),
                dropdown = true,
                enabled = !disabled,
                onClick = { if (disabled) onIngredientsOffline() else onOpenPicker(group) },
            )
        }
    }
}

@Composable
internal fun FiltersButton(count: Int, onClick: () -> Unit) {
    val label = if (count > 0) stringResource(Res.string.filters_all_filters_on, count) else stringResource(Res.string.filters_all_filters)
    BadgedBox(
        badge = { if (count > 0) Badge { Text("$count") } },
        modifier = Modifier.semantics { contentDescription = label },
    ) {
        if (count > 0) {
            FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        } else {
            OutlinedIconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/**
 * A 32dp filter chip that also takes a long press, which the stock chip can't: shortcuts open
 * their menu that way. [highlighted] is the ring on a shortcut that was just added.
 */
@Composable
internal fun RailChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    dropdown: Boolean = false,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    /** False for a chip that only opens something (Sort), so it isn't read as on or off. */
    toggles: Boolean = true,
    /** 32dp on phones; the foldable and desktop designs use 40dp and 36dp. */
    chipHeight: Dp = 32.dp,
    /** A right-click, which opens a shortcut's menu with a mouse. */
    onSecondaryClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val state = when {
        !enabled -> stringResource(Res.string.filters_unavailable_offline)
        !toggles -> null
        selected -> stringResource(Res.string.filters_state_on)
        else -> stringResource(Res.string.filters_state_off)
    }
    val container = if (selected) colors.secondaryContainer else colors.surface
    val content = when {
        !enabled -> colors.onSurface.copy(alpha = 0.38f)
        selected -> colors.onSecondaryContainer
        else -> colors.onSurfaceVariant
    }
    val border = when {
        highlighted -> BorderStroke(2.dp, colors.primary)
        selected -> null
        !enabled -> BorderStroke(1.dp, colors.outlineVariant)
        else -> BorderStroke(1.dp, colors.outline)
    }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = container,
        contentColor = content,
        border = border,
        modifier = modifier
            .height(chipHeight)
            .clip(MaterialTheme.shapes.small)
            .then(if (onSecondaryClick != null) Modifier.onSecondaryClick(onSecondaryClick) else Modifier)
            .combinedClickable(
                role = if (toggles) Role.Checkbox else Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = longClickLabel,
            )
            .semantics {
                if (state != null) stateDescription = state
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 8.dp, end = if (dropdown) 4.dp else 12.dp),
        ) {
            leadingIcon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(18.dp)) }
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            if (dropdown) Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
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

/** "N of M recipes" with Save and Clear all, while anything is filtered. */
@Composable
internal fun ResultLine(
    resultCount: Int?,
    libraryCount: Int?,
    onSave: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
    ) {
        val text = when {
            resultCount == null -> stringResource(Res.string.filters_counting)
            libraryCount == null -> pluralStringResource(Res.plurals.common_recipes, resultCount, resultCount)
            else -> stringResource(Res.string.filters_of_recipes, resultCount, libraryCount)
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (resultCount != null) FontWeight.Medium else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onSave) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.common_save))
        }
        TextButton(onClick = onClearAll) { Text(stringResource(Res.string.common_clear_all)) }
    }
}

@Composable
internal fun OfflineFiltersBanner(modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(
            Icons.Rounded.CloudOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            stringResource(Res.string.filters_youre_offline_filters_work_on_the),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The rail and the lines under it, as one block above the list. */
@Composable
internal fun FilterHeader(
    state: RecipeListState,
    onOpenFilters: () -> Unit,
    onOpenSort: () -> Unit,
    onShortcutTapped: (String) -> Unit,
    onShortcutHeld: (String) -> Unit,
    onOpenPicker: (OrganizerGroup) -> Unit,
    onIngredientsOffline: () -> Unit,
    onSave: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        if (state.offline) OfflineFiltersBanner()
        FilterRail(
            state = state,
            onOpenFilters = onOpenFilters,
            onOpenSort = onOpenSort,
            onShortcutTapped = onShortcutTapped,
            onShortcutHeld = onShortcutHeld,
            onOpenPicker = onOpenPicker,
            onIngredientsOffline = onIngredientsOffline,
        )
        if (!state.filters.isEmpty) {
            ResultLine(state.resultCount, state.libraryCount, onSave, onClearAll)
        } else {
            Box(Modifier.height(8.dp))
        }
    }
}
