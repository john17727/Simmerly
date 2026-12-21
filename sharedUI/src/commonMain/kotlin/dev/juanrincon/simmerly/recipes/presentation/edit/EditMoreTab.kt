package dev.juanrincon.simmerly.recipes.presentation.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.recipes.edit.domain.Nutrient
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditState

@Composable
internal fun EditMoreTab(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    modifier: Modifier = Modifier,
    columns: Boolean = false,
) {
    if (columns) {
        // Foldable and desktop: nutrition on the left, three to a row; notes on the right.
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp), modifier = modifier.padding(horizontal = 24.dp)) {
            BoxWithConstraints(Modifier.weight(1.3f).fillMaxHeight()) {
                // Three to a row as drawn, when each field still fits its label.
                val perRow = if (maxWidth >= 560.dp) 3 else 2
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 20.dp)) {
                    NutritionSection(state, onEvent, perRow)
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
            ) {
                NotesSection(state, onEvent)
                Hint("Sharing, comments and locking are in recipe settings, the gear on the recipe.")
            }
        }
    } else {
        Column(
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 24.dp),
        ) {
            NutritionSection(state, onEvent, perRow = 2)
            NotesSection(state, onEvent)
            Hint("Sharing, comments and locking are in recipe settings, the gear on the recipe.")
        }
    }
}

@Composable
private fun NutritionSection(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit, perRow: Int) {
    EditSection(
        "Nutrition per serving",
        "Optional. Shows on the recipe when Show nutrition is on in recipe settings.",
    ) {
        Nutrient.entries.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { nutrient ->
                    OutlinedTextField(
                        value = state.draft.nutrition[nutrient].orEmpty(),
                        onValueChange = { onEvent(RecipeEditIntent.NutrientChanged(nutrient, it)) },
                        label = { Text(nutrient.label) },
                        placeholder = { Text("–") },
                        suffix = { Text(nutrient.unit) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun NotesSection(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit) {
    EditSection(
        "Notes",
        "Tips, swaps and make-ahead advice. They show under the steps, and markdown works here too.",
    ) {
        state.draft.notes.forEach { note ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = note.title,
                            onValueChange = { onEvent(RecipeEditIntent.NoteTitleChanged(note.key, it)) },
                            label = { Text("Title") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onEvent(RecipeEditIntent.DeleteNote(note.key)) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete note")
                        }
                    }
                    OutlinedTextField(
                        value = note.text,
                        onValueChange = { onEvent(RecipeEditIntent.NoteTextChanged(note.key, it)) },
                        label = { Text("Note") },
                        minLines = 3,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        FilledTonalButton(onClick = { onEvent(RecipeEditIntent.AddNote) }) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Text("Note", Modifier.padding(start = 6.dp))
        }
    }
}

private val Nutrient.label: String
    get() = when (this) {
        Nutrient.Calories -> "Calories"
        Nutrient.Protein -> "Protein"
        Nutrient.Carbohydrates -> "Carbohydrates"
        Nutrient.Fat -> "Fat"
        Nutrient.SaturatedFat -> "Saturated fat"
        Nutrient.UnsaturatedFat -> "Unsaturated fat"
        Nutrient.TransFat -> "Trans fat"
        Nutrient.Fiber -> "Fiber"
        Nutrient.Sugar -> "Sugar"
        Nutrient.Sodium -> "Sodium"
        Nutrient.Cholesterol -> "Cholesterol"
    }
