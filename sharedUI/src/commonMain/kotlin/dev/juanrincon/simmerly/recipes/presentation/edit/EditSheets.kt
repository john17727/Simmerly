package dev.juanrincon.simmerly.recipes.presentation.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Segment
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.simmerly.core.presentation.SimmerlyMarkdown
import dev.juanrincon.simmerly.recipes.edit.domain.EditFood
import dev.juanrincon.simmerly.recipes.edit.domain.EditIngredient
import dev.juanrincon.simmerly.recipes.edit.domain.EditOrganizer
import dev.juanrincon.simmerly.recipes.edit.domain.EditStep
import dev.juanrincon.simmerly.recipes.edit.domain.OrganizerKind
import dev.juanrincon.simmerly.recipes.edit.domain.amountText
import dev.juanrincon.simmerly.recipes.edit.domain.displayText
import dev.juanrincon.simmerly.recipes.edit.domain.organizers
import dev.juanrincon.simmerly.recipes.edit.domain.sameAs
import dev.juanrincon.simmerly.recipes.edit.domain.takenFoods
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.IngredientEditor
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ParseMode
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ParseReview
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditState
import dev.juanrincon.simmerly.theme.amber
import dev.juanrincon.simmerly.timeline.presentation.rememberCameraCapture
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.extension
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.launch

/** The sheets the screen opens itself. The ingredient editor and the parse review are opened by the view model. */
internal sealed interface EditSheet {
    data object Photo : EditSheet
    /** The web address form on its own, from the wide layouts' photo menu. */
    data object PhotoWeb : EditSheet
    data class Organizer(val kind: OrganizerKind) : EditSheet
    data object Paste : EditSheet
    data class StepOptions(val stepKey: String) : EditSheet
    data class StepLinks(val stepKey: String) : EditSheet
}

private val TIMER_CHOICES = listOf(0, 5, 10, 15, 20, 30, 45, 60)

@Composable
internal fun EditSheets(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    sheet: EditSheet?,
    onSheetChange: (EditSheet?) -> Unit,
    pasteText: String,
    onPasteTextChange: (String) -> Unit,
) {
    val close = { onSheetChange(null) }
    when (sheet) {
        EditSheet.Photo -> PhotoSheet(state, onEvent, close)
        EditSheet.PhotoWeb -> PhotoSheet(state, onEvent, close, webOnly = true)
        is EditSheet.Organizer -> OrganizerSheet(state, sheet.kind, onEvent, close)
        EditSheet.Paste -> PasteSheet(state, pasteText, onPasteTextChange, onEvent, close)
        is EditSheet.StepOptions -> StepOptionsSheet(state, sheet.stepKey, onEvent, close, onLinks = { onSheetChange(EditSheet.StepLinks(sheet.stepKey)) })
        is EditSheet.StepLinks -> StepLinksSheet(state, sheet.stepKey, onEvent, close)
        null -> Unit
    }
    state.ingredientEditor?.let { IngredientSheet(state, it, onEvent) }
    state.parseReview?.let { ParseReviewSheet(it, onEvent) }
}

/** A bottom sheet on a phone; on the foldable and desktop, a centered dialog with the same content. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditBottomSheet(onDismiss: () -> Unit, width: Dp = 480.dp, content: @Composable ColumnScope.() -> Unit) {
    if (LocalEditLayout.current.wide) {
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.padding(24.dp).widthIn(max = width).fillMaxWidth(),
            ) {
                Column(Modifier.padding(top = 24.dp, bottom = 12.dp), content = content)
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        ) {
            Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp), content = content)
        }
    }
}

@Composable
internal fun SheetTitle(title: String, subtitle: String? = null) {
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        subtitle?.let { Hint(it) }
    }
}

@Composable
private fun SheetActions(content: @Composable RowScope.() -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        content = content,
    )
}

// Photo

/** Ways to get a new photo in: the file or photo picker, and the camera where there is one. */
internal class PhotoPickers(val choose: () -> Unit, val camera: (() -> Unit)?)

@Composable
internal fun rememberPhotoPickers(onEvent: (RecipeEditIntent) -> Unit, onPicked: () -> Unit = {}): PhotoPickers {
    val scope = rememberCoroutineScope()
    val onFile: (PlatformFile) -> Unit = { file ->
        scope.launch {
            onEvent(RecipeEditIntent.PhotoPicked(file.readBytes(), file.extension.lowercase().ifEmpty { "jpg" }))
            onPicked()
        }
    }
    val picker = rememberFilePickerLauncher(type = FileKitType.Image) { file: PlatformFile? -> file?.let(onFile) }
    val camera = rememberCameraCapture(onFile)
    return PhotoPickers(choose = { picker.launch() }, camera = camera)
}

@Composable
private fun PhotoSheet(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit, onClose: () -> Unit, webOnly: Boolean = false) {
    var urlForm by remember { mutableStateOf(webOnly) }
    var url by remember { mutableStateOf("") }
    val pickers = rememberPhotoPickers(onEvent, onPicked = onClose)
    val camera = pickers.camera
    EditBottomSheet(onClose) {
        if (webOnly) SheetTitle("Picture from the web") else SheetTitle("Recipe photo", "The new photo uploads when you save.")
        if (!urlForm) {
            camera?.let { SheetRow(Icons.Outlined.PhotoCamera, "Take a photo", onClick = it) }
            SheetRow(Icons.Outlined.PhotoLibrary, if (camera != null) "Choose from your photos" else "Choose a file…", onClick = pickers.choose)
            SheetRow(Icons.Outlined.Link, "Use a picture from the web") { urlForm = true }
            if (state.hasPhoto) {
                SheetRow(Icons.Outlined.Delete, "Remove photo", destructive = true) {
                    onEvent(RecipeEditIntent.PhotoRemoved)
                    onClose()
                }
            }
        } else {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Picture or page address") },
                supportingText = { Text("Paste a picture link, or the recipe page and your server finds its main photo.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
            SheetActions {
                TextButton(onClick = { if (webOnly) onClose() else urlForm = false }) { Text("Back") }
                Button(
                    onClick = {
                        onEvent(RecipeEditIntent.PhotoUrlChosen(url))
                        onClose()
                    },
                    enabled = url.isNotBlank(),
                ) { Text("Get photo") }
            }
        }
    }
}

@Composable
internal fun SheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val color = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    ListItem(
        onClick = onClick,
        enabled = enabled,
        leadingContent = { Icon(icon, contentDescription = null, tint = if (destructive || !enabled) color else MaterialTheme.colorScheme.onSurfaceVariant) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.padding(horizontal = 8.dp),
    ) { Text(label, color = color) }
}

// Organizers

@Composable
private fun OrganizerSheet(state: RecipeEditState, kind: OrganizerKind, onEvent: (RecipeEditIntent) -> Unit, onClose: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val chosen = state.draft.organizers(kind)
    val options = (state.organizerOptions[kind].orEmpty() + chosen.filter { it.id == null })
        .distinctBy { it.id ?: it.name.lowercase() }
    val trimmed = query.trim()
    val shown = options.filter { trimmed.isEmpty() || it.name.contains(trimmed, ignoreCase = true) }
    val exists = options.any { it.name.equals(trimmed, ignoreCase = true) }
    EditBottomSheet(onClose) {
        SheetTitle(kind.label)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search or add ${kind.label.lowercase()}") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        )
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
            if (trimmed.isNotEmpty() && !exists) {
                SheetRow(Icons.Outlined.AddCircle, "Add “$trimmed” as a new ${kind.one}") {
                    onEvent(RecipeEditIntent.OrganizerCreated(kind, trimmed))
                    query = ""
                }
            }
            shown.forEach { option ->
                val checked = chosen.any { it.matches(option) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onEvent(RecipeEditIntent.OrganizerToggled(kind, option)) }
                        .padding(horizontal = 16.dp),
                ) {
                    Checkbox(checked = checked, onCheckedChange = { onEvent(RecipeEditIntent.OrganizerToggled(kind, option)) })
                    Text(option.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (option.id == null) Hint("New")
                }
            }
        }
        SheetActions { Button(onClick = onClose) { Text("Done") } }
    }
}

private fun EditOrganizer.matches(other: EditOrganizer) =
    if (id != null && other.id != null) id == other.id else name.equals(other.name, ignoreCase = true)

// Ingredient

private sealed interface PickMode {
    data object Form : PickMode
    data object Unit : PickMode
    data object Food : PickMode
    data class Substitute(val index: Int) : PickMode
}

@Composable
private fun IngredientSheet(state: RecipeEditState, editor: IngredientEditor, onEvent: (RecipeEditIntent) -> Unit) {
    var mode by remember { mutableStateOf<PickMode>(PickMode.Form) }
    val item = editor.item
    EditBottomSheet(onDismiss = { onEvent(RecipeEditIntent.CloseIngredient) }) {
        when (val picking = mode) {
            PickMode.Form -> {
                SheetTitle(
                    if (editor.index == null) "Add ingredient" else "Edit ingredient",
                    item.raw.takeIf { it.isNotBlank() }?.let { "Imported as “$it”" },
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    // The fields give way, so the buttons stay in reach however many substitutions there are.
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = item.quantity,
                            onValueChange = { onEvent(RecipeEditIntent.EditingQuantityChanged(it)) },
                            label = { Text("Amount") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.width(112.dp),
                        )
                        PickerField("Unit", item.unit?.name ?: "No unit", Modifier.weight(1f)) {
                            onEvent(RecipeEditIntent.LoadUnits)
                            mode = PickMode.Unit
                        }
                    }
                    PickerField("Ingredient", item.food?.name ?: "Pick or create a food", Modifier.fillMaxWidth()) {
                        onEvent(RecipeEditIntent.FoodQueryChanged(item.food?.name ?: item.raw.take(40)))
                        mode = PickMode.Food
                    }
                    Hint("Linked to a food, it groups on shopping lists and works with ingredient filters.")
                    OutlinedTextField(
                        value = item.note,
                        onValueChange = { onEvent(RecipeEditIntent.EditingNoteChanged(it)) },
                        label = { Text("Note") },
                        supportingText = { Text("Markdown works here, like **bold** or [a link](url).") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Unknown ones can't be edited, and plain text or a linked recipe doesn't show any.
                    val substitutions = item.substitutions
                    if (substitutions != null && item.linkedRecipe == null && (item.food != null || item.raw.isBlank())) {
                        SubstitutionsBlock(
                            substitutions = substitutions,
                            onAdd = { onEvent(RecipeEditIntent.EditingSubstitutionAdded) },
                            onPickFood = { index ->
                                onEvent(RecipeEditIntent.FoodQueryChanged(substitutions[index].food?.name.orEmpty()))
                                mode = PickMode.Substitute(index)
                            },
                            onNoteChange = { index, text -> onEvent(RecipeEditIntent.EditingSubstitutionNoteChanged(index, text)) },
                            onRemove = { onEvent(RecipeEditIntent.EditingSubstitutionRemoved(it)) },
                        )
                    }
                    ShowsAs(item)
                }
                SheetActions {
                    if (editor.index != null) {
                        TextButton(onClick = { onEvent(RecipeEditIntent.DeleteIngredient) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { onEvent(RecipeEditIntent.CloseIngredient) }) { Text("Cancel") }
                    Button(
                        onClick = { onEvent(RecipeEditIntent.CommitIngredient) },
                        enabled = item.food != null || item.linkedRecipe != null || item.raw.isNotBlank() || item.note.isNotBlank(),
                    ) { Text("Done") }
                }
            }
            PickMode.Unit -> UnitPicker(state, item, onEvent, onBack = { mode = PickMode.Form })
            PickMode.Food -> FoodPicker(state, item, onEvent, onBack = { mode = PickMode.Form })
            is PickMode.Substitute -> SubstitutePicker(state, item, picking.index, onEvent, onBack = { mode = PickMode.Form })
        }
    }
}

/** The line as the recipe will show it. */
@Composable
internal fun ShowsAs(item: EditIngredient.Item) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Shows as", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SimmerlyMarkdown(item.displayText().ifBlank { "–" })
        }
    }
}

@Composable
internal fun PickerField(label: String, value: String, modifier: Modifier, attention: Boolean = false, onClick: () -> Unit) {
    val [amberContainer, amberContent] = amber()
    Box(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            leadingIcon = if (attention) {
                { Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = amberContent, modifier = Modifier.size(20.dp)) }
            } else null,
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
            singleLine = true,
            colors = if (attention) OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = amberContainer.copy(alpha = 0.5f),
                unfocusedBorderColor = amberContent.copy(alpha = 0.5f),
            ) else OutlinedTextFieldDefaults.colors(),
            // The cover below speaks for both; otherwise it would be a button without a name.
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        )
        // The read-only field can't take clicks itself; this covers it.
        Box(
            Modifier.matchParentSize().padding(top = 8.dp).clickable(role = Role.DropdownList, onClick = onClick)
                .semantics { contentDescription = if (value.isEmpty()) label else "$label: $value" }
        )
    }
}

@Composable
internal fun PickerHeader(title: String, onBack: () -> Unit, backLabel: String = "Back to ingredient", trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, end = 24.dp, bottom = 8.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backLabel) }
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        trailing()
    }
}

@Composable
internal fun PickRow(label: String, sub: String?, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        supportingContent = sub?.let { { Text(it) } },
        trailingContent = if (selected) {
            { Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary) }
        } else null,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.padding(horizontal = 8.dp),
    ) { Text(label) }
}

@Composable
internal fun CreateRow(name: String, note: String, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        supportingContent = { Text(note) },
        leadingContent = { Icon(Icons.Outlined.AddCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.padding(horizontal = 8.dp),
    ) { Text("Create “$name”", color = MaterialTheme.colorScheme.primary) }
}

@Composable
private fun UnitPicker(state: RecipeEditState, item: EditIngredient.Item, onEvent: (RecipeEditIntent) -> Unit, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val units = state.units.filter {
        q.isEmpty() || it.name.contains(q, true) || it.abbreviation.contains(q, true) || it.pluralName?.contains(q, true) == true
    }
    PickerHeader("Unit", onBack)
    SearchField(query, { query = it }, "Search units")
    Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
        PickRow("No unit", "For things you count, like 2 lemons", item.unit == null) {
            onEvent(RecipeEditIntent.EditingUnitPicked(null))
            onBack()
        }
        units.forEach { unit ->
            PickRow(unit.name, unit.abbreviation.takeIf { it.isNotBlank() && it != unit.name }, item.unit?.name == unit.name) {
                onEvent(RecipeEditIntent.EditingUnitPicked(unit))
                onBack()
            }
        }
        if (q.isNotEmpty() && state.units.none { it.name.equals(q, true) }) {
            CreateRow(q, "Adds a unit for everyone on your server") {
                onEvent(RecipeEditIntent.EditingUnitCreated(q))
                onBack()
            }
        }
    }
}

@Composable
private fun FoodPicker(state: RecipeEditState, item: EditIngredient.Item, onEvent: (RecipeEditIntent) -> Unit, onBack: () -> Unit) {
    val q = state.foodQuery.trim()
    PickerHeader("Ingredient", onBack)
    SearchField(state.foodQuery, { onEvent(RecipeEditIntent.FoodQueryChanged(it)) }, "Search foods", loading = state.isSearchingFoods)
    Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
        state.foodResults.forEach { food ->
            PickRow(food.name, null, item.food?.name == food.name) {
                onEvent(RecipeEditIntent.EditingFoodPicked(food))
                onBack()
            }
        }
        if (q.isNotEmpty() && state.foodResults.none { it.name.equals(q, true) }) {
            CreateRow(q, "Adds a food for everyone on your server") {
                onEvent(RecipeEditIntent.EditingFoodCreated(q))
                onBack()
            }
        }
    }
}

/** Foods for a substitution. Mealie doesn't create one here; a food it doesn't have goes in the note. */
@Composable
private fun SubstitutePicker(
    state: RecipeEditState,
    item: EditIngredient.Item,
    index: Int,
    onEvent: (RecipeEditIntent) -> Unit,
    onBack: () -> Unit,
) {
    val substitutions = item.substitutions.orEmpty()
    val picked = substitutions.getOrNull(index)?.food
    val taken = substitutions.takenFoods(item.food, index)
    val pick: (EditFood?) -> Unit = {
        onEvent(RecipeEditIntent.EditingSubstitutionFoodPicked(index, it))
        onBack()
    }
    PickerHeader("Substitute food", onBack)
    SearchField(state.foodQuery, { onEvent(RecipeEditIntent.FoodQueryChanged(it)) }, "Search foods", loading = state.isSearchingFoods)
    Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
        PickRow("No food, just the note", null, picked == null) { pick(null) }
        state.foodResults.filter { food -> taken.none { it.sameAs(food) } }.forEach { food ->
            PickRow(food.name, null, picked?.sameAs(food) == true) { pick(food) }
        }
    }
}

@Composable
internal fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, loading: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (loading) {
            { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) }
        } else null,
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
    )
}

// Paste and review

@Composable
private fun PasteSheet(
    state: RecipeEditState,
    text: String,
    onTextChange: (String) -> Unit,
    onEvent: (RecipeEditIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    val wide = LocalEditLayout.current.wide
    val onClose = {
        onTextChange("")
        onDismiss()
    }
    val lines = text.lines().count { it.isNotBlank() }
    // The review takes over once the server has split the lines.
    LaunchedEffect(state.parseReview) { if (state.parseReview != null) onClose() }
    EditBottomSheet(onClose) {
        SheetTitle(
            "Paste ingredients",
            "One per line. Your server splits each into amount, unit and food, and you check them before they’re added.",
        )
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            minLines = 6,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        )
        SheetActions {
            TextButton(onClick = onClose) { Text("Cancel") }
            Button(
                onClick = {
                    if (wide) onEvent(RecipeEditIntent.ReadPaste(text))
                    else {
                        onEvent(CheckIntent.ReadPasted(text))
                        // The text stays, for coming back from checking.
                        onDismiss()
                    }
                },
                enabled = lines > 0 && !state.isParsing && !state.isOffline,
            ) {
                if (state.isParsing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Text("Read $lines ${if (lines == 1) "line" else "lines"}")
            }
        }
    }
}

@Composable
private fun ParseReviewSheet(review: ParseReview, onEvent: (RecipeEditIntent) -> Unit) {
    val match = review.mode == ParseMode.Match
    val count = review.rows.size
    EditBottomSheet(onDismiss = { onEvent(RecipeEditIntent.DismissParsed) }, width = 560.dp) {
        SheetTitle(
            "Check before adding",
            if (match) "Your server split these into amount, unit and food. Check the highlighted ones."
            else "Your server split each line. Check the highlighted ones, then add them to the end of the list.",
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            review.rows.forEachIndexed { index, row ->
                val line = row.line
                val flagged = line.needsCheck && !row.asText
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (flagged) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (flagged) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("“${line.input}”", style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (row.asText) {
                            Hint("Kept as plain text. It won’t scale or group on shopping lists.")
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                line.item.amountText().takeIf { it.isNotBlank() }?.let { Part("Amount", it) }
                                line.item.food?.let { Part(if (line.newFood) "New food" else "Food", it.name, highlight = line.newFood) }
                                line.item.note.takeIf { it.isNotBlank() }?.let { Part("Note", it) }
                            }
                            if (flagged) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                                    Text(
                                        when {
                                            line.newFood -> "New food. Keep as text if it’s not a real ingredient"
                                            line.item.quantity.isBlank() -> "Not sure about the amount"
                                            else -> "Check this one"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        TextButton(
                            onClick = { onEvent(RecipeEditIntent.ToggleParsedAsText(index)) },
                            contentPadding = PaddingValues(horizontal = 0.dp),
                        ) { Text(if (row.asText) "Split it up" else "Keep as text") }
                    }
                }
            }
        }
        SheetActions {
            TextButton(onClick = { onEvent(RecipeEditIntent.DismissParsed) }) { Text(if (match) "Cancel" else "Back") }
            Button(onClick = { onEvent(RecipeEditIntent.ApplyParsed) }, enabled = count > 0) {
                Text(if (match) "Update $count" else "Add $count ${if (count == 1) "ingredient" else "ingredients"}")
            }
        }
    }
}

@Composable
private fun Part(key: String, value: String, highlight: Boolean = false) {
    Surface(
        color = if (highlight) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(key, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

// Steps

@Composable
private fun StepOptionsSheet(
    state: RecipeEditState,
    stepKey: String,
    onEvent: (RecipeEditIntent) -> Unit,
    onClose: () -> Unit,
    onLinks: () -> Unit,
) {
    val steps = state.draft.steps
    val index = steps.indexOfFirst { it.key == stepKey }
    val step = steps.getOrNull(index) ?: return onClose()
    EditBottomSheet(onClose) {
        SheetTitle("Step ${index + 1}")
        StepTimerChips(step, onEvent, Modifier.padding(horizontal = 24.dp))
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        SheetRow(Icons.Outlined.Link, "Ingredients used" + if (step.linkedKeys.isNotEmpty()) " (${step.linkedKeys.size})" else "", onClick = onLinks)
        SheetRow(Icons.AutoMirrored.Outlined.Segment, if (step.isSection) "Remove section heading" else "Start a section here") {
            onEvent(RecipeEditIntent.StepSectionToggled(stepKey))
        }
        SheetRow(Icons.Outlined.ArrowUpward, "Move up", enabled = index > 0) {
            onEvent(RecipeEditIntent.MoveStep(index, index - 1))
        }
        SheetRow(Icons.Outlined.ArrowDownward, "Move down", enabled = index < steps.lastIndex) {
            onEvent(RecipeEditIntent.MoveStep(index, index + 1))
        }
        SheetRow(Icons.Outlined.Delete, "Delete step", destructive = true) {
            onEvent(RecipeEditIntent.DeleteStep(stepKey))
            onClose()
        }
        SheetActions { Button(onClick = onClose) { Text("Done") } }
    }
}

@Composable
private fun StepLinksSheet(state: RecipeEditState, stepKey: String, onEvent: (RecipeEditIntent) -> Unit, onClose: () -> Unit) {
    val index = state.draft.steps.indexOfFirst { it.key == stepKey }
    val step = state.draft.steps.getOrNull(index) ?: return onClose()
    EditBottomSheet(onClose) {
        SheetTitle("Ingredients in step ${index + 1}", step.text.lineSequence().firstOrNull { it.isNotBlank() }?.take(120))
        Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
            StepLinkChecklist(state, step, onEvent)
        }
        Hint("Cook mode shows these with the step.", Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        SheetActions { Button(onClick = onClose) { Text("Done") } }
    }
}

/** The cook-mode timer choices for a step, as filter chips. */
@Composable
internal fun StepTimerChips(step: EditStep, onEvent: (RecipeEditIntent) -> Unit, modifier: Modifier = Modifier) {
    val choices = (TIMER_CHOICES + step.timerMinutes).distinct().sorted()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Timer in cook mode", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.forEach { minutes ->
                FilterChip(
                    selected = step.timerMinutes == minutes,
                    onClick = { onEvent(RecipeEditIntent.StepTimerChanged(step.key, minutes)) },
                    label = { Text(if (minutes == 0) "None" else timerText(minutes)) },
                    leadingIcon = if (step.timerMinutes == minutes) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null,
                )
            }
        }
    }
}

/** A checkbox row per ingredient, ticked when [step] uses it. */
@Composable
internal fun StepLinkChecklist(state: RecipeEditState, step: EditStep, onEvent: (RecipeEditIntent) -> Unit) {
    state.draft.items.forEach { item ->
        val checked = item.key in step.linkedKeys
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { onEvent(RecipeEditIntent.StepLinkToggled(step.key, item.key)) }
                .padding(horizontal = 16.dp),
        ) {
            Checkbox(checked = checked, onCheckedChange = { onEvent(RecipeEditIntent.StepLinkToggled(step.key, item.key)) })
            Text(item.shortLabel(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (!item.isPlainText) Hint(item.amountText())
        }
    }
}
