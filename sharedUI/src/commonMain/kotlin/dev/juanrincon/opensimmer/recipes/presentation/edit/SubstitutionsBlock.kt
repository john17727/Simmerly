package dev.juanrincon.opensimmer.recipes.presentation.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.recipes.edit.domain.EditSubstitution
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_add
import opensimmer.shared.generated.resources.edit_add_a_substitution
import opensimmer.shared.generated.resources.edit_food_optional
import opensimmer.shared.generated.resources.edit_note
import opensimmer.shared.generated.resources.edit_remove_substitution
import opensimmer.shared.generated.resources.edit_substitutions

/**
 * What an ingredient may be replaced with, each a food, a note or both. Used while checking and
 * in the ingredient editor, which open their own food picker for [onPickFood].
 */
@Composable
internal fun SubstitutionsBlock(
    substitutions: List<EditSubstitution>,
    onAdd: () -> Unit,
    onPickFood: (index: Int) -> Unit,
    onNoteChange: (index: Int, note: String) -> Unit,
    onRemove: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Wraps a food field on wide layouts, to open its picker beside it. */
    foodAnchor: @Composable (index: Int, modifier: Modifier, field: @Composable () -> Unit) -> Unit =
        { _, fieldModifier, field -> Box(fieldModifier) { field() } },
) {
    val scheme = MaterialTheme.colorScheme
    val addDescription = stringResource(Res.string.edit_add_a_substitution)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Outlined.SwapHoriz, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(stringResource(Res.string.edit_substitutions), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = onAdd, modifier = Modifier.semantics { contentDescription = addDescription }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(Res.string.common_add), Modifier.padding(start = 6.dp))
            }
        }
        substitutions.forEachIndexed { index, substitution ->
            val food = @Composable {
                PickerField(stringResource(Res.string.edit_food_optional), substitution.food?.name.orEmpty(), Modifier.fillMaxWidth()) { onPickFood(index) }
            }
            val note = @Composable { fieldModifier: Modifier ->
                SyncedOutlinedTextField(
                    value = substitution.note,
                    onValueChange = { onNoteChange(index, it) },
                    label = { Text(stringResource(Res.string.edit_note)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                    singleLine = true,
                    modifier = fieldModifier,
                )
            }
            val delete = @Composable {
                IconButton(onClick = { onRemove(index) }, modifier = Modifier.padding(top = 8.dp)) {
                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(Res.string.edit_remove_substitution, index + 1), tint = scheme.onSurfaceVariant)
                }
            }
            if (LocalEditLayout.current.wide) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    foodAnchor(index, Modifier.weight(1f), food)
                    note(Modifier.weight(1f))
                    delete()
                }
            } else {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VerticalDivider(Modifier.fillMaxHeight(), thickness = 2.dp, color = scheme.outlineVariant)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        food()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            note(Modifier.weight(1f))
                            delete()
                        }
                    }
                }
            }
        }
    }
}
