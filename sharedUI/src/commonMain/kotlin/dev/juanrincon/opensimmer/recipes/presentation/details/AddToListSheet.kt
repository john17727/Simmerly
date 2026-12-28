package dev.juanrincon.opensimmer.recipes.presentation.details

import androidx.compose.ui.graphics.Color
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListRowUi
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListState
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListStep
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.AddToListTarget
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsIntent
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.orbit.ListFilter
import dev.juanrincon.opensimmer.theme.LocalAmountFormat
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_back
import opensimmer.shared.generated.resources.common_cancel
import opensimmer.shared.generated.resources.common_clear_all
import opensimmer.shared.generated.resources.common_fewer_servings
import opensimmer.shared.generated.resources.common_items
import opensimmer.shared.generated.resources.common_more_servings
import opensimmer.shared.generated.resources.common_next
import opensimmer.shared.generated.resources.common_select_all
import opensimmer.shared.generated.resources.common_servings
import opensimmer.shared.generated.resources.recipe_action_add_to_shopping_list
import opensimmer.shared.generated.resources.recipe_add_items
import opensimmer.shared.generated.resources.recipe_already_has_this_recipe
import opensimmer.shared.generated.resources.recipe_amounts_scale_to_match
import opensimmer.shared.generated.resources.recipe_clear_name
import opensimmer.shared.generated.resources.recipe_create_list_with_items
import opensimmer.shared.generated.resources.recipe_empty
import opensimmer.shared.generated.resources.recipe_for
import opensimmer.shared.generated.resources.recipe_from
import opensimmer.shared.generated.resources.recipe_household
import opensimmer.shared.generated.resources.recipe_list_name
import opensimmer.shared.generated.resources.recipe_mine
import opensimmer.shared.generated.resources.recipe_new
import opensimmer.shared.generated.resources.recipe_new_list
import opensimmer.shared.generated.resources.recipe_of_selected
import opensimmer.shared.generated.resources.recipe_or_use
import opensimmer.shared.generated.resources.recipe_select_ingredients_to_add

/**
 * The "Add to shopping list" flow: choose a list (or name a new one), then pick which ingredients
 * to add and for how many servings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddToListSheet(
    sheet: AddToListState,
    recipeTitle: String,
    ingredients: List<IngredientUi>,
    onEvent: (RecipeDetailsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(
        onDismissRequest = { onEvent(RecipeDetailsIntent.DismissAddToList) },
        sheetState = sheetState,
        modifier = modifier,
    ) {
        AnimatedContent(sheet.step) { step ->
            when (step) {
                AddToListStep.ChooseList -> ChooseListContent(sheet, recipeTitle, onEvent)
                AddToListStep.NewListName -> NewListNameContent(sheet, recipeTitle, onEvent)
                AddToListStep.PickIngredients ->
                    PickIngredientsContent(sheet, recipeTitle, ingredients, onEvent)
            }
        }
    }
}

@Composable
private fun SheetHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    badge: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = if (onBack == null) 24.dp else 8.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.common_back))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                if (badge != null) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

// region Choose a list

@Composable
private fun ChooseListContent(
    sheet: AddToListState,
    recipeTitle: String,
    onEvent: (RecipeDetailsIntent) -> Unit,
) {
    val haptics = rememberAppHaptics()
    Column(modifier = Modifier.fillMaxWidth()) {
        SheetHeader(title = stringResource(Res.string.recipe_action_add_to_shopping_list), subtitle = recipeTitle)
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ListFilter.entries.forEach { filter ->
                FilterChip(
                    selected = sheet.filter == filter,
                    onClick = {
                        haptics.toggle(sheet.filter != filter)
                        onEvent(RecipeDetailsIntent.AddToListFilterChanged(filter))
                    },
                    label = { Text(if (filter == ListFilter.Mine) stringResource(Res.string.recipe_mine) else stringResource(Res.string.recipe_household)) },
                    leadingIcon = if (sheet.filter == filter) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null,
                )
            }
        }
        LazyColumn(
            modifier = Modifier.heightIn(max = 420.dp).padding(horizontal = 8.dp),
        ) {
            item {
                ListRow(
                    icon = Icons.Default.Add,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    iconBackground = MaterialTheme.colorScheme.primaryContainer,
                    title = stringResource(Res.string.recipe_new_list),
                    titleColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    subtitle = null,
                    onClick = { onEvent(RecipeDetailsIntent.AddToListNewListClicked) },
                )
            }
            val lists = sheet.lists
            if (lists == null) {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                items(lists, key = { it.id }) { row ->
                    ExistingListRow(row) { onEvent(RecipeDetailsIntent.AddToListListChosen(row.id)) }
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { onEvent(RecipeDetailsIntent.DismissAddToList) }) { Text(stringResource(Res.string.common_cancel)) }
        }
    }
}

@Composable
private fun ExistingListRow(row: AddToListRowUi, onClick: () -> Unit) {
    ListRow(
        icon = Icons.Default.ShoppingCart,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        iconBackground = MaterialTheme.colorScheme.surfaceContainer,
        title = row.name,
        titleColor = MaterialTheme.colorScheme.onSurface,
        subtitle = when {
            row.alreadyHasRecipe -> stringResource(Res.string.recipe_already_has_this_recipe)
            row.itemCount == 0 -> stringResource(Res.string.recipe_empty)
            else -> pluralStringResource(Res.plurals.common_items, row.itemCount, row.itemCount)
        },
        subtitleHighlight = row.alreadyHasRecipe,
        trailing = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        onClick = onClick,
    )
}

@Composable
private fun ListRow(
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    titleColor: Color,
    subtitle: String?,
    onClick: () -> Unit,
    subtitleHighlight: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(shape = RoundedCornerShape(8.dp), color = iconBackground, modifier = Modifier.size(40.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                maxLines = 1,
            )
            if (subtitle != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (subtitleHighlight) {
                        Icon(
                            Icons.Default.Restaurant,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (subtitleHighlight) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        trailing?.invoke()
    }
}

// endregion

// region Name a new list

@Composable
private fun NewListNameContent(
    sheet: AddToListState,
    recipeTitle: String,
    onEvent: (RecipeDetailsIntent) -> Unit,
) {
    val haptics = rememberAppHaptics()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val canContinue = sheet.newListName.isNotBlank()

    Column(modifier = Modifier.fillMaxWidth()) {
        SheetHeader(
            title = stringResource(Res.string.recipe_new_list),
            subtitle = stringResource(Res.string.recipe_for, recipeTitle),
            onBack = { onEvent(RecipeDetailsIntent.AddToListBack) },
        )
        SyncedOutlinedTextField(
            value = sheet.newListName,
            onValueChange = { onEvent(RecipeDetailsIntent.AddToListNameChanged(it)) },
            label = { Text(stringResource(Res.string.recipe_list_name)) },
            singleLine = true,
            trailingIcon = if (sheet.newListName.isNotEmpty()) {
                {
                    IconButton(onClick = { onEvent(RecipeDetailsIntent.AddToListNameChanged("")) }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.recipe_clear_name))
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            onKeyboardAction = {
                if (canContinue) onEvent(RecipeDetailsIntent.AddToListNameConfirmed)
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp).focusRequester(focusRequester),
        )
        Row(
            modifier = Modifier.padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(Res.string.recipe_or_use), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilterChip(
                selected = sheet.newListName == recipeTitle,
                onClick = {
                    haptics.toggle(sheet.newListName != recipeTitle)
                    onEvent(RecipeDetailsIntent.AddToListNameChanged(recipeTitle))
                },
                label = { Text(recipeTitle, maxLines = 1) },
                leadingIcon = { Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        HorizontalDivider(modifier = Modifier.padding(top = 16.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { onEvent(RecipeDetailsIntent.DismissAddToList) }) { Text(stringResource(Res.string.common_cancel)) }
            Button(
                onClick = { onEvent(RecipeDetailsIntent.AddToListNameConfirmed) },
                enabled = canContinue,
            ) {
                Text(stringResource(Res.string.common_next))
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.padding(start = 8.dp).size(18.dp),
                )
            }
        }
    }
}

// endregion

// region Pick ingredients

@Composable
private fun PickIngredientsContent(
    sheet: AddToListState,
    recipeTitle: String,
    ingredients: List<IngredientUi>,
    onEvent: (RecipeDetailsIntent) -> Unit,
) {
    val haptics = rememberAppHaptics()
    val target = sheet.target ?: return
    val isNew = target is AddToListTarget.New
    val count = sheet.selected.size
    val allSelected = count == ingredients.size
    val servings = sheet.servings
    val servingsLabel = pluralStringResource(Res.plurals.common_servings, servings.toInt(), servings.toInt())

    Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f)) {
        SheetHeader(
            title = target.name,
            subtitle = stringResource(Res.string.recipe_from, recipeTitle),
            onBack = { onEvent(RecipeDetailsIntent.AddToListBack) },
            badge = if (isNew) stringResource(Res.string.recipe_new) else null,
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(servingsLabel, style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(Res.string.recipe_amounts_scale_to_match),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedIconButton(
                    onClick = { onEvent(RecipeDetailsIntent.AddToListRemoveServing) },
                    enabled = servings > 1,
                ) { Icon(Icons.Default.Remove, contentDescription = stringResource(Res.string.common_fewer_servings)) }
                OutlinedIconButton(
                    onClick = { onEvent(RecipeDetailsIntent.AddToListAddServing) },
                    modifier = Modifier.padding(start = 4.dp),
                ) { Icon(Icons.Default.Add, contentDescription = stringResource(Res.string.common_more_servings)) }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(Res.string.recipe_of_selected, count, ingredients.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { onEvent(RecipeDetailsIntent.AddToListToggleAll) }) {
                Text(if (allSelected) stringResource(Res.string.common_clear_all) else stringResource(Res.string.common_select_all))
            }
        }
        HorizontalDivider()
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            itemsIndexed(ingredients) { index, ingredient ->
                val on = index in sheet.selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = on,
                            role = Role.Checkbox,
                            onValueChange = {
                                haptics.toggle(it)
                                onEvent(RecipeDetailsIntent.AddToListToggleIngredient(index))
                            },
                        )
                        .padding(start = 16.dp, end = 24.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                    Column(modifier = Modifier.padding(vertical = 12.dp)) {
                        val color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        Text(
                            text = listOfNotNull(ingredient.formattedQuantity(LocalAmountFormat.current), ingredient.plainDisplay).joinToString(" "),
                            style = MaterialTheme.typography.bodyLarge,
                            color = color,
                        )
                        ingredient.plainNote?.takeIf { it.isNotBlank() }?.let { note ->
                            Text(
                                note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
            }
        }
        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { onEvent(RecipeDetailsIntent.DismissAddToList) }, enabled = !sheet.isSubmitting) {
                Text(stringResource(Res.string.common_cancel))
            }
            Button(
                onClick = { onEvent(RecipeDetailsIntent.AddToListConfirm) },
                enabled = count > 0 && !sheet.isSubmitting,
                modifier = Modifier.weight(1f),
            ) {
                if (sheet.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = when {
                            count == 0 -> stringResource(Res.string.recipe_select_ingredients_to_add)
                            isNew -> pluralStringResource(Res.plurals.recipe_create_list_with_items, count, count)
                            else -> pluralStringResource(Res.plurals.recipe_add_items, count, count)
                        },
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

// endregion
