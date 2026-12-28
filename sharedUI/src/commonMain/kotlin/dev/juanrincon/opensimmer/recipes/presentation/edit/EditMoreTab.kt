package dev.juanrincon.opensimmer.recipes.presentation.edit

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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.recipes.edit.domain.Nutrient
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditState
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.edit_calories
import opensimmer.shared.generated.resources.edit_carbohydrates
import opensimmer.shared.generated.resources.edit_cholesterol
import opensimmer.shared.generated.resources.edit_delete_note
import opensimmer.shared.generated.resources.edit_fat
import opensimmer.shared.generated.resources.edit_fiber
import opensimmer.shared.generated.resources.edit_note
import opensimmer.shared.generated.resources.edit_notes
import opensimmer.shared.generated.resources.edit_nutrition_per_serving
import opensimmer.shared.generated.resources.edit_optional_shows_on_the_recipe_when
import opensimmer.shared.generated.resources.edit_protein
import opensimmer.shared.generated.resources.edit_saturated_fat
import opensimmer.shared.generated.resources.edit_sharing_comments_and_locking_are_in
import opensimmer.shared.generated.resources.edit_sodium
import opensimmer.shared.generated.resources.edit_sugar
import opensimmer.shared.generated.resources.edit_tips_swaps_and_make_ahead_advice
import opensimmer.shared.generated.resources.edit_title
import opensimmer.shared.generated.resources.edit_trans_fat
import opensimmer.shared.generated.resources.edit_unsaturated_fat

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
                Hint(stringResource(Res.string.edit_sharing_comments_and_locking_are_in))
            }
        }
    } else {
        Column(
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 24.dp),
        ) {
            NutritionSection(state, onEvent, perRow = 2)
            NotesSection(state, onEvent)
            Hint(stringResource(Res.string.edit_sharing_comments_and_locking_are_in))
        }
    }
}

@Composable
private fun NutritionSection(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit, perRow: Int) {
    EditSection(
        stringResource(Res.string.edit_nutrition_per_serving),
        stringResource(Res.string.edit_optional_shows_on_the_recipe_when),
    ) {
        Nutrient.entries.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { nutrient ->
                    SyncedOutlinedTextField(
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
        stringResource(Res.string.edit_notes),
        stringResource(Res.string.edit_tips_swaps_and_make_ahead_advice),
    ) {
        state.draft.notes.forEach { note ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SyncedOutlinedTextField(
                            value = note.title,
                            onValueChange = { onEvent(RecipeEditIntent.NoteTitleChanged(note.key, it)) },
                            label = { Text(stringResource(Res.string.edit_title)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onEvent(RecipeEditIntent.DeleteNote(note.key)) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(Res.string.edit_delete_note))
                        }
                    }
                    SyncedOutlinedTextField(
                        value = note.text,
                        onValueChange = { onEvent(RecipeEditIntent.NoteTextChanged(note.key, it)) },
                        label = { Text(stringResource(Res.string.edit_note)) },
                        minLines = 3,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        FilledTonalButton(onClick = { onEvent(RecipeEditIntent.AddNote) }) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(stringResource(Res.string.edit_note), Modifier.padding(start = 6.dp))
        }
    }
}

private val Nutrient.label: String
    @Composable get() = when (this) {
        Nutrient.Calories -> stringResource(Res.string.edit_calories)
        Nutrient.Protein -> stringResource(Res.string.edit_protein)
        Nutrient.Carbohydrates -> stringResource(Res.string.edit_carbohydrates)
        Nutrient.Fat -> stringResource(Res.string.edit_fat)
        Nutrient.SaturatedFat -> stringResource(Res.string.edit_saturated_fat)
        Nutrient.UnsaturatedFat -> stringResource(Res.string.edit_unsaturated_fat)
        Nutrient.TransFat -> stringResource(Res.string.edit_trans_fat)
        Nutrient.Fiber -> stringResource(Res.string.edit_fiber)
        Nutrient.Sugar -> stringResource(Res.string.edit_sugar)
        Nutrient.Sodium -> stringResource(Res.string.edit_sodium)
        Nutrient.Cholesterol -> stringResource(Res.string.edit_cholesterol)
    }
