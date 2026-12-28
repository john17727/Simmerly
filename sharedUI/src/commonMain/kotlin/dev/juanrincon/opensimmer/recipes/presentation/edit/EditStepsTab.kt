package dev.juanrincon.opensimmer.recipes.presentation.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.automirrored.outlined.Segment
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.OpenSimmerMarkdown
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.SyncedTextField
import dev.juanrincon.opensimmer.recipes.edit.domain.EditIngredient
import dev.juanrincon.opensimmer.recipes.edit.domain.EditStep
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditState
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_done
import opensimmer.shared.generated.resources.common_edit
import opensimmer.shared.generated.resources.common_minutes_short
import opensimmer.shared.generated.resources.edit_click_tune
import opensimmer.shared.generated.resources.edit_delete_step
import opensimmer.shared.generated.resources.edit_edit_ingredients
import opensimmer.shared.generated.resources.edit_hr
import opensimmer.shared.generated.resources.edit_hr_min
import opensimmer.shared.generated.resources.edit_ingredient
import opensimmer.shared.generated.resources.edit_link_ingredients
import opensimmer.shared.generated.resources.edit_move_down
import opensimmer.shared.generated.resources.edit_move_step
import opensimmer.shared.generated.resources.edit_move_up
import opensimmer.shared.generated.resources.edit_nothing_written_yet
import opensimmer.shared.generated.resources.edit_preview
import opensimmer.shared.generated.resources.edit_remove_section_heading
import opensimmer.shared.generated.resources.edit_section_name
import opensimmer.shared.generated.resources.edit_start_a_section_here
import opensimmer.shared.generated.resources.edit_step_options
import opensimmer.shared.generated.resources.edit_step_selected
import opensimmer.shared.generated.resources.edit_step_text
import opensimmer.shared.generated.resources.edit_step_timer_and_ingredients
import opensimmer.shared.generated.resources.edit_step_title_description
import opensimmer.shared.generated.resources.edit_step_title_optional
import opensimmer.shared.generated.resources.edit_steps_hint
import opensimmer.shared.generated.resources.edit_steps_hint_wide
import opensimmer.shared.generated.resources.edit_tab_steps
import opensimmer.shared.generated.resources.edit_tap_tune
import opensimmer.shared.generated.resources.edit_tick_ingredients_on_the_left
import opensimmer.shared.generated.resources.edit_what_to_do_in_this_step
import opensimmer.shared.generated.resources.edit_write

@Composable
internal fun EditStepsTab(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    modifier: Modifier = Modifier,
    selectedKey: String? = null,
    onSelect: ((String?) -> Unit)? = null,
) {
    // Beside the ingredients (foldable and desktop), tune opens a step in place instead of a sheet.
    val inline = onSelect != null
    val desk = LocalEditLayout.current == EditLayout.Desk
    var steps by remember(state.draft.steps) { mutableStateOf(state.draft.steps) }
    var previews by remember { mutableStateOf(emptySet<String>()) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val fromIndex = steps.indexOfFirst { it.key == from.key }
        val toIndex = steps.indexOfFirst { it.key == to.key }
        if (fromIndex >= 0 && toIndex >= 0) {
            steps = steps.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
            onEvent(RecipeEditIntent.MoveStep(fromIndex, toIndex))
        }
    }
    val ingredients = state.draft.items.associateBy { it.key }
    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 40.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        if (inline) item(key = "header") {
            val selectedIndex = steps.indexOfFirst { it.key == selectedKey }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.edit_tab_steps), style = MaterialTheme.typography.titleLarge)
                Hint(
                    if (selectedIndex >= 0) stringResource(Res.string.edit_step_selected, selectedIndex + 1)
                    else if (desk) stringResource(Res.string.edit_click_tune)
                    else stringResource(Res.string.edit_tap_tune)
                )
            }
        }
        item(key = "hint") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                Icon(Icons.Outlined.FormatBold, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                Hint(
                    if (inline) stringResource(Res.string.edit_steps_hint_wide)
                    else stringResource(Res.string.edit_steps_hint)
                )
            }
        }
        itemsIndexed(steps, key = { _, step -> step.key }) { index, step ->
            ReorderableItem(reorderState, key = step.key) { dragging ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (step.isSection) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                            SyncedTextField(
                                value = step.title,
                                onValueChange = { onEvent(RecipeEditIntent.StepTitleChanged(step.key, it)) },
                                placeholder = { Text(stringResource(Res.string.edit_section_name)) },
                                textStyle = MaterialTheme.typography.titleMedium,
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onEvent(RecipeEditIntent.StepSectionToggled(step.key)) }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.edit_remove_section_heading))
                            }
                        }
                    }
                    val preview = step.key in previews
                    val selected = inline && step.key == selectedKey
                    val titleDescription = stringResource(Res.string.edit_step_title_description, index + 1)
                    val openOptions = { if (onSelect != null) onSelect(step.key) else onOpenSheet(EditSheet.StepOptions(step.key)) }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = if (dragging) 4.dp else 0.dp,
                    ) {
                        Column(Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(32.dp, 44.dp).draggableHandle(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.DragIndicator, contentDescription = stringResource(Res.string.edit_move_step, index + 1), tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                                }
                                StepNumber(index + 1)
                                if (step.timerMinutes > 0) {
                                    Surface(
                                        onClick = openOptions,
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.padding(start = 4.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.height(32.dp).padding(start = 6.dp, end = 10.dp),
                                        ) {
                                            Icon(Icons.Outlined.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                            Text(timerText(step.timerMinutes), style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(
                                    onClick = { previews = if (preview) previews - step.key else previews + step.key },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                ) {
                                    Icon(if (preview) Icons.Outlined.Edit else Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(if (preview) stringResource(Res.string.edit_write) else stringResource(Res.string.edit_preview), Modifier.padding(start = 4.dp))
                                }
                                when {
                                    selected -> TextButton(onClick = { onSelect.invoke(null) }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text(stringResource(Res.string.common_done), Modifier.padding(start = 4.dp))
                                    }
                                    inline -> IconButton(onClick = openOptions) {
                                        Icon(Icons.Outlined.Tune, contentDescription = stringResource(Res.string.edit_step_timer_and_ingredients, index + 1))
                                    }
                                    else -> IconButton(onClick = openOptions) {
                                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.edit_step_options, index + 1))
                                    }
                                }
                            }
                            if (preview) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                                ) {
                                    if (step.summary.isNotBlank()) {
                                        Text(step.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    }
                                    if (step.text.isNotBlank() || step.summary.isBlank()) {
                                        OpenSimmerMarkdown(
                                            step.text.ifBlank { stringResource(Res.string.edit_nothing_written_yet) },
                                            textStyle = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            } else {
                                SyncedOutlinedTextField(
                                    value = step.summary,
                                    onValueChange = { onEvent(RecipeEditIntent.StepSummaryChanged(step.key, it)) },
                                    placeholder = { Text(stringResource(Res.string.edit_step_title_optional)) },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = ImeAction.Next,
                                    ),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(end = 4.dp)
                                        .semantics { contentDescription = titleDescription },
                                )
                                SyncedOutlinedTextField(
                                    value = step.text,
                                    onValueChange = { onEvent(RecipeEditIntent.StepTextChanged(step.key, it)) },
                                    placeholder = { Text(stringResource(Res.string.edit_what_to_do_in_this_step)) },
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                                )
                            }
                            if (selected) {
                                Hint(stringResource(Res.string.edit_tick_ingredients_on_the_left), Modifier.padding(start = 6.dp, top = 4.dp))
                                StepInlineOptions(step, index, steps.lastIndex, onEvent, onDone = { onSelect.invoke(null) })
                            } else {
                                StepLinks(
                                    step, ingredients,
                                    onEdit = { if (onSelect != null) onSelect(step.key) else onOpenSheet(EditSheet.StepLinks(step.key)) },
                                    editLabel = if (inline) stringResource(Res.string.edit_edit_ingredients) else stringResource(Res.string.common_edit),
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "add-step") {
            FilledTonalButton(onClick = { onEvent(RecipeEditIntent.AddStep) }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(Res.string.edit_step_text), Modifier.padding(start = 6.dp))
            }
        }
    }
}

/** What the phone's step sheet holds, opened inside the selected step's card. */
@Composable
private fun StepInlineOptions(step: EditStep, index: Int, lastIndex: Int, onEvent: (RecipeEditIntent) -> Unit, onDone: () -> Unit) {
    Column(Modifier.padding(top = 8.dp, end = 4.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        StepTimerChips(step, onEvent, Modifier.padding(horizontal = 6.dp, vertical = 12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SheetRow(Icons.AutoMirrored.Outlined.Segment, if (step.isSection) stringResource(Res.string.edit_remove_section_heading) else stringResource(Res.string.edit_start_a_section_here)) {
            onEvent(RecipeEditIntent.StepSectionToggled(step.key))
        }
        SheetRow(Icons.Outlined.ArrowUpward, stringResource(Res.string.edit_move_up), enabled = index > 0) { onEvent(RecipeEditIntent.MoveStep(index, index - 1)) }
        SheetRow(Icons.Outlined.ArrowDownward, stringResource(Res.string.edit_move_down), enabled = index < lastIndex) { onEvent(RecipeEditIntent.MoveStep(index, index + 1)) }
        SheetRow(Icons.Outlined.Delete, stringResource(Res.string.edit_delete_step), destructive = true) {
            onDone()
            onEvent(RecipeEditIntent.DeleteStep(step.key))
        }
    }
}

@Composable
internal fun StepNumber(n: Int) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape, modifier = Modifier.size(28.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                n.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun StepLinks(step: EditStep, ingredients: Map<String, EditIngredient.Item>, onEdit: () -> Unit, editLabel: String = stringResource(Res.string.common_edit)) {
    val linked = step.linkedKeys.mapNotNull { ingredients[it] }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 6.dp),
    ) {
        linked.forEach { item ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(8.dp)) {
                Text(
                    item.shortLabel(),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Icon(if (linked.isEmpty()) Icons.Outlined.Link else Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(if (linked.isEmpty()) stringResource(Res.string.edit_link_ingredients) else editLabel, Modifier.padding(start = 4.dp))
        }
    }
}

/** An ingredient's name for chips and checklists: the food, or the typed line. */
@Composable
internal fun EditIngredient.Item.shortLabel(): String =
    label.ifBlank { stringResource(Res.string.edit_ingredient) }

/** "5 min", "1 hr", "1 hr 30 min". */
@Composable
internal fun timerText(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> stringResource(Res.string.common_minutes_short, m)
        m == 0 -> stringResource(Res.string.edit_hr, h)
        else -> stringResource(Res.string.edit_hr_min, h, m)
    }
}
