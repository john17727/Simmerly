package dev.juanrincon.opensimmer.mealplan.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.core.presentation.shortDayLabel
import dev.juanrincon.opensimmer.core.presentation.weekRangeLabel
import dev.juanrincon.opensimmer.core.utils.formatAmount
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.CartEntry
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.CartRow
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.CartScope
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanCartArgs
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanCartIntent
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanCartSideEffect
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanCartState
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListTarget
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.orbit.ListFilter
import dev.juanrincon.opensimmer.theme.LocalAmountFormat
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_cancel
import opensimmer.shared.generated.resources.common_items
import opensimmer.shared.generated.resources.common_select_all
import opensimmer.shared.generated.resources.meal_plan_add_meal_plan_to_shopping_list
import opensimmer.shared.generated.resources.meal_plan_adding
import opensimmer.shared.generated.resources.meal_plan_adds_up_amounts_shared_by_more
import opensimmer.shared.generated.resources.meal_plan_already_has_a_recipe_from_this
import opensimmer.shared.generated.resources.meal_plan_any_day_not_scheduled_yet
import opensimmer.shared.generated.resources.meal_plan_combine_matching_ingredients
import opensimmer.shared.generated.resources.meal_plan_deselect_all
import opensimmer.shared.generated.resources.meal_plan_empty
import opensimmer.shared.generated.resources.meal_plan_household
import opensimmer.shared.generated.resources.meal_plan_ingredients
import opensimmer.shared.generated.resources.meal_plan_list_name
import opensimmer.shared.generated.resources.meal_plan_mine
import opensimmer.shared.generated.resources.meal_plan_new_list
import opensimmer.shared.generated.resources.meal_plan_no_recipes_planned_here_yet
import opensimmer.shared.generated.resources.meal_plan_note_nothing_to_buy
import opensimmer.shared.generated.resources.meal_plan_of_included
import opensimmer.shared.generated.resources.meal_plan_of_selected
import opensimmer.shared.generated.resources.meal_plan_pick_at_least_one_recipe_to
import opensimmer.shared.generated.resources.meal_plan_recipes
import opensimmer.shared.generated.resources.meal_plan_shopping_list
import opensimmer.shared.generated.resources.meal_plan_this_day
import opensimmer.shared.generated.resources.meal_plan_this_week
import opensimmer.shared.generated.resources.recipe_add_items
import opensimmer.shared.generated.resources.recipe_select_ingredients_to_add

/**
 * "Add meal plan to shopping list": pick recipes, a list and ingredients, then add. The content of
 * the [dev.juanrincon.opensimmer.mealplan.presentation.navigation.MealPlanDestinations.Cart] entry;
 * [dev.juanrincon.opensimmer.core.presentation.navigation.SheetOrDialogSceneStrategy] puts it in a
 * sheet or a dialog.
 */
/** What the cart entry reports back to the plan, through Navigation 3's result bus. */
sealed interface MealPlanCartResult {
    /** Added to [listId]; the plan offers "View list". */
    data class Added(val message: UiText, val listId: String) : MealPlanCartResult

    /** Something went wrong; the plan shows [message]. */
    data class Message(val message: UiText) : MealPlanCartResult
}

@Composable
fun MealPlanCartPane(
    args: MealPlanCartArgs,
    onDismiss: () -> Unit,
    onAdded: (message: UiText, listId: String) -> Unit,
    onError: (UiText) -> Unit,
    viewModel: MealPlanCartViewModel = koinViewModel { parametersOf(args) },
) {
    val state by viewModel.collectAsState()
    viewModel.collectSideEffect { effect ->
        when (effect) {
            is MealPlanCartSideEffect.ShowMessage -> onError(effect.message)
            is MealPlanCartSideEffect.Added -> onAdded(effect.message, effect.listId)
        }
    }
    MealPlanCartContent(
        state,
        viewModel::onEvent,
        showScopes = args.entryId == null,
        onDismiss = onDismiss,
        tall = !isMediumWidthOrWider(),
    )
}

@Composable
internal fun MealPlanCartContent(
    state: MealPlanCartState,
    onEvent: (MealPlanCartIntent) -> Unit,
    showScopes: Boolean,
    onDismiss: () -> Unit,
    tall: Boolean = true,
) {
    val haptics = rememberAppHaptics()
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().then(if (tall) Modifier.fillMaxHeight(0.94f) else Modifier)) {
        Text(
            stringResource(Res.string.meal_plan_add_meal_plan_to_shopping_list),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = if (tall) 0.dp else 24.dp),
        )
        LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f, fill = tall),
        ) {
            if (showScopes) {
                item(key = "scopes") {
                    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                        ToggleButton(
                            checked = state.scope == CartScope.Day,
                            onCheckedChange = {
                                if (it) haptics.tick()
                                onEvent(MealPlanCartIntent.SetScope(CartScope.Day))
                            },
                            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(Res.string.meal_plan_this_day))
                                Text(state.date.shortDayLabel(), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        ToggleButton(
                            checked = state.scope == CartScope.Week,
                            onCheckedChange = {
                                if (it) haptics.tick()
                                onEvent(MealPlanCartIntent.SetScope(CartScope.Week))
                            },
                            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(Res.string.meal_plan_this_week))
                                Text(weekRangeLabel(state.weekStart, state.weekEnd), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Recipes
            item(key = "recipesHeader") {
                SectionHeader(
                    stringResource(Res.string.meal_plan_recipes),
                    stringResource(Res.string.meal_plan_of_included, state.includedEntries.size, state.candidates.size),
                )
            }
            if (state.isLoading) {
                item(key = "loading") { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            }
            if (!state.isLoading && state.candidates.isEmpty()) {
                item(key = "noRecipes") {
                    Text(
                        stringResource(Res.string.meal_plan_no_recipes_planned_here_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(state.candidates, key = { "entry-${it.entry.id}" }) { c -> EntryRow(c) { onEvent(MealPlanCartIntent.ToggleEntry(c.entry.id)) } }
            items(state.notes, key = { "note-${it.id}" }) { note ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                    Column {
                        Text(note.title, style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(Res.string.meal_plan_note_nothing_to_buy), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
            }

            // Shopping list
            item(key = "listHeader") { SectionHeader(stringResource(Res.string.meal_plan_shopping_list), null) }
            item(key = "filter") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ListFilter.entries.forEach { filter ->
                        PlanFilterChip(
                            selected = state.filter == filter,
                            onClick = { onEvent(MealPlanCartIntent.SetFilter(filter)) },
                            label = { Text(if (filter == ListFilter.Mine) stringResource(Res.string.meal_plan_mine) else stringResource(Res.string.meal_plan_household)) },
                            leadingIcon = if (state.filter == filter) {
                                { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp)) }
                            } else null,
                        )
                    }
                }
            }
            item(key = "newList") {
                ListOption(
                    icon = Icons.Rounded.Add,
                    title = stringResource(Res.string.meal_plan_new_list),
                    subtitle = null,
                    selected = state.creatingNew,
                    onClick = { onEvent(MealPlanCartIntent.SelectNewList) },
                )
            }
            if (state.creatingNew) {
                item(key = "newName") {
                    SyncedOutlinedTextField(
                        value = state.newListName,
                        onValueChange = { onEvent(MealPlanCartIntent.SetNewListName(it)) },
                        label = { Text(stringResource(Res.string.meal_plan_list_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            val lists = state.lists
            if (lists == null) {
                item(key = "listsLoading") { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            } else {
                items(lists, key = { "list-${it.id}" }) { row ->
                    ListOption(
                        icon = Icons.Rounded.ShoppingCart,
                        title = row.name,
                        subtitle = if (row.alreadyHasRecipe) stringResource(Res.string.meal_plan_already_has_a_recipe_from_this) else if (row.itemCount == 0) stringResource(Res.string.meal_plan_empty) else pluralStringResource(Res.plurals.common_items, row.itemCount, row.itemCount),
                        selected = (state.target as? AddToListTarget.Existing)?.id == row.id,
                        onClick = { onEvent(MealPlanCartIntent.SelectList(row.id)) },
                    )
                }
            }

            // Ingredients
            item(key = "ingredientsHeader") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(Res.string.meal_plan_ingredients), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(Res.string.meal_plan_of_selected, state.selectedCount, state.rows.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onEvent(MealPlanCartIntent.ToggleAll) }, enabled = state.rows.isNotEmpty()) {
                        Text(if (state.allSelected) stringResource(Res.string.meal_plan_deselect_all) else stringResource(Res.string.common_select_all))
                    }
                }
            }
            item(key = "combine") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(Res.string.meal_plan_combine_matching_ingredients), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            stringResource(Res.string.meal_plan_adds_up_amounts_shared_by_more),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.combine,
                        onCheckedChange = {
                            haptics.toggle(it)
                            onEvent(MealPlanCartIntent.SetCombine(it))
                        },
                        thumbContent = if (state.combine) {
                            { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null,
                    )
                }
            }
            if (state.rows.isEmpty()) {
                item(key = "noIngredients") {
                    Text(
                        stringResource(Res.string.meal_plan_pick_at_least_one_recipe_to),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            state.groups.forEachIndexed { index, group ->
                val groupEntry = group.entry
                if (groupEntry != null) {
                    item(key = "groupHeader-${index}") {
                        Text(
                            "${groupEntry.recipe?.name.orEmpty()} · ${servingsLabel(groupEntry.servings ?: 1.0)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                items(group.rows, key = { "row-${it.key}" }) { row ->
                    IngredientRow(row) { onEvent(MealPlanCartIntent.ToggleRow(row.key)) }
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding(),
        ) {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
            Button(onClick = { onEvent(MealPlanCartIntent.Confirm) }, enabled = state.canAdd) {
                Icon(Icons.Rounded.AddShoppingCart, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    when {
                        state.isSubmitting -> stringResource(Res.string.meal_plan_adding)
                        state.selectedCount == 0 -> stringResource(Res.string.recipe_select_ingredients_to_add)
                        else -> pluralStringResource(Res.plurals.recipe_add_items, state.selectedCount, state.selectedCount)
                    }
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, trailing: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EntryRow(c: CartEntry, onToggle: () -> Unit) {
    val haptics = rememberAppHaptics()
    val toggle = {
        haptics.toggle(!c.included)
        onToggle()
    }
    val scheme = MaterialTheme.colorScheme
    val recipe = c.entry.recipe ?: return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = toggle).padding(vertical = 4.dp, horizontal = 4.dp),
    ) {
        Checkbox(checked = c.included, onCheckedChange = { toggle() })
        SubcomposeAsyncImage(
            model = recipe.image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(scheme.surfaceContainer),
        )
        Column(Modifier.weight(1f)) {
            Text(
                recipe.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (c.included) scheme.onSurface else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val whenText = if (c.unscheduled) stringResource(Res.string.meal_plan_any_day_not_scheduled_yet) else c.entry.date.shortDayLabel()
            Text(
                "${c.entry.type.label()} · $whenText · ${servingsLabel(c.entry.servings ?: 1.0)}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ListOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) scheme.primaryContainer.copy(alpha = 0.4f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(scheme.surfaceContainer),
        ) { Icon(icon, null, tint = scheme.onSurfaceVariant) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Icon(
            if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
            null,
            tint = if (selected) scheme.primary else scheme.outline,
        )
    }
}

@Composable
private fun IngredientRow(row: CartRow, onToggle: () -> Unit) {
    val haptics = rememberAppHaptics()
    val toggle = {
        haptics.toggle(!row.selected)
        onToggle()
    }
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = toggle).padding(vertical = 2.dp),
    ) {
        Checkbox(checked = row.selected, onCheckedChange = { toggle() })
        Column(Modifier.weight(1f).padding(top = 12.dp)) {
            Text(
                quantityText(row) + row.food,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (row.selected) scheme.onSurface else scheme.onSurfaceVariant,
            )
            row.note?.let {
                Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun quantityText(row: CartRow): String {
    val q = row.quantity ?: return ""
    return formatAmount(q, row.unit, LocalAmountFormat.current, row.scaled) + " "
}
