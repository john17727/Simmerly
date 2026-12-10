package dev.juanrincon.simmerly.shoppinglists.presentation.detail

import androidx.compose.ui.text.style.TextDecoration
import dev.juanrincon.simmerly.core.presentation.OutlinedSurface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.UiText
import dev.juanrincon.simmerly.core.presentation.asString
import dev.juanrincon.simmerly.core.presentation.rememberAppHaptics
import dev.juanrincon.simmerly.shoppinglists.presentation.detail.models.ItemGrouping
import dev.juanrincon.simmerly.shoppinglists.presentation.detail.models.LinkedRecipeUi
import dev.juanrincon.simmerly.shoppinglists.presentation.detail.models.ShoppingItemUi
import dev.juanrincon.simmerly.shoppinglists.presentation.detail.orbit.ShoppingListDetailIntent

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
                ItemGrouping.ByAisle -> if (sectionCount == 1) "1 aisle" else "$sectionCount aisles"
                ItemGrouping.ByRecipe -> if (sectionCount == 1) "1 section" else "$sectionCount sections"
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
                text = "Check all",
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
                text = if (anyExpanded) "Collapse all" else "Expand all",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
                        ItemGrouping.ByAisle -> "By aisle"
                        ItemGrouping.ByRecipe -> "By recipe"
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
                    text = "${items.size} checked",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onEvent(ShoppingListDetailIntent.OnUncheckAllClicked) }) {
                    Text(
                        "Uncheck all",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                IconButton(onClick = { onEvent(ShoppingListDetailIntent.OnDeleteCheckedClicked) }) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Delete checked items",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = { onEvent(ShoppingListDetailIntent.OnCheckedExpandedToggled) }) {
                    Icon(
                        if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Hide checked items" else "Show checked items",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                    items.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        CheckedItemRow(
                            item = item,
                            onUncheck = { onEvent(ShoppingListDetailIntent.OnItemCheckedChanged(item.id, false)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CheckedItemRow(item: ShoppingItemUi, onUncheck: () -> Unit) {
    val haptics = rememberAppHaptics()
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = true, role = Role.Checkbox, onValueChange = {
                haptics.toggle(false)
                onUncheck()
            })
            .padding(vertical = 12.dp),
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

internal fun progressSummary(remaining: Int, checked: Int): String = when {
    remaining == 0 && checked == 0 -> "No items yet"
    remaining == 0 -> "All $checked checked"
    else -> "$remaining to get · $checked checked"
}

internal fun recipeSummary(recipe: LinkedRecipeUi): String = buildString {
    append(if (recipe.itemCount == 1) "1 item" else "${recipe.itemCount} items")
    when {
        recipe.quantity == 2 -> append(" · doubled")
        recipe.quantity > 2 -> append(" · ×${recipe.quantity}")
    }
}
