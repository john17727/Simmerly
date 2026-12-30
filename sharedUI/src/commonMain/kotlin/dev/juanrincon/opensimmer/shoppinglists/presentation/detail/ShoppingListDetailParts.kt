package dev.juanrincon.opensimmer.shoppinglists.presentation.detail

import androidx.compose.ui.text.style.TextDecoration
import dev.juanrincon.opensimmer.core.presentation.OutlinedSurface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ItemGrouping
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.LinkedRecipeUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ShoppingItemUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailIntent
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_items
import opensimmer.shared.generated.resources.shopping_aisles
import opensimmer.shared.generated.resources.shopping_all_checked
import opensimmer.shared.generated.resources.shopping_by_aisle
import opensimmer.shared.generated.resources.shopping_by_recipe
import opensimmer.shared.generated.resources.shopping_check_all
import opensimmer.shared.generated.resources.shopping_checked
import opensimmer.shared.generated.resources.shopping_collapse_all
import opensimmer.shared.generated.resources.shopping_delete_checked_items
import opensimmer.shared.generated.resources.shopping_expand_all
import opensimmer.shared.generated.resources.shopping_hide_checked_items
import opensimmer.shared.generated.resources.shopping_items_doubled
import opensimmer.shared.generated.resources.shopping_no_items_yet
import opensimmer.shared.generated.resources.shopping_sections
import opensimmer.shared.generated.resources.shopping_show_checked_items
import opensimmer.shared.generated.resources.shopping_to_get_checked
import opensimmer.shared.generated.resources.shopping_uncheck_all

// Pieces of the list detail screen shared by the phone and desktop layouts.

@Composable
internal fun Attribution(text: UiText, muted: Boolean = false) {
    val color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant
    else MaterialTheme.colorScheme.onTertiaryContainer
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(
            text = text.asString(),
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

internal fun itemText(quantity: String, name: String, nameIsFood: Boolean) = buildAnnotatedString {
    if (quantity.isNotEmpty()) append("$quantity ")
    if (nameIsFood) {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(name) }
    } else {
        append(name)
    }
}



@Composable
internal fun SectionsControl(
    sectionCount: Int,
    grouping: ItemGrouping,
    anyExpanded: Boolean,
    /** False once everything is checked; only happens when checked items stay in their sections. */
    showCheckAll: Boolean,
    onCheckAll: () -> Unit,
    onToggleAll: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp),
) {
    val haptics = rememberAppHaptics()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Text(
            text = when (grouping) {
                ItemGrouping.ByAisle -> pluralStringResource(Res.plurals.shopping_aisles, sectionCount, sectionCount)
                ItemGrouping.ByRecipe -> pluralStringResource(Res.plurals.shopping_sections, sectionCount, sectionCount)
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        // Only shown while there are unchecked items, so it never needs a disabled state.
        if (showCheckAll) TextButton(
            onClick = {
                haptics.confirm()
                onCheckAll()
            },
            contentPadding = PaddingValues(start = 8.dp, end = 12.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)),
        ) {
            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = stringResource(Res.string.shopping_check_all),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        TextButton(
            onClick = onToggleAll,
            contentPadding = PaddingValues(start = 8.dp, end = 12.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)),
        ) {
            Icon(
                if (anyExpanded) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = if (anyExpanded) stringResource(Res.string.shopping_collapse_all) else stringResource(Res.string.shopping_expand_all),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

@Composable
internal fun GroupingToggle(
    selected: ItemGrouping,
    onSelected: (ItemGrouping) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()
    val options = ItemGrouping.entries
    Row(
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = modifier.fillMaxWidth(),
    ) {
        options.forEachIndexed { index, grouping ->
            ToggleButton(
                checked = grouping == selected,
                onCheckedChange = {
                    if (it) haptics.tick()
                    onSelected(grouping)
                },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    when (grouping) {
                        ItemGrouping.ByAisle -> stringResource(Res.string.shopping_by_aisle)
                        ItemGrouping.ByRecipe -> stringResource(Res.string.shopping_by_recipe)
                    }
                )
            }
        }
    }
}

@Composable
internal fun CheckedCard(
    items: List<ShoppingItemUi>,
    expanded: Boolean,
    highlight: ItemHighlight,
    onEvent: (ShoppingListDetailIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedSurface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Text(
                    text = stringResource(Res.string.shopping_checked, items.size),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onEvent(ShoppingListDetailIntent.OnUncheckAllClicked) }) {
                    Text(
                        stringResource(Res.string.shopping_uncheck_all),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                IconButton(onClick = { onEvent(ShoppingListDetailIntent.OnDeleteCheckedClicked) }) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = stringResource(Res.string.shopping_delete_checked_items),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = { onEvent(ShoppingListDetailIntent.OnCheckedExpandedToggled) }) {
                    Icon(
                        if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) stringResource(Res.string.shopping_hide_checked_items) else stringResource(Res.string.shopping_show_checked_items),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column {
                    items.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        CheckedItemRow(
                            item = item,
                            onUncheck = { onEvent(ShoppingListDetailIntent.OnItemCheckedChanged(item.id, false)) },
                            modifier = Modifier.highlighted(item.id, highlight),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CheckedItemRow(item: ShoppingItemUi, onUncheck: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberAppHaptics()
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = true, role = Role.Checkbox, onValueChange = {
                haptics.toggle(false)
                onUncheck()
            })
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Checkbox(
            checked = true,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier.size(24.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = listOf(item.quantityText.asString(), item.name.asString())
                    .filter { it.isNotEmpty() }
                    .joinToString(" "),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = TextDecoration.LineThrough,
            )
            item.attribution?.let { Attribution(it, muted = true) }
        }
    }
}

@Composable
internal fun progressSummary(remaining: Int, checked: Int): String = when (remaining) {
    0 if checked == 0 -> stringResource(Res.string.shopping_no_items_yet)
    0 -> stringResource(Res.string.shopping_all_checked, checked)
    else -> stringResource(Res.string.shopping_to_get_checked, remaining, checked)
}

@Composable
internal fun recipeSummary(recipe: LinkedRecipeUi): String {
    val items = pluralStringResource(Res.plurals.common_items, recipe.itemCount, recipe.itemCount)
    return when {
        recipe.quantity == 2 -> stringResource(Res.string.shopping_items_doubled, items)
        recipe.quantity > 2 -> "$items · ×${recipe.quantity}"
        else -> items
    }
}
