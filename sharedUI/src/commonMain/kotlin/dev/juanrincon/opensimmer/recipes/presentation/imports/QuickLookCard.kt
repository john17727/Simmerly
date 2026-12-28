package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_delete
import opensimmer.shared.generated.resources.common_edit
import opensimmer.shared.generated.resources.import_check_that_the_amounts_and_steps
import opensimmer.shared.generated.resources.import_delete_it
import opensimmer.shared.generated.resources.import_delete_this_import
import opensimmer.shared.generated.resources.import_dismiss
import opensimmer.shared.generated.resources.import_imported_give_it_a_quick_look
import opensimmer.shared.generated.resources.import_keep_it
import opensimmer.shared.generated.resources.import_match_ingredients_to_foods
import opensimmer.shared.generated.resources.import_see_original
import opensimmer.shared.generated.resources.import_some_ingredients_are_plain_text_match
import opensimmer.shared.generated.resources.import_the_ingredients_are_plain_text_for
import opensimmer.shared.generated.resources.import_the_recipe_is_removed_from_your

/** What to do from [QuickLookCard]. [onMatch] and [onSeeOriginal] are null when there's nothing to match or open. */
internal class QuickLook(
    val onMatch: (() -> Unit)?,
    /** The server already matched part of the ingredients. */
    val someMatched: Boolean,
    val onSeeOriginal: (() -> Unit)?,
    val onEdit: () -> Unit,
    val onDelete: () -> Unit,
    val onDismiss: () -> Unit,
)

/** On a recipe that was just imported: servers misread pages, so it's worth a check. */
@Composable
internal fun QuickLookCard(quickLook: QuickLook, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val textButton = ButtonDefaults.textButtonColors(contentColor = scheme.onTertiaryContainer)
    Surface(
        color = scheme.tertiaryContainer,
        contentColor = scheme.onTertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.TaskAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(
                    stringResource(Res.string.import_imported_give_it_a_quick_look),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = quickLook.onDismiss) { Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.import_dismiss), modifier = Modifier.size(20.dp)) }
            }
            Text(
                when {
                    quickLook.onMatch == null -> stringResource(Res.string.import_check_that_the_amounts_and_steps)
                    quickLook.someMatched -> stringResource(Res.string.import_some_ingredients_are_plain_text_match)
                    else -> stringResource(Res.string.import_the_ingredients_are_plain_text_for)
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(end = 12.dp),
            )
            quickLook.onMatch?.let { onMatch ->
                Surface(
                    onClick = onMatch,
                    color = scheme.surface,
                    contentColor = scheme.onSurface,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.padding(top = 8.dp, end = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp).padding(start = 16.dp, end = 12.dp)) {
                        Text(
                            stringResource(Res.string.import_match_ingredients_to_foods),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Not in the error color, which wallpaper colors can make unreadable on this card.
                TextButton(onClick = quickLook.onDelete, colors = textButton) { Text(stringResource(Res.string.import_delete_it)) }
                Spacer(Modifier.weight(1f))
                quickLook.onSeeOriginal?.let { TextButton(onClick = it, colors = textButton) { Text(stringResource(Res.string.import_see_original)) } }
                TextButton(onClick = quickLook.onEdit, colors = textButton) { Text(stringResource(Res.string.common_edit)) }
            }
        }
    }
}

@Composable
internal fun DeleteImportDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.import_delete_this_import)) },
        text = { Text(stringResource(Res.string.import_the_recipe_is_removed_from_your)) },
        confirmButton = {
            TextButton(onClick = onConfirm, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(stringResource(Res.string.common_delete)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.import_keep_it)) } },
    )
}

@Preview
@Composable
private fun QuickLookCardPreview() = OpenSimmerTheme {
    QuickLookCard(QuickLook({}, someMatched = false, {}, {}, {}, {}), Modifier.padding(16.dp))
}
