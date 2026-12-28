package dev.juanrincon.opensimmer.recipes.presentation.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Segment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.SyncedTextField
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.edit.domain.EditIngredient
import dev.juanrincon.opensimmer.recipes.edit.domain.amountText
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditState
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.edit_drag_the_handle_to_move
import opensimmer.shared.generated.resources.edit_ingredient
import opensimmer.shared.generated.resources.edit_match_to_foods
import opensimmer.shared.generated.resources.edit_move_ingredient
import opensimmer.shared.generated.resources.edit_move_section
import opensimmer.shared.generated.resources.edit_paste_a_list
import opensimmer.shared.generated.resources.edit_plain_text
import opensimmer.shared.generated.resources.edit_plain_text_ingredients
import opensimmer.shared.generated.resources.edit_remove_section
import opensimmer.shared.generated.resources.edit_section
import opensimmer.shared.generated.resources.edit_section_name
import opensimmer.shared.generated.resources.edit_tab_ingredients
import opensimmer.shared.generated.resources.edit_tap_an_ingredient_to_edit_it

@Composable
internal fun EditIngredientsTab(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    modifier: Modifier = Modifier,
    titled: Boolean = false,
) {
    // Moves show at once; the view model's copy catches up and replaces this one.
    var rows by remember(state.draft.ingredients) { mutableStateOf(state.draft.ingredients) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val fromIndex = rows.indexOfFirst { it.key == from.key }
        val toIndex = rows.indexOfFirst { it.key == to.key }
        if (fromIndex >= 0 && toIndex >= 0) {
            rows = rows.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
            onEvent(RecipeEditIntent.MoveIngredient(fromIndex, toIndex))
        }
    }
    val plain = state.draft.plainTextCount
    val wide = LocalEditLayout.current.wide
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 8.dp, end = 16.dp, top = 16.dp, bottom = 40.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        if (titled) item(key = "title") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)) {
                Text(stringResource(Res.string.edit_tab_ingredients), style = MaterialTheme.typography.titleLarge)
                Hint(stringResource(Res.string.edit_drag_the_handle_to_move))
            }
        }
        if (plain > 0) item(key = "plain-banner") {
            PlainTextBanner(
                count = plain,
                enabled = !state.isOffline,
                onMatch = { onEvent(CheckIntent.ReadPlainText(openFirst = wide)) },
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
            )
        }
        if (!titled) item(key = "hint") {
            Hint(stringResource(Res.string.edit_tap_an_ingredient_to_edit_it), Modifier.padding(start = 8.dp, bottom = 8.dp))
        }
        items(rows, key = { it.key }) { row ->
            ReorderableItem(reorderState, key = row.key) { dragging ->
                Surface(
                    color = if (dragging) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = if (dragging) 4.dp else 0.dp,
                ) {
                    when (row) {
                        is EditIngredient.Section -> SectionRow(row, onEvent)
                        is EditIngredient.Item -> IngredientRow(
                            item = row,
                            onClick = { onEvent(RecipeEditIntent.OpenIngredient(state.draft.ingredients.indexOfFirst { it.key == row.key })) },
                        )
                    }
                }
            }
        }
        item(key = "actions") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 8.dp, top = 16.dp),
            ) {
                FilledTonalButton(onClick = { onEvent(RecipeEditIntent.OpenIngredient(null)) }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(stringResource(Res.string.edit_ingredient), Modifier.padding(start = 6.dp))
                }
                OutlinedButton(onClick = { onEvent(RecipeEditIntent.AddSection) }) {
                    Icon(Icons.AutoMirrored.Outlined.Segment, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(stringResource(Res.string.edit_section), Modifier.padding(start = 6.dp))
                }
                OutlinedButton(onClick = { onOpenSheet(EditSheet.Paste) }, enabled = !state.isOffline) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(stringResource(Res.string.edit_paste_a_list), Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun PlainTextBanner(count: Int, enabled: Boolean, onMatch: () -> Unit, modifier: Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(12.dp), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.TextFields, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    pluralStringResource(Res.plurals.edit_plain_text_ingredients, count, count),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            TextButton(onClick = onMatch, enabled = enabled, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(Res.string.edit_match_to_foods, count))
            }
        }
    }
}

@Composable
private fun ReorderableCollectionItemScope.DragHandle(description: String) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(width = 32.dp, height = 48.dp).draggableHandle()) {
        Icon(
            Icons.Default.DragIndicator,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ReorderableCollectionItemScope.SectionRow(row: EditIngredient.Section, onEvent: (RecipeEditIntent) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        DragHandle(stringResource(Res.string.edit_move_section))
        SyncedTextField(
            value = row.title,
            onValueChange = { onEvent(RecipeEditIntent.SectionTitleChanged(row.key, it)) },
            placeholder = { Text(stringResource(Res.string.edit_section_name)) },
            textStyle = MaterialTheme.typography.titleMedium,
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onEvent(RecipeEditIntent.RemoveSection(row.key)) }) {
            Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.edit_remove_section))
        }
    }
}

@Composable
private fun ReorderableCollectionItemScope.IngredientRow(item: EditIngredient.Item, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Top) {
        DragHandle(stringResource(Res.string.edit_move_ingredient))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
                .padding(top = 12.dp, bottom = 12.dp, end = 4.dp),
        ) {
            Text(
                if (item.isPlainText) "" else item.amountText(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(96.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.label,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if ((item.food != null || item.linkedRecipe != null) && item.note.isNotBlank()) {
                    Text(item.note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                item.substitutionText?.let { Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
                if (item.isPlainText) {
                    Surface(color = scheme.tertiaryContainer, shape = RoundedCornerShape(4.dp)) {
                        Text(
                            stringResource(Res.string.edit_plain_text),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.outline, modifier = Modifier.size(20.dp))
        }
    }
}
