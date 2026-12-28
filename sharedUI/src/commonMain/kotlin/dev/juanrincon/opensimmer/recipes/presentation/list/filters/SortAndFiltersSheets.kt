package dev.juanrincon.opensimmer.recipes.presentation.list.filters

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.domain.query.LastMadeFilter
import dev.juanrincon.opensimmer.recipes.domain.query.MinRating
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import dev.juanrincon.opensimmer.recipes.domain.query.get
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_add
import opensimmer.shared.generated.resources.common_clear_all
import opensimmer.shared.generated.resources.common_done
import opensimmer.shared.generated.resources.filters_a_new_order_every_time_you
import opensimmer.shared.generated.resources.filters_add
import opensimmer.shared.generated.resources.filters_added_by
import opensimmer.shared.generated.resources.filters_filters
import opensimmer.shared.generated.resources.filters_has_all_of_these
import opensimmer.shared.generated.resources.filters_has_any_of_these
import opensimmer.shared.generated.resources.filters_last_made
import opensimmer.shared.generated.resources.filters_needs_your_server_reconnect_to_filter
import opensimmer.shared.generated.resources.filters_none_yet
import opensimmer.shared.generated.resources.filters_only_my_favorites
import opensimmer.shared.generated.resources.filters_rating
import opensimmer.shared.generated.resources.filters_ready_in
import opensimmer.shared.generated.resources.filters_remove
import opensimmer.shared.generated.resources.filters_shortcuts
import opensimmer.shared.generated.resources.filters_shuffle
import opensimmer.shared.generated.resources.filters_sort_by

/** A sheet that opens fully, with a body that scrolls above a footer that stays put. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilterSheet(
    onDismiss: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                content = content,
            )
            footer?.let {
                Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) { it() }
            }
        }
    }
}

@Composable
internal fun SheetTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, bottom = 8.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing?.invoke()
    }
}

// region Sort

@Composable
internal fun SortSheet(state: RecipeListState, onEvent: (RecipeListIntent) -> Unit, onDismiss: () -> Unit) {
    FilterSheet(
        onDismiss = onDismiss,
        footer = { Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.common_done)) } },
    ) {
        SheetTitle(stringResource(Res.string.filters_sort_by))
        SortOptions(state, onEvent, onShuffle = {
            onEvent(RecipeListIntent.OnShuffle)
            onDismiss()
        })
    }
}

/** The seven sort options; the selected one shows its two directions, or Shuffle. */
@Composable
internal fun SortOptions(
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    rowColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    val sort = state.query.sort
    Column(modifier = modifier.selectableGroup().padding(horizontal = 12.dp)) {
        RecipeSortKey.entries.forEach { key ->
            val selected = key == sort.key
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f) else rowColor)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = selected, role = Role.RadioButton) { onEvent(RecipeListIntent.OnSortPicked(key)) }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                ) {
                    Icon(sortIcon(key), contentDescription = null, modifier = Modifier.size(24.dp))
                    Text(
                        FilterText.sortLabel(key).asString(),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) Icon(Icons.Rounded.Check, contentDescription = null)
                }
                if (selected) {
                    val directions = FilterText.sortDirections(key)
                    if (directions.isNotEmpty()) {
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.fillMaxWidth().padding(start = 52.dp, end = 12.dp, bottom = 12.dp),
                        ) {
                            directions.forEachIndexed { index, label ->
                                SegmentedButton(
                                    selected = sort.reversed == (index == 1),
                                    onClick = { onEvent(RecipeListIntent.OnSortDirectionPicked(reversed = index == 1)) },
                                    shape = SegmentedButtonDefaults.itemShape(index, directions.size),
                                ) { Text(label.asString()) }
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(start = 52.dp, end = 12.dp, bottom = 8.dp),
                        ) {
                            Text(
                                stringResource(Res.string.filters_a_new_order_every_time_you),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onShuffle) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(Res.string.filters_shuffle))
                            }
                        }
                    }
                }
            }
        }
    }
}

// endregion

// region Filters

@Composable
internal fun FiltersSheet(
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onOpenPicker: (OrganizerGroup) -> Unit,
    onOpenShortcuts: () -> Unit,
    onIngredientsOffline: () -> Unit,
    onDismiss: () -> Unit,
    recordUse: Boolean = true,
) {
    FilterSheet(
        onDismiss = onDismiss,
        footer = { ShowRecipesButton(state.resultCount.takeIf { !state.filters.isEmpty } ?: state.libraryCount, onDismiss) },
    ) {
        SheetTitle(stringResource(Res.string.filters_filters)) {
            if (!state.filters.isEmpty) {
                TextButton(onClick = { onEvent(RecipeListIntent.OnClearFilters) }) { Text(stringResource(Res.string.common_clear_all)) }
            }
        }
        FiltersBody(state, onEvent, onOpenPicker, onOpenShortcuts, onIngredientsOffline, recordUse = recordUse)
    }
}

@Composable
internal fun ShowRecipesButton(count: Int?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val none = count == 0
    Button(
        onClick = onClick,
        colors = if (none) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else ButtonDefaults.buttonColors(),
        modifier = modifier.fillMaxWidth(),
    ) { Text(FilterText.showRecipes(count).asString()) }
}

/**
 * Everything on the Filters sheet but its title and button. Changes apply as they're made, so the
 * list behind (or beside, on wider screens) is always up to date.
 */
@Composable
internal fun FiltersBody(
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onOpenPicker: (OrganizerGroup) -> Unit,
    onOpenShortcuts: () -> Unit,
    onIngredientsOffline: () -> Unit,
    modifier: Modifier = Modifier,
    /** Whether what's picked here counts toward learning shortcuts; not while editing a cookbook. */
    recordUse: Boolean = true,
) {
    val filters = state.filters
    fun set(transform: (RecipeFilters) -> RecipeFilters) =
        onEvent(RecipeListIntent.OnFiltersChanged(transform(filters), fromSheet = recordUse))

    Column(modifier = modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = filters.favoritesOnly, role = Role.Switch) { on -> set { it.copy(favoritesOnly = on) } }
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text(stringResource(Res.string.filters_only_my_favorites), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = filters.favoritesOnly, onCheckedChange = null)
        }

        ChoiceSection(stringResource(Res.string.filters_ready_in), ReadyIn.entries, filters.readyIn, FilterText::readyIn) { v -> set { it.copy(readyIn = v) } }
        ChoiceSection(stringResource(Res.string.filters_rating), MinRating.entries, filters.minRating, FilterText::rating) { v -> set { it.copy(minRating = v) } }
        ChoiceSection(stringResource(Res.string.filters_last_made), LastMadeFilter.entries, filters.lastMade, FilterText::lastMade) { v -> set { it.copy(lastMade = v) } }

        OrganizerGroup.entries.forEach { group ->
            val disabled = group == OrganizerGroup.Foods && state.offline
            OrganizerSection(
                group = group,
                state = state,
                disabled = disabled,
                onEvent = onEvent,
                onAdd = { if (disabled) onIngredientsOffline() else onOpenPicker(group) },
            )
        }

        if (state.members.size > 1) {
            SectionTitle(stringResource(Res.string.filters_added_by))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 24.dp),
            ) {
                state.members.forEach { person ->
                    val on = person.id in filters.addedBy
                    FilterChip(
                        selected = on,
                        onClick = { set { it.copy(addedBy = if (on) it.addedBy - person.id else it.addedBy + person.id) } },
                        label = { Text(person.name.substringBefore(' ')) },
                        leadingIcon = { Initials(person, on) },
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(top = 16.dp)
                .fillMaxWidth()
                .clickable(onClick = onOpenShortcuts)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Rounded.Bolt, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.filters_shortcuts), style = MaterialTheme.typography.bodyLarge)
                Text(
                    state.shortcuts.shortcuts.map { FilterText.shortcut(it).asString() }.joinToString().ifEmpty { stringResource(Res.string.filters_none_yet) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        modifier = modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
    )
}

@Composable
private fun <T> ChoiceSection(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> UiText,
    onPick: (T) -> Unit,
) {
    SectionTitle(title)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 24.dp).selectableGroup(),
    ) {
        options.forEach { option ->
            val on = option == selected
            FilterChip(
                selected = on,
                onClick = { onPick(option) },
                label = { Text(label(option).asString()) },
                leadingIcon = if (on) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else null,
                modifier = Modifier.semantics { role = Role.RadioButton },
            )
        }
    }
}

@Composable
private fun OrganizerSection(
    group: OrganizerGroup,
    state: RecipeListState,
    disabled: Boolean,
    onEvent: (RecipeListIntent) -> Unit,
    onAdd: () -> Unit,
) {
    val filter = state.filters[group]
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(end = 12.dp)) {
        SectionTitle(FilterText.groupTitle(group).asString(), Modifier.weight(1f))
        if (filter.ids.size > 1) {
            TextButton(onClick = { onEvent(RecipeListIntent.OnMatchAllChanged(group, !filter.matchAll)) }) {
                Text(if (filter.matchAll) stringResource(Res.string.filters_has_all_of_these) else stringResource(Res.string.filters_has_any_of_these))
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
    if (disabled) {
        Text(
            stringResource(Res.string.filters_needs_your_server_reconnect_to_filter),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 24.dp),
    ) {
        filter.ids.map { it to state.organizer(group, it) }.sortedBy { it.second }.forEach { [id, name] ->
            InputChip(
                selected = true,
                onClick = { onEvent(RecipeListIntent.OnOrganizerToggled(group, Organizer(id, name))) },
                label = { Text(name) },
                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.filters_remove, name), modifier = Modifier.size(18.dp)) },
            )
        }
        AssistChip(
            onClick = onAdd,
            enabled = !disabled,
            label = { Text(if (filter.isActive) stringResource(Res.string.common_add) else stringResource(Res.string.filters_add, FilterText.groupOne(group).asString())) },
            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
    }
}

@Composable
private fun Initials(person: Organizer, selected: Boolean) {
    val initials = person.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Text(
            initials,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

// endregion

/** Used by the no-matches state and the save sheet: an outlined secondary action. */
@Composable
internal fun SecondaryAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onClick, modifier = modifier) { Text(text) }
}
