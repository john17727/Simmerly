package dev.juanrincon.opensimmer.recipes.presentation.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.recipes.domain.model.Category
import dev.juanrincon.opensimmer.recipes.domain.model.Tag
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.presentation.shared.CategoryTagChip
import dev.juanrincon.opensimmer.recipes.presentation.shared.CategoryTagChipKind
import dev.juanrincon.opensimmer.recipes.presentation.shared.OnOrganizerClick
import dev.juanrincon.opensimmer.recipes.presentation.shared.showsAllWith
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_close
import opensimmer.shared.generated.resources.recipe_categories
import opensimmer.shared.generated.resources.recipe_categories_and_tags
import opensimmer.shared.generated.resources.recipe_tags
import opensimmer.shared.generated.resources.recipe_tap_one_to_see_every_recipe

/**
 * The phone "Categories and tags" sheet: every category and tag of the recipe.
 * Tapping one opens Recipes with only that filter on.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CategoriesAndTagsSheet(
    categories: List<Category>,
    tags: List<Tag>,
    onDismiss: () -> Unit,
    onOrganizerClick: OnOrganizerClick,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        CategoriesAndTagsContent(
            categories = categories,
            tags = tags,
            onClose = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } },
            onOrganizerClick = onOrganizerClick,
        )
    }
}

@Composable
private fun CategoriesAndTagsContent(
    categories: List<Category>,
    tags: List<Tag>,
    onClose: () -> Unit,
    onOrganizerClick: OnOrganizerClick,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().navigationBarsPadding()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 24.dp, top = 8.dp, end = 24.dp, bottom = 4.dp)
        ) {
            Text(stringResource(Res.string.recipe_categories_and_tags), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(Res.string.recipe_tap_one_to_see_every_recipe),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 8.dp)
        ) {
            if (categories.isNotEmpty()) {
                ChipSection(stringResource(Res.string.recipe_categories)) {
                    categories.forEach {
                        CategoryTagChip(
                            it.name, CategoryTagChipKind.Category, 40.dp,
                            Modifier.showsAllWith(OrganizerGroup.Categories, it.name),
                        ) { onOrganizerClick(OrganizerGroup.Categories, Organizer(it.id, it.name)) }
                    }
                }
            }
            if (tags.isNotEmpty()) {
                ChipSection(stringResource(Res.string.recipe_tags)) {
                    tags.forEach {
                        CategoryTagChip(
                            it.name, CategoryTagChipKind.Tag, 40.dp,
                            Modifier.showsAllWith(OrganizerGroup.Tags, it.name),
                        ) { onOrganizerClick(OrganizerGroup.Tags, Organizer(it.id, it.name)) }
                    }
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(top = 12.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp)
        ) {
            TextButton(onClick = onClose) { Text(stringResource(Res.string.common_close)) }
        }
    }
}

@Composable
private fun ChipSection(title: String, chips: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { chips() }
    }
}

@Preview
@Composable
private fun CategoriesAndTagsContentPreview() {
    OpenSimmerTheme {
        Surface {
            CategoriesAndTagsContent(
                categories = listOf("Main Course", "Dinner").mapIndexed { i, n -> Category("c$i", "g", n) },
                tags = listOf("Chicken", "Sheet Pan", "Weeknight", "Gluten Free", "High Protein", "Meal Prep", "Healthy")
                    .mapIndexed { i, n -> Tag("t$i", "g", n) },
                onClose = {}, onOrganizerClick = { _, _ -> },
            )
        }
    }
}

@Preview
@Composable
private fun CategoriesAndTagsContentFewPreview() {
    OpenSimmerTheme {
        Surface {
            CategoriesAndTagsContent(
                categories = emptyList(),
                tags = listOf(Tag("t1", "g", "Pasta")),
                onClose = {}, onOrganizerClick = { _, _ -> },
            )
        }
    }
}
