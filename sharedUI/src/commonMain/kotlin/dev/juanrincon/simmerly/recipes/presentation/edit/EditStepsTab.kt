package dev.juanrincon.simmerly.recipes.presentation.edit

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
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
import dev.juanrincon.simmerly.core.presentation.SimmerlyMarkdown
import dev.juanrincon.simmerly.recipes.edit.domain.EditIngredient
import dev.juanrincon.simmerly.recipes.edit.domain.EditStep
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditState
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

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
                Text("Steps", style = MaterialTheme.typography.titleLarge)
                Hint(
                    if (selectedIndex >= 0) "Step ${selectedIndex + 1} selected"
                    else "${if (desk) "Click" else "Tap"} tune on a step for its timer and ingredients"
                )
            }
        }
        item(key = "hint") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                Icon(Icons.Outlined.FormatBold, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                Hint(
                    "Steps support markdown, like **bold**, *italic*, lists and links. ${if (inline) "Use" else "Tap"} Preview to see " +
                        "how a step will look. A step title is optional and shows above the step on the recipe."
                )
            }
        }
        itemsIndexed(steps, key = { _, step -> step.key }) { index, step ->
            ReorderableItem(reorderState, key = step.key) { dragging ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (step.isSection) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                            TextField(
                                value = step.title,
                                onValueChange = { onEvent(RecipeEditIntent.StepTitleChanged(step.key, it)) },
                                placeholder = { Text("Section name") },
                                textStyle = MaterialTheme.typography.titleMedium,
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onEvent(RecipeEditIntent.StepSectionToggled(step.key)) }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove section heading")
                            }
                        }
                    }
                    val preview = step.key in previews
                    val selected = inline && step.key == selectedKey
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
                                    Icon(Icons.Default.DragIndicator, contentDescription = "Move step ${index + 1}", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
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
                                    Text(if (preview) "Write" else "Preview", Modifier.padding(start = 4.dp))
                                }
                                when {
                                    selected -> TextButton(onClick = { onSelect.invoke(null) }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text("Done", Modifier.padding(start = 4.dp))
                                    }
                                    inline -> IconButton(onClick = openOptions) {
                                        Icon(Icons.Outlined.Tune, contentDescription = "Step ${index + 1} timer and ingredients")
                                    }
                                    else -> IconButton(onClick = openOptions) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "Step ${index + 1} options")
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
                                        SimmerlyMarkdown(
                                            step.text.ifBlank { "_Nothing written yet._" },
                                            textStyle = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = step.summary,
                                    onValueChange = { onEvent(RecipeEditIntent.StepSummaryChanged(step.key, it)) },
                                    placeholder = { Text("Step title (optional)") },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = ImeAction.Next,
                                    ),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(end = 4.dp)
                                        .semantics { contentDescription = "Step ${index + 1} title, optional" },
                                )
                                OutlinedTextField(
                                    value = step.text,
                                    onValueChange = { onEvent(RecipeEditIntent.StepTextChanged(step.key, it)) },
                                    placeholder = { Text("What to do in this step") },
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                                )
                            }
                            if (selected) {
                                Hint("Tick ingredients on the left", Modifier.padding(start = 6.dp, top = 4.dp))
                                StepInlineOptions(step, index, steps.lastIndex, onEvent, onDone = { onSelect.invoke(null) })
                            } else {
                                StepLinks(
                                    step, ingredients,
                                    onEdit = { if (onSelect != null) onSelect(step.key) else onOpenSheet(EditSheet.StepLinks(step.key)) },
                                    editLabel = if (inline) "Edit ingredients" else "Edit",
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
                Text("Step", Modifier.padding(start = 6.dp))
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
        SheetRow(Icons.AutoMirrored.Outlined.Segment, if (step.isSection) "Remove section heading" else "Start a section here") {
            onEvent(RecipeEditIntent.StepSectionToggled(step.key))
        }
        SheetRow(Icons.Outlined.ArrowUpward, "Move up", enabled = index > 0) { onEvent(RecipeEditIntent.MoveStep(index, index - 1)) }
        SheetRow(Icons.Outlined.ArrowDownward, "Move down", enabled = index < lastIndex) { onEvent(RecipeEditIntent.MoveStep(index, index + 1)) }
        SheetRow(Icons.Outlined.Delete, "Delete step", destructive = true) {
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
private fun StepLinks(step: EditStep, ingredients: Map<String, EditIngredient.Item>, onEdit: () -> Unit, editLabel: String = "Edit") {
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
            Text(if (linked.isEmpty()) "Link ingredients" else editLabel, Modifier.padding(start = 4.dp))
        }
    }
}

/** An ingredient's name for chips and checklists: the food, or the typed line. */
internal fun EditIngredient.Item.shortLabel(): String =
    food?.name ?: raw.ifBlank { note }.ifBlank { "Ingredient" }

/** "5 min", "1 hr", "1 hr 30 min". */
internal fun timerText(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "$m min"
        m == 0 -> "$h hr"
        else -> "$h hr $m min"
    }
}
