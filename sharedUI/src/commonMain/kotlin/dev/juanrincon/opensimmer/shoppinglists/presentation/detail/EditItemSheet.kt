package dev.juanrincon.opensimmer.shoppinglists.presentation.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.FoodOptionUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ItemEditorUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.UnitOptionUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailIntent
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_save
import opensimmer.shared.generated.resources.shopping_delete_item
import opensimmer.shared.generated.resources.shopping_edit_item
import opensimmer.shared.generated.resources.shopping_food
import opensimmer.shared.generated.resources.shopping_foods_put_the_item_in_their
import opensimmer.shared.generated.resources.shopping_item
import opensimmer.shared.generated.resources.shopping_no_unit
import opensimmer.shared.generated.resources.shopping_note
import opensimmer.shared.generated.resources.shopping_quantity_text
import opensimmer.shared.generated.resources.shopping_search_foods
import opensimmer.shared.generated.resources.shopping_unit

/** Edits one item's quantity, unit, food and note. Choosing a food files the item under that
 * food's aisle; clearing the food field leaves a note-only item. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditItemSheet(
    editor: ItemEditorUi,
    units: List<UnitOptionUi>,
    foodSuggestions: List<FoodOptionUi>,
    onEvent: (ShoppingListDetailIntent) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(ShoppingListDetailIntent.OnEditorDismissed) },
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        EditItemContent(
            editor = editor,
            units = units,
            foodSuggestions = foodSuggestions,
            onEvent = onEvent,
            modifier = Modifier.imePadding(),
        )
    }
}

/** The same form as [EditItemSheet] in a centred dialog, for wide windows. */
@Composable
fun EditItemDialog(
    editor: ItemEditorUi,
    units: List<UnitOptionUi>,
    foodSuggestions: List<FoodOptionUi>,
    onEvent: (ShoppingListDetailIntent) -> Unit,
) {
    Dialog(onDismissRequest = { onEvent(ShoppingListDetailIntent.OnEditorDismissed) }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.widthIn(max = 520.dp),
        ) {
            EditItemContent(
                editor = editor,
                units = units,
                foodSuggestions = foodSuggestions,
                onEvent = onEvent,
                modifier = Modifier.padding(top = 24.dp),
            )
        }
    }
}

/** The sheet's form, split out so it can be previewed without the sheet's popup. */
@Composable
private fun EditItemContent(
    editor: ItemEditorUi,
    units: List<UnitOptionUi>,
    foodSuggestions: List<FoodOptionUi>,
    onEvent: (ShoppingListDetailIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Text(stringResource(Res.string.shopping_edit_item), style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SyncedOutlinedTextField(
                value = editor.quantity,
                onValueChange = { onEvent(ShoppingListDetailIntent.OnEditorQuantityChanged(it)) },
                label = { Text(stringResource(Res.string.shopping_quantity_text)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.width(112.dp),
            )
            UnitPicker(
                units = units,
                selectedId = editor.unitId,
                onSelected = { onEvent(ShoppingListDetailIntent.OnEditorUnitSelected(it)) },
                modifier = Modifier.weight(1f),
            )
        }
        FoodPicker(
            query = editor.foodQuery,
            suggestions = foodSuggestions,
            onQueryChanged = { onEvent(ShoppingListDetailIntent.OnEditorFoodQueryChanged(it)) },
            onSelected = { onEvent(ShoppingListDetailIntent.OnEditorFoodSelected(it)) },
        )
        SyncedOutlinedTextField(
            value = editor.note,
            onValueChange = { onEvent(ShoppingListDetailIntent.OnEditorNoteChanged(it)) },
            label = { Text(if (editor.food == null) stringResource(Res.string.shopping_item) else stringResource(Res.string.shopping_note)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = { onEvent(ShoppingListDetailIntent.OnEditorDeleteClicked) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(Res.string.shopping_delete_item)) }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { onEvent(ShoppingListDetailIntent.OnEditorSaveClicked) },
                enabled = !editor.isSaving && (editor.food != null || editor.note.isNotBlank()),
            ) { Text(stringResource(Res.string.common_save)) }
        }
    }
}

@Composable
private fun UnitPicker(
    units: List<UnitOptionUi>,
    selectedId: String?,
    onSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = units.firstOrNull { it.id == selectedId }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = selected?.name?.asString() ?: stringResource(Res.string.shopping_no_unit),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(Res.string.shopping_unit)) },
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.shopping_no_unit)) },
                onClick = { expanded = false; onSelected(null) },
            )
            units.forEach { unit ->
                DropdownMenuItem(
                    text = { Text(unit.name.asString()) },
                    onClick = { expanded = false; onSelected(unit.id) },
                )
            }
        }
    }
}

@Composable
private fun FoodPicker(
    query: String,
    suggestions: List<FoodOptionUi>,
    onQueryChanged: (String) -> Unit,
    onSelected: (FoodOptionUi?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded && suggestions.isNotEmpty(),
        onExpandedChange = { expanded = it },
    ) {
        SyncedOutlinedTextField(
            value = query,
            onValueChange = {
                expanded = true
                onQueryChanged(it)
            },
            label = { Text(stringResource(Res.string.shopping_food)) },
            placeholder = { Text(stringResource(Res.string.shopping_search_foods)) },
            supportingText = { Text(stringResource(Res.string.shopping_foods_put_the_item_in_their)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded && suggestions.isNotEmpty(),
            onDismissRequest = { expanded = false },
        ) {
            suggestions.forEach { food ->
                DropdownMenuItem(
                    text = { Text(food.name.asString()) },
                    onClick = {
                        expanded = false
                        onSelected(food)
                    },
                )
            }
        }
    }
}

@Preview
@Composable
private fun EditItemFoodPreview() {
    OpenSimmerTheme {
        EditItemContent(
            editor = ItemEditorUi(
                itemId = "1",
                quantity = "2",
                unitId = "cup",
                foodQuery = "milk",
                food = FoodOptionUi("milk", UiText.Dynamic("milk"), UiText.Dynamic("Dairy")),
                note = "oat",
            ),
            units = listOf(UnitOptionUi("cup", UiText.Dynamic("cup"))),
            foodSuggestions = emptyList(),
            onEvent = {},
        )
    }
}

@Preview
@Composable
private fun EditItemNotePreview() {
    OpenSimmerTheme {
        EditItemContent(
            editor = ItemEditorUi(
                itemId = "1",
                quantity = "1",
                unitId = null,
                foodQuery = "",
                food = null,
                note = "Paper napkins",
            ),
            units = emptyList(),
            foodSuggestions = emptyList(),
            onEvent = {},
        )
    }
}
