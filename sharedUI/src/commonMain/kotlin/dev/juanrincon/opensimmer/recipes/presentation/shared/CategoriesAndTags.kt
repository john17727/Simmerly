package dev.juanrincon.opensimmer.recipes.presentation.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.ContextualFlowRow
import androidx.compose.foundation.layout.ContextualFlowRowOverflow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.recipes.domain.model.Category
import dev.juanrincon.opensimmer.recipes.domain.model.Tag
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.recipe_more_chips

/** Rows a chip group shows before collapsing the rest behind "+N more". */
private const val COLLAPSED_MAX_ROWS = 2

private val LABEL_COLUMN_WIDTH = 80.dp

/**
 * The expanded card's "Category" and "Tags" rows: a label column and a wrapping group of chips.
 * Each group shows at most two rows and folds the rest into a "+N more" chip, which expands it
 * to "Show less". Renders nothing when there are no categories and no tags. Tapping a chip opens
 * Recipes with only that filter on.
 */
@Composable
fun CategoriesAndTags(
    categories: List<Category>,
    tags: List<Tag>,
    onOrganizerClick: OnOrganizerClick,
    modifier: Modifier = Modifier,
) {
    if (categories.isEmpty() && tags.isEmpty()) return
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (categories.isNotEmpty()) {
            ChipGroupRow(label = if (categories.size == 1) "Category" else "Categories") {
                ChipGroup(
                    items = categories.map { Organizer(it.id, it.name) },
                    chip = { OrganizerChip(OrganizerGroup.Categories, it, onOrganizerClick) },
                )
            }
        }
        if (tags.isNotEmpty()) {
            ChipGroupRow(label = "Tags") {
                ChipGroup(
                    items = tags.map { Organizer(it.id, it.name) },
                    chip = { OrganizerChip(OrganizerGroup.Tags, it, onOrganizerClick) },
                )
            }
        }
    }
}

@Composable
private fun ChipGroupRow(label: String, content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(LABEL_COLUMN_WIDTH).padding(top = 12.dp)
        )
        // Chips 32dp tall in 40dp targets, which leaves 8dp between rows that touch.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 40.dp) {
            Row(modifier = Modifier.weight(1f)) { content() }
        }
    }
}

// ContextualFlowRow and its overflow are deprecated with no replacement that reports the hidden
// item count, which the "+N more" chip needs. Keep it until Compose ships one.
@Suppress("DEPRECATION")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipGroup(
    items: List<Organizer>,
    chip: @Composable (Organizer) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    // ContextualFlowRow (unlike FlowRow) hands the overflow scope its item counts during
    // composition; reading them from a plain FlowRow's scope throws.
    ContextualFlowRow(
        itemCount = items.size,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_MAX_ROWS,
        overflow = ContextualFlowRowOverflow.expandOrCollapseIndicator(
            minRowsToShowCollapse = COLLAPSED_MAX_ROWS + 1,
            expandIndicator = {
                MoreChip(
                    label = stringResource(Res.string.recipe_more_chips, totalItemCount - shownItemCount),
                    onClick = { expanded = true },
                )
            },
            collapseIndicator = {
                TextButton(onClick = { expanded = false }) {
                    Text("Show less", style = MaterialTheme.typography.labelLarge)
                }
            },
        ),
        modifier = Modifier.fillMaxWidth()
    ) { index ->
        chip(items[index])
    }
}

@Composable
private fun OrganizerChip(group: OrganizerGroup, organizer: Organizer, onClick: OnOrganizerClick) {
    val colors = MaterialTheme.colorScheme
    val isCategory = group == OrganizerGroup.Categories
    val container = if (isCategory) colors.primaryContainer else colors.tertiaryContainer
    val content = if (isCategory) colors.onPrimaryContainer else colors.onTertiaryContainer
    val border = if (isCategory) null else BorderStroke(1.dp, colors.tertiary)
    Surface(
        onClick = { onClick(group, organizer) },
        shape = MaterialTheme.shapes.small,
        color = container,
        contentColor = content,
        border = border,
        modifier = Modifier.showsAllWith(group, organizer.name),
    ) {
        ChipLabel(organizer.name, FontWeight.Medium)
    }
}

@Composable
private fun ChipLabel(label: String, weight: FontWeight) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.height(32.dp).padding(horizontal = 12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = weight)
    }
}

@Composable
private fun MoreChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        ChipLabel(label, FontWeight.SemiBold)
    }
}

private fun sampleTags(vararg names: String) = names.mapIndexed { i, n -> Tag("t$i", "g", n) }
private fun sampleCategories(vararg names: String) = names.mapIndexed { i, n -> Category("c$i", "g", n) }

@Preview
@Composable
private fun CategoriesAndTagsPreview() {
    OpenSimmerTheme {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(16.dp)) {
                CategoriesAndTags(sampleCategories("Main Course"), sampleTags("Pasta"), onOrganizerClick = { _, _ -> })
                CategoriesAndTags(
                    sampleCategories("Main Course", "Dinner", "Lunch"),
                    sampleTags(
                        "Pasta", "Italian", "Weeknight", "Quick", "Eggs", "Pork",
                        "Comfort food", "Date night", "High protein", "Kid friendly"
                    ),
                    onOrganizerClick = { _, _ -> },
                )
            }
        }
    }
}
