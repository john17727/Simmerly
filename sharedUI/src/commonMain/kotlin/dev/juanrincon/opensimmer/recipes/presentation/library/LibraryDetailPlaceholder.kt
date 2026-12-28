package dev.juanrincon.opensimmer.recipes.presentation.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookCover
import dev.juanrincon.opensimmer.cookbooks.presentation.otherHouseholdNote
import dev.juanrincon.opensimmer.cookbooks.presentation.recipeCount
import dev.juanrincon.opensimmer.recipes.presentation.imports.DESKTOP_IMPORT
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.library_after_saving
import opensimmer.shared.generated.resources.library_built_in_mealie_with_an_or
import opensimmer.shared.generated.resources.library_change_filters
import opensimmer.shared.generated.resources.library_cookbook
import opensimmer.shared.generated.resources.library_copy_public_link
import opensimmer.shared.generated.resources.library_counting
import opensimmer.shared.generated.resources.library_edit_details
import opensimmer.shared.generated.resources.library_edit_filters_in_mealie
import opensimmer.shared.generated.resources.library_fewer_recipes_than_now
import opensimmer.shared.generated.resources.library_make_a_copy
import opensimmer.shared.generated.resources.library_more_recipes_than_now
import opensimmer.shared.generated.resources.library_now
import opensimmer.shared.generated.resources.library_open_a_recipe_on_the_left
import opensimmer.shared.generated.resources.library_open_one_from_the_list_to
import opensimmer.shared.generated.resources.library_or_drop_a_link_photos_or
import opensimmer.shared.generated.resources.library_pick_a_recipe_from_your_shelf
import opensimmer.shared.generated.resources.library_preview
import opensimmer.shared.generated.resources.library_public
import opensimmer.shared.generated.resources.library_the_list_beside_this_shows_the
import opensimmer.shared.generated.resources.library_the_same_number_of_recipes_as
import opensimmer.shared.generated.resources.library_what_changes_in
import opensimmer.shared.generated.resources.library_youre_offline_changing_a_cookbook_needs

/**
 * The desktop detail pane while no recipe is open: the open cookbook's cover with its main actions,
 * Now vs After saving while its filters change, or a prompt to pick a recipe.
 */
@Composable
fun LibraryDetailPlaceholder(library: RecipeLibraryState, modifier: Modifier = Modifier) {
    val preview = library.preview
    val cover = library.cover
    when {
        preview != null -> PreviewPane(preview, modifier)
        cover != null -> CoverPane(cover, library.onCoverAction, modifier)
        else -> PickRecipe(modifier)
    }
}

@Composable
private fun PickRecipe(modifier: Modifier) {
    Box(modifier.padding(40.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 360.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(96.dp),
            )
            Text(stringResource(Res.string.library_pick_a_recipe_from_your_shelf), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(
                if (DESKTOP_IMPORT) stringResource(Res.string.library_or_drop_a_link_photos_or)
                else stringResource(Res.string.library_open_one_from_the_list_to),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CoverPane(cover: LibraryCover, onAction: (CoverAction) -> Unit, modifier: Modifier) {
    val cookbook = cover.cookbook
    val colors = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.verticalScroll(rememberScrollState()).padding(start = 56.dp, end = 56.dp, top = 72.dp, bottom = 40.dp),
    ) {
        CookbookCover(cookbook, modifier = Modifier.size(200.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 520.dp)) {
            val meta = listOf(
                stringResource(Res.string.library_cookbook),
                recipeCount(cover.count),
                if (cookbook.isMine) "" else cookbook.householdName,
                if (cookbook.public) stringResource(Res.string.library_public) else "",
            ).filter { it.isNotEmpty() }.joinToString(" · ")
            Text(meta.uppercase(), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(cookbook.name, style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
            if (cookbook.description.isNotBlank()) {
                Text(cookbook.description, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.FilterAlt, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Text(cover.summary, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        val note = when {
            !cookbook.isMine -> otherHouseholdNote(cookbook)
            cover.offline -> stringResource(Res.string.library_youre_offline_changing_a_cookbook_needs)
            cookbook.isAdvanced -> stringResource(Res.string.library_built_in_mealie_with_an_or)
            else -> null
        }
        note?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (cookbook.isMine) colors.onSurfaceVariant else colors.onTertiaryContainer,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(if (cookbook.isMine) colors.surfaceContainer else colors.tertiaryContainer)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        val online = !cover.offline
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 560.dp)) {
            if (cookbook.isMine) {
                if (cookbook.isAdvanced) {
                    CoverButton(stringResource(Res.string.library_edit_filters_in_mealie), Icons.AutoMirrored.Rounded.OpenInNew, online, primary = true) { onAction(CoverAction.EditInMealie) }
                } else {
                    CoverButton(stringResource(Res.string.library_change_filters), Icons.Rounded.Tune, online, primary = true) { onAction(CoverAction.ChangeFilters) }
                }
                CoverButton(stringResource(Res.string.library_edit_details), Icons.Rounded.Edit, online) { onAction(CoverAction.EditDetails) }
            } else {
                CoverButton(stringResource(Res.string.library_make_a_copy), Icons.Rounded.ContentCopy, online, primary = true) { onAction(CoverAction.Copy) }
            }
            // The link is the server's address plus the cookbook's, so it stays on offline.
            if (cookbook.public) CoverButton(stringResource(Res.string.library_copy_public_link), Icons.Rounded.Link, enabled = true) { onAction(CoverAction.CopyLink) }
        }
        Text(stringResource(Res.string.library_open_a_recipe_on_the_left), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun CoverButton(label: String, icon: ImageVector, enabled: Boolean, primary: Boolean = false, onClick: () -> Unit) {
    val content: @Composable () -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
    if (primary) FilledTonalButton(onClick = onClick, enabled = enabled) { content() }
    else OutlinedButton(onClick = onClick, enabled = enabled) { content() }
}

@Composable
private fun PreviewPane(preview: LibraryPreview, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.verticalScroll(rememberScrollState()).padding(start = 56.dp, end = 56.dp, top = 72.dp, bottom = 40.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.widthIn(max = 520.dp)) {
            Text(stringResource(Res.string.library_preview), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(stringResource(Res.string.library_what_changes_in, preview.name), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
            Text(
                stringResource(Res.string.library_the_list_beside_this_shows_the),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
            CompareCard(stringResource(Res.string.library_now), preview.before, preview.beforeCount, colors.surfaceContainerLow, colors.onSurfaceVariant, Modifier.weight(1f))
            CompareCard(stringResource(Res.string.library_after_saving), preview.after, preview.afterCount, colors.primaryContainer.copy(alpha = 0.45f), colors.onPrimaryContainer, Modifier.weight(1f))
        }
        Text(
            delta(preview.beforeCount, preview.afterCount),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun CompareCard(
    label: String,
    summary: String,
    count: Int?,
    container: androidx.compose.ui.graphics.Color,
    labelColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.clip(MaterialTheme.shapes.large).background(container).padding(16.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = labelColor)
        Text(summary, style = MaterialTheme.typography.bodyMedium)
        Text(
            if (count == null) stringResource(Res.string.library_counting) else recipeCount(count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "3 more recipes than now", "2 fewer…", or "The same number of recipes as now." */
@Composable
private fun delta(before: Int?, after: Int?): String {
    if (before == null || after == null) return ""
    val diff = after - before
    return when {
        diff > 0 -> pluralStringResource(Res.plurals.library_more_recipes_than_now, diff, diff)
        diff < 0 -> pluralStringResource(Res.plurals.library_fewer_recipes_than_now, -diff, -diff)
        else -> stringResource(Res.string.library_the_same_number_of_recipes_as)
    }
}
