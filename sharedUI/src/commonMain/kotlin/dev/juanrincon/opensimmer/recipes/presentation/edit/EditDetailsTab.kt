package dev.juanrincon.opensimmer.recipes.presentation.edit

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
import dev.juanrincon.opensimmer.core.presentation.StepperPill
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.recipes.edit.domain.OrganizerKind
import dev.juanrincon.opensimmer.recipes.edit.domain.PhotoEdit
import dev.juanrincon.opensimmer.recipes.edit.domain.organizers
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditState
import okio.Path.Companion.toPath
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_add
import opensimmer.shared.generated.resources.common_servings
import opensimmer.shared.generated.resources.common_servings_text
import opensimmer.shared.generated.resources.edit_a_recipe_needs_a_name_before
import opensimmer.shared.generated.resources.edit_add_a_photo
import opensimmer.shared.generated.resources.edit_add_as_new_category
import opensimmer.shared.generated.resources.edit_add_as_new_tag
import opensimmer.shared.generated.resources.edit_add_as_new_tool
import opensimmer.shared.generated.resources.edit_add_category
import opensimmer.shared.generated.resources.edit_add_tag
import opensimmer.shared.generated.resources.edit_add_tool
import opensimmer.shared.generated.resources.edit_categories
import opensimmer.shared.generated.resources.edit_change_photo
import opensimmer.shared.generated.resources.edit_choose_a_file
import opensimmer.shared.generated.resources.edit_choose_a_file_or_drop_a
import opensimmer.shared.generated.resources.edit_choose_from_your_photos
import opensimmer.shared.generated.resources.edit_cook
import opensimmer.shared.generated.resources.edit_description
import opensimmer.shared.generated.resources.edit_e_g_20_min
import opensimmer.shared.generated.resources.edit_ingredients_scale_from_this_number
import opensimmer.shared.generated.resources.edit_leave_empty_to_use_prep_plus
import opensimmer.shared.generated.resources.edit_leave_total_empty_to_use_prep
import opensimmer.shared.generated.resources.edit_makes
import opensimmer.shared.generated.resources.edit_name
import opensimmer.shared.generated.resources.edit_one_serving_fewer
import opensimmer.shared.generated.resources.edit_one_serving_more
import opensimmer.shared.generated.resources.edit_organize
import opensimmer.shared.generated.resources.edit_original_recipe_link
import opensimmer.shared.generated.resources.edit_prep
import opensimmer.shared.generated.resources.edit_recipe_photo
import opensimmer.shared.generated.resources.edit_remove
import opensimmer.shared.generated.resources.edit_remove_photo
import opensimmer.shared.generated.resources.edit_servings_and_yield
import opensimmer.shared.generated.resources.edit_tags
import opensimmer.shared.generated.resources.edit_take_a_photo
import opensimmer.shared.generated.resources.edit_the_new_photo_uploads_when_you
import opensimmer.shared.generated.resources.edit_time
import opensimmer.shared.generated.resources.edit_tools
import opensimmer.shared.generated.resources.edit_total
import opensimmer.shared.generated.resources.edit_use_a_picture_from_the_web
import opensimmer.shared.generated.resources.edit_what_it_makes_optional
import opensimmer.shared.generated.resources.edit_you_can_also_drop_a_picture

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
    SyncedOutlinedTextField(
        value = state.draft.name,
        onValueChange = { onEvent(RecipeEditIntent.NameChanged(it)) },
        label = { Text(stringResource(Res.string.edit_name)) },
        isError = state.nameMissing,
        supportingText = if (state.nameMissing) {
            { Text(stringResource(Res.string.edit_a_recipe_needs_a_name_before)) }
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
    SyncedOutlinedTextField(
        value = state.draft.description,
        onValueChange = { onEvent(RecipeEditIntent.DescriptionChanged(it)) },
        label = { Text(stringResource(Res.string.edit_description)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        minLines = 3,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun OriginalLinkField(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit) {
    SyncedOutlinedTextField(
        value = state.draft.originalUrl,
        onValueChange = { onEvent(RecipeEditIntent.OriginalUrlChanged(it)) },
        label = { Text(stringResource(Res.string.edit_original_recipe_link)) },
        placeholder = { Text("https://") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ServingsSection(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit) {
    val draft = state.draft
    EditSection(stringResource(Res.string.edit_servings_and_yield)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.common_servings_text), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(Res.string.edit_ingredients_scale_from_this_number),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StepperPill(
                label = draft.servings.toString(),
                onDecrease = { onEvent(RecipeEditIntent.ServingsChanged(-1)) },
                onIncrease = { onEvent(RecipeEditIntent.ServingsChanged(1)) },
                decreaseDescription = stringResource(Res.string.edit_one_serving_fewer),
                increaseDescription = stringResource(Res.string.edit_one_serving_more),
                canDecrease = draft.servings > 1,
                labelMinWidth = 48.dp,
                labelDescription = pluralStringResource(Res.plurals.common_servings, if (draft.servings.toString() == "1") 1 else 2, draft.servings),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SyncedOutlinedTextField(
                value = draft.yieldQuantity,
                onValueChange = { onEvent(RecipeEditIntent.YieldQuantityChanged(it)) },
                label = { Text(stringResource(Res.string.edit_makes)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.width(104.dp),
            )
            SyncedOutlinedTextField(
                value = draft.yieldText,
                onValueChange = { onEvent(RecipeEditIntent.YieldTextChanged(it)) },
                label = { Text(stringResource(Res.string.edit_what_it_makes_optional)) },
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
    EditSection(stringResource(Res.string.edit_time)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeField(stringResource(Res.string.edit_prep), draft.prepTime, { onEvent(RecipeEditIntent.PrepTimeChanged(it)) }, Modifier.weight(1f))
            TimeField(stringResource(Res.string.edit_cook), draft.cookTime, { onEvent(RecipeEditIntent.CookTimeChanged(it)) }, Modifier.weight(1f))
            if (inOneRow) {
                TimeField(stringResource(Res.string.edit_total), draft.totalTime, { onEvent(RecipeEditIntent.TotalTimeChanged(it)) }, Modifier.weight(1f))
            }
        }
        if (!inOneRow) {
            TimeField(stringResource(Res.string.edit_total), draft.totalTime, { onEvent(RecipeEditIntent.TotalTimeChanged(it)) }, Modifier.fillMaxWidth())
        }
        Hint(
            if (inOneRow) stringResource(Res.string.edit_leave_total_empty_to_use_prep)
            else stringResource(Res.string.edit_leave_empty_to_use_prep_plus)
        )
    }
}

@Composable
private fun OrganizeSection(state: RecipeEditState, onEvent: (RecipeEditIntent) -> Unit, onOpenSheet: (EditSheet) -> Unit) {
    EditSection(stringResource(Res.string.edit_organize)) {
        OrganizerKind.entries.forEachIndexed { i, kind ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OrganizerGroup(state, kind, onEvent, onAdd = { onOpenSheet(EditSheet.Organizer(kind)) })
        }
    }
}

@Composable
private fun TimeField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    SyncedOutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(stringResource(Res.string.edit_e_g_20_min)) },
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
                contentDescription = stringResource(Res.string.edit_recipe_photo),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(200.dp),
            )
            Box(Modifier.align(Alignment.BottomEnd).padding(12.dp)) {
                FilledTonalButton(onClick = onClick) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(Res.string.edit_change_photo), Modifier.padding(start = 8.dp))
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
                Text(stringResource(Res.string.edit_add_a_photo), style = MaterialTheme.typography.labelLarge)
                if (layout == EditLayout.Desk && PHOTO_DROP_SUPPORTED) Hint(stringResource(Res.string.edit_choose_a_file_or_drop_a))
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
                text = { Text(stringResource(Res.string.edit_take_a_photo)) },
                leadingIcon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) },
                onClick = { onDismiss(); camera() },
            )
        }
        DropdownMenuItem(
            text = { Text(if (pickers.camera == null) stringResource(Res.string.edit_choose_a_file) else stringResource(Res.string.edit_choose_from_your_photos)) },
            leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
            onClick = { onDismiss(); pickers.choose() },
        )
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.edit_use_a_picture_from_the_web)) },
            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
            onClick = { onDismiss(); onOpenSheet(EditSheet.PhotoWeb) },
        )
        if (state.hasPhoto) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.edit_remove_photo), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { onDismiss(); onEvent(RecipeEditIntent.PhotoRemoved) },
            )
        }
        Hint(
            if (canDrop) stringResource(Res.string.edit_you_can_also_drop_a_picture)
            else stringResource(Res.string.edit_the_new_photo_uploads_when_you),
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
    @Composable get() = when (this) {
        OrganizerKind.Categories -> stringResource(Res.string.edit_categories)
        OrganizerKind.Tags -> stringResource(Res.string.edit_tags)
        OrganizerKind.Tools -> stringResource(Res.string.edit_tools)
    }

/** "Add category", "Add tag" or "Add tool". */
private val OrganizerKind.addLabel: String
    @Composable get() = when (this) {
        OrganizerKind.Categories -> stringResource(Res.string.edit_add_category)
        OrganizerKind.Tags -> stringResource(Res.string.edit_add_tag)
        OrganizerKind.Tools -> stringResource(Res.string.edit_add_tool)
    }

/** "Add “X” as a new tag". */
@Composable
internal fun OrganizerKind.addAsNewLabel(name: String): String = when (this) {
    OrganizerKind.Categories -> stringResource(Res.string.edit_add_as_new_category, name)
    OrganizerKind.Tags -> stringResource(Res.string.edit_add_as_new_tag, name)
    OrganizerKind.Tools -> stringResource(Res.string.edit_add_as_new_tool, name)
}

internal val OrganizerKind.label: String @Composable get() = title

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
                            Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.edit_remove, organizer.name), modifier = Modifier.size(16.dp))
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
                Text(if (chosen.isEmpty()) kind.addLabel else stringResource(Res.string.common_add), Modifier.padding(start = 4.dp))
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
