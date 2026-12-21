package dev.juanrincon.simmerly.recipes.presentation.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.juanrincon.simmerly.core.presentation.StepperPill
import dev.juanrincon.simmerly.recipes.edit.domain.OrganizerKind
import dev.juanrincon.simmerly.recipes.edit.domain.PhotoEdit
import dev.juanrincon.simmerly.recipes.edit.domain.organizers
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditState
import okio.Path.Companion.toPath

@Composable
internal fun EditDetailsTab(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 24.dp),
    ) {
        PhotoBlock(state, onEvent, onOpenSheet)
        NameField(state, onEvent)
        DescriptionField(state, onEvent)
        ServingsSection(state, onEvent)
        TimeSection(state, onEvent, inOneRow = false)
        OrganizeSection(state, onEvent, onOpenSheet)
        OriginalLinkField(state, onEvent)
    }
}

/**
 * The foldable's Details tab: photo, name, description and link on the left; servings, time and
 * organize on the right, each column scrolling on its own.
 */
@Composable
internal fun EditDetailsColumns(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = modifier.padding(horizontal = 24.dp)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
        ) {
            PhotoBlock(state, onEvent, onOpenSheet)
            NameField(state, onEvent)
            DescriptionField(state, onEvent)
            OriginalLinkField(state, onEvent)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
        ) {
            ServingsSection(state, onEvent)
            TimeSection(state, onEvent, inOneRow = true)
            OrganizeSection(state, onEvent, onOpenSheet)
        }
    }
}

/** The desktop's always-visible details column, in the order the recipe card reads. */
@Composable
internal fun EditDetailsAside(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
    ) {
        PhotoBlock(state, onEvent, onOpenSheet)
        NameField(state, onEvent)
        DescriptionField(state, onEvent)
        OriginalLinkField(state, onEvent)
        ServingsSection(state, onEvent)
        TimeSection(state, onEvent, inOneRow = true)
        OrganizeSection(state, onEvent, onOpenSheet)
    }
}

@Composable
private fun NameField(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit) {
    OutlinedTextField(
        value = state.draft.name,
        onValueChange = { onEvent(RecipeEditIntent.NameChanged(it)) },
        label = { Text("Name") },
        isError = state.nameMissing,
        supportingText = if (state.nameMissing) {
            { Text("A recipe needs a name before it can be saved.") }
        } else null,
        trailingIcon = if (state.nameMissing) {
            { Icon(Icons.Outlined.Error, contentDescription = null) }
        } else null,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DescriptionField(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit) {
    OutlinedTextField(
        value = state.draft.description,
        onValueChange = { onEvent(RecipeEditIntent.DescriptionChanged(it)) },
        label = { Text("Description") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        minLines = 3,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun OriginalLinkField(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit) {
    OutlinedTextField(
        value = state.draft.originalUrl,
        onValueChange = { onEvent(RecipeEditIntent.OriginalUrlChanged(it)) },
        label = { Text("Original recipe link") },
        placeholder = { Text("https://") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ServingsSection(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit) {
    val draft = state.draft
    EditSection("Servings and yield") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Servings", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Ingredients scale from this number",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StepperPill(
                label = draft.servings.toString(),
                onDecrease = { onEvent(RecipeEditIntent.ServingsChanged(-1)) },
                onIncrease = { onEvent(RecipeEditIntent.ServingsChanged(1)) },
                decreaseDescription = "One serving fewer",
                increaseDescription = "One serving more",
                canDecrease = draft.servings > 1,
                labelMinWidth = 48.dp,
                labelDescription = "${draft.servings} servings",
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft.yieldQuantity,
                onValueChange = { onEvent(RecipeEditIntent.YieldQuantityChanged(it)) },
                label = { Text("Makes") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.width(104.dp),
            )
            OutlinedTextField(
                value = draft.yieldText,
                onValueChange = { onEvent(RecipeEditIntent.YieldTextChanged(it)) },
                label = { Text("What it makes (optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Prep and cook side by side with total below on a phone; all three in one row when there's room. */
@Composable
private fun TimeSection(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit, inOneRow: Boolean) {
    val draft = state.draft
    EditSection("Time") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeField("Prep", draft.prepTime, { onEvent(RecipeEditIntent.PrepTimeChanged(it)) }, Modifier.weight(1f))
            TimeField("Cook", draft.cookTime, { onEvent(RecipeEditIntent.CookTimeChanged(it)) }, Modifier.weight(1f))
            if (inOneRow) {
                TimeField("Total", draft.totalTime, { onEvent(RecipeEditIntent.TotalTimeChanged(it)) }, Modifier.weight(1f))
            }
        }
        if (!inOneRow) {
            TimeField("Total", draft.totalTime, { onEvent(RecipeEditIntent.TotalTimeChanged(it)) }, Modifier.fillMaxWidth())
        }
        Hint(
            if (inOneRow) "Leave Total empty to use prep plus cook. Fill it in when there’s resting or chilling time."
            else "Leave empty to use prep plus cook. Fill it in when there’s resting or chilling time."
        )
    }
}

@Composable
private fun OrganizeSection(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit, onOpenSheet: (EditSheet) -> Unit) {
    EditSection("Organize") {
        OrganizerKind.entries.forEachIndexed { i, kind ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OrganizerGroup(state, kind, onEvent, onAdd = { onOpenSheet(EditSheet.Organizer(kind)) })
        }
    }
}

@Composable
private fun TimeField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text("e.g. 20 min") },
        singleLine = true,
        modifier = modifier,
    )
}

/**
 * The photo, or a box to add one. On a phone it opens the photo sheet; on the foldable and
 * desktop a menu anchored to the button, and on desktop a picture can be dropped on it too.
 */
@Composable
private fun PhotoBlock(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit, onOpenSheet: (EditSheet) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val layout = LocalEditLayout.current
    val model = photoModel(state)
    var menuOpen by remember { mutableStateOf(false) }
    val onClick = { if (layout.wide) menuOpen = true else onOpenSheet(EditSheet.Photo) }
    val dropModifier = if (layout == EditLayout.Desk && PHOTO_DROP_SUPPORTED) {
        Modifier.photoDropTarget { bytes, extension -> onEvent(RecipeEditIntent.PhotoPicked(bytes, extension)) }
    } else Modifier
    if (model != null) {
        Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp)).background(scheme.surfaceContainerHigh).then(dropModifier)) {
            AsyncImage(
                model = model,
                contentDescription = "Recipe photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(200.dp),
            )
            Box(Modifier.align(Alignment.BottomEnd).padding(12.dp)) {
                FilledTonalButton(onClick = onClick) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Change photo", Modifier.padding(start = 8.dp))
                }
                PhotoMenu(menuOpen, state, onEvent, onOpenSheet, onDismiss = { menuOpen = false })
            }
        }
    } else {
        Box {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(16.dp))
                    .border(1.5.dp, scheme.outline, RoundedCornerShape(16.dp))
                    .then(dropModifier)
                    .clickable(onClick = onClick),
            ) {
                Icon(Icons.Outlined.AddAPhoto, contentDescription = null, tint = scheme.onSurfaceVariant)
                Text("Add a photo", style = MaterialTheme.typography.labelLarge)
                if (layout == EditLayout.Desk && PHOTO_DROP_SUPPORTED) Hint("Choose a file, or drop a picture here")
            }
            PhotoMenu(menuOpen, state, onEvent, onOpenSheet, onDismiss = { menuOpen = false })
        }
    }
}

/** The wide layouts' photo menu: the same choices as the phone's sheet, as a dropdown. */
@Composable
private fun PhotoMenu(
    expanded: Boolean,
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    onOpenSheet: (EditSheet) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!expanded) return
    val canDrop = LocalEditLayout.current == EditLayout.Desk && PHOTO_DROP_SUPPORTED
    val pickers = rememberPhotoPickers(onEvent)
    DropdownMenu(expanded = true, onDismissRequest = onDismiss) {
        pickers.camera?.let { camera ->
            DropdownMenuItem(
                text = { Text("Take a photo") },
                leadingIcon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) },
                onClick = { onDismiss(); camera() },
            )
        }
        DropdownMenuItem(
            text = { Text(if (pickers.camera == null) "Choose a file…" else "Choose from your photos") },
            leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
            onClick = { onDismiss(); pickers.choose() },
        )
        DropdownMenuItem(
            text = { Text("Use a picture from the web") },
            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
            onClick = { onDismiss(); onOpenSheet(EditSheet.PhotoWeb) },
        )
        if (state.hasPhoto) {
            DropdownMenuItem(
                text = { Text("Remove photo", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { onDismiss(); onEvent(RecipeEditIntent.PhotoRemoved) },
            )
        }
        Hint(
            if (canDrop) "You can also drop a picture on the photo. It uploads when you save."
            else "The new photo uploads when you save.",
            Modifier.widthIn(max = 280.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/** What to draw for the photo: a picked file, a web picture, the server's, or nothing. */
internal fun photoModel(state: RecipeEditState): Any? = when (val photo = state.draft.photo) {
    PhotoEdit.Keep -> state.photoUrl
    is PhotoEdit.File -> photo.path.toPath()
    is PhotoEdit.Url -> photo.url
    PhotoEdit.Remove -> null
}

private val OrganizerKind.title: String
    get() = when (this) {
        OrganizerKind.Categories -> "Categories"
        OrganizerKind.Tags -> "Tags"
        OrganizerKind.Tools -> "Tools"
    }

/** "category", "tag", "tool": for "Add a tag" and "Add “X” as a new tag". */
internal val OrganizerKind.one: String
    get() = when (this) {
        OrganizerKind.Categories -> "category"
        OrganizerKind.Tags -> "tag"
        OrganizerKind.Tools -> "tool"
    }

internal val OrganizerKind.label: String get() = title

@Composable
private fun OrganizerGroup(
    state: RecipeEditState,
    kind: OrganizerKind,
    onEvent: (RecipeEditIntent) -> Unit,
    onAdd: () -> Unit,
) {
    val chosen = state.draft.organizers(kind)
    val scheme = MaterialTheme.colorScheme
    val [bg, fg] = when (kind) {
        OrganizerKind.Categories -> scheme.secondaryContainer to scheme.onSecondaryContainer
        OrganizerKind.Tags -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        OrganizerKind.Tools -> scheme.surfaceContainerHigh to scheme.onSurface
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 12.dp)) {
        Text(kind.title, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chosen.forEach { organizer ->
                Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(32.dp).padding(start = 12.dp)) {
                        Text(organizer.name, style = MaterialTheme.typography.labelLarge)
                        IconButton(
                            onClick = { onEvent(RecipeEditIntent.OrganizerRemoved(kind, organizer)) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remove ${organizer.name}", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onAdd,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, scheme.outline),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 8.dp, end = 12.dp),
                modifier = Modifier.height(32.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(if (chosen.isEmpty()) "Add ${kind.one}" else "Add", Modifier.padding(start = 4.dp))
            }
        }
    }
}

/** A titled group of fields, in the design's serif heading. */
@Composable
internal fun EditSection(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            subtitle?.let { Hint(it) }
        }
        content()
    }
}

@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
