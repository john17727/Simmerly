package dev.juanrincon.opensimmer.recipes.presentation.list.filters

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.LoosenSuggestion
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_recipes
import opensimmer.shared.generated.resources.filters_clear_all_filters
import opensimmer.shared.generated.resources.filters_every_filter_narrows_the_list_loosen
import opensimmer.shared.generated.resources.filters_no_recipes_match

/** Which filter sheet is open. Pickers and Shortcuts remember whether to go back to Filters. */
sealed interface OpenFilterSheet {
    data object Sort : OpenFilterSheet
    data object Filters : OpenFilterSheet
    data class Picker(val group: OrganizerGroup, val fromFilters: Boolean) : OpenFilterSheet
    data object Save : OpenFilterSheet
    data class ShortcutMenu(val key: String) : OpenFilterSheet
    data class Shortcuts(val fromFilters: Boolean) : OpenFilterSheet
}

@Stable
class FilterSheetState {
    var open: OpenFilterSheet? by mutableStateOf(null)
}

@Composable
fun rememberFilterSheetState(): FilterSheetState = remember { FilterSheetState() }

/** Shows whichever sheet [sheets] has open, over the list. */
@Composable
internal fun FilterSheetsHost(
    sheets: FilterSheetState,
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    onIngredientsOffline: () -> Unit,
    /** False on Change filters: editing a cookbook doesn't teach the shortcut row. */
    recordUse: Boolean = true,
) {
    val close = { sheets.open = null }
    when (val open = sheets.open) {
        null -> Unit
        OpenFilterSheet.Sort -> SortSheet(state, onEvent, onDismiss = close)
        OpenFilterSheet.Filters -> FiltersSheet(
            state = state,
            onEvent = onEvent,
            onOpenPicker = { sheets.open = OpenFilterSheet.Picker(it, fromFilters = true) },
            onOpenShortcuts = { sheets.open = OpenFilterSheet.Shortcuts(fromFilters = true) },
            onIngredientsOffline = onIngredientsOffline,
            onDismiss = close,
            recordUse = recordUse,
        )
        is OpenFilterSheet.Picker -> OrganizerPickerSheet(
            group = open.group,
            fromFilters = open.fromFilters,
            state = state,
            onEvent = onEvent,
            onBack = { sheets.open = if (open.fromFilters) OpenFilterSheet.Filters else null },
            onDone = close,
            recordUse = recordUse,
        )
        OpenFilterSheet.Save -> SaveCookbookSheet(
            state = state,
            onSave = {
                onEvent(RecipeListIntent.OnSaveAsCookbook(it))
                close()
            },
            onDismiss = close,
        )
        is OpenFilterSheet.ShortcutMenu -> {
            val shortcut = state.shortcuts.shortcuts.firstOrNull { it.key == open.key }
            if (shortcut == null) close() else ShortcutMenuSheet(
                shortcut = shortcut,
                autoUpdate = state.shortcuts.autoUpdate,
                onEvent = onEvent,
                onEditAll = { sheets.open = OpenFilterSheet.Shortcuts(fromFilters = false) },
                onDismiss = close,
            )
        }
        is OpenFilterSheet.Shortcuts -> ShortcutsSheet(
            state = state,
            fromFilters = open.fromFilters,
            onEvent = onEvent,
            onBack = { sheets.open = if (open.fromFilters) OpenFilterSheet.Filters else null },
            onDismiss = close,
        )
    }
}

/** No recipes match: up to four filters to give up, each with what it brings back. */
@Composable
internal fun NoMatches(
    state: RecipeListState,
    onEvent: (RecipeListIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Icon(
            Icons.Rounded.SearchOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Text(stringResource(Res.string.filters_no_recipes_match), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(Res.string.filters_every_filter_narrows_the_list_loosen),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (state.suggestions.isNotEmpty()) {
            OutlinedCard(modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                state.suggestions.forEachIndexed { index, suggestion ->
                    if (index > 0) HorizontalDivider()
                    SuggestionRow(suggestion, state) { onEvent(RecipeListIntent.OnFiltersChanged(suggestion.filters)) }
                }
            }
        }
        SecondaryAction(stringResource(Res.string.filters_clear_all_filters), onClick = { onEvent(RecipeListIntent.OnClearFilters) })
    }
}

@Composable
private fun SuggestionRow(suggestion: LoosenSuggestion, state: RecipeListState, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Icon(atomIcon(suggestion.atom), contentDescription = null, modifier = Modifier.size(20.dp))
        Text(FilterText.loosen(suggestion.atom, state).asString(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            pluralStringResource(Res.plurals.common_recipes, suggestion.count, suggestion.count),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = if (suggestion.count > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
