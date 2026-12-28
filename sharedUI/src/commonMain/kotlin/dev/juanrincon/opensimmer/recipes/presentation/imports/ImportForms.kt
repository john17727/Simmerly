package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.plainText
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.imports.domain.ExistingRecipe
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportFile
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportLinks
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportAi
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportPhoto
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportSwitch
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import dev.juanrincon.opensimmer.theme.amber
import kotlin.time.Clock
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_add
import opensimmer.shared.generated.resources.common_remove
import opensimmer.shared.generated.resources.import_1_cover
import opensimmer.shared.generated.resources.import_a_page_you_saved_as_html
import opensimmer.shared.generated.resources.import_a_recipe_page_or_a_cooking
import opensimmer.shared.generated.resources.import_a_zip_exported_from_mealie_imports
import opensimmer.shared.generated.resources.import_a_zip_exported_from_mealie_which
import opensimmer.shared.generated.resources.import_add_a_link_first
import opensimmer.shared.generated.resources.import_add_a_photo_first
import opensimmer.shared.generated.resources.import_add_every_page_of_one_recipe
import opensimmer.shared.generated.resources.import_add_to_all_of_them
import opensimmer.shared.generated.resources.import_any_layout_works_page_code_html
import opensimmer.shared.generated.resources.import_any_you_dont_have_yet_are
import opensimmer.shared.generated.resources.import_bring_along
import opensimmer.shared.generated.resources.import_call_it_nanas_lemon_bars_the
import opensimmer.shared.generated.resources.import_categories
import opensimmer.shared.generated.resources.import_category
import opensimmer.shared.generated.resources.import_change
import opensimmer.shared.generated.resources.import_choose_a_file
import opensimmer.shared.generated.resources.import_choose_a_file_first
import opensimmer.shared.generated.resources.import_choose_files
import opensimmer.shared.generated.resources.import_choose_one
import opensimmer.shared.generated.resources.import_choose_photos
import opensimmer.shared.generated.resources.import_clear_link
import opensimmer.shared.generated.resources.import_drop_a_different_file_here_or
import opensimmer.shared.generated.resources.import_drop_a_file_here_or
import opensimmer.shared.generated.resources.import_drop_more_photos_here_or
import opensimmer.shared.generated.resources.import_drop_photos_here_or
import opensimmer.shared.generated.resources.import_import_a_second_copy
import opensimmer.shared.generated.resources.import_import_from_a_file
import opensimmer.shared.generated.resources.import_import_from_a_link
import opensimmer.shared.generated.resources.import_import_from_photos
import opensimmer.shared.generated.resources.import_import_from_text
import opensimmer.shared.generated.resources.import_import_links
import opensimmer.shared.generated.resources.import_import_recipe
import opensimmer.shared.generated.resources.import_import_several_links
import opensimmer.shared.generated.resources.import_leave_it_out
import opensimmer.shared.generated.resources.import_link_to_the_recipe
import opensimmer.shared.generated.resources.import_links_one_per_line
import opensimmer.shared.generated.resources.import_only_the_green_curry_on_page
import opensimmer.shared.generated.resources.import_open_that_recipe
import opensimmer.shared.generated.resources.import_paste
import opensimmer.shared.generated.resources.import_paste_a_pages_html_or_its
import opensimmer.shared.generated.resources.import_paste_a_pages_html_or_json
import opensimmer.shared.generated.resources.import_paste_a_recipe_from_a_message
import opensimmer.shared.generated.resources.import_pdf_word_opendocument_rtf_markdown_plain
import opensimmer.shared.generated.resources.import_photo
import opensimmer.shared.generated.resources.import_read_photos
import opensimmer.shared.generated.resources.import_reading_photos_needs_an_ai_provider
import opensimmer.shared.generated.resources.import_reading_this_kind_of_file_needs
import opensimmer.shared.generated.resources.import_recipe_text
import opensimmer.shared.generated.resources.import_remove_file
import opensimmer.shared.generated.resources.import_remove_photo
import opensimmer.shared.generated.resources.import_save_link_for_later
import opensimmer.shared.generated.resources.import_search_categories
import opensimmer.shared.generated.resources.import_search_tags
import opensimmer.shared.generated.resources.import_opensimmer_cant_reach_your_server_right
import opensimmer.shared.generated.resources.import_tag
import opensimmer.shared.generated.resources.import_tags
import opensimmer.shared.generated.resources.import_take_a_photo
import opensimmer.shared.generated.resources.import_the_sites_categories
import opensimmer.shared.generated.resources.import_the_sites_own_tags_arent_brought
import opensimmer.shared.generated.resources.import_the_sites_tags
import opensimmer.shared.generated.resources.import_was_imported_from_the_same_link
import opensimmer.shared.generated.resources.import_what_you_can_use
import opensimmer.shared.generated.resources.import_you_already_have_from_one_of
import opensimmer.shared.generated.resources.import_you_already_have_this_one
import opensimmer.shared.generated.resources.import_your_server_works_through_the_list

@Composable
internal fun LinkForm(
    state: RecipeImportState,
    onEvent: (RecipeImportIntent) -> Unit,
    onBack: () -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    ImportScaffold(
        title = stringResource(Res.string.import_import_from_a_link),
        onBack = onBack,
        snackbar = snackbar,
        modifier = modifier,
        action = {
            if (state.isOffline) {
                PrimaryAction(
                    stringResource(Res.string.import_save_link_for_later),
                    onClick = { onEvent(RecipeImportIntent.SaveForLaterClicked) },
                    enabled = state.parsedUrl != null,
                    icon = Icons.Outlined.Schedule,
                )
            } else {
                PrimaryAction(
                    if (state.duplicate != null) stringResource(Res.string.import_import_a_second_copy) else stringResource(Res.string.import_import_recipe),
                    onClick = { onEvent(RecipeImportIntent.ImportClicked) },
                    enabled = state.canImport,
                    busy = state.isSending,
                )
            }
        },
    ) {
        if (state.isOffline) {
            ImportBanner(
                icon = Icons.Outlined.CloudOff,
                text = stringResource(Res.string.import_opensimmer_cant_reach_your_server_right),
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SyncedOutlinedTextField(
            value = state.url,
            onValueChange = { onEvent(RecipeImportIntent.UrlChanged(it)) },
            label = { Text(stringResource(Res.string.import_link_to_the_recipe)) },
            placeholder = { Text("https://") },
            supportingText = { Text(stringResource(Res.string.import_a_recipe_page_or_a_cooking)) },
            trailingIcon = {
                if (state.url.isEmpty()) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                val copied = clipboard.getClipEntry()?.plainText()?.trim().orEmpty()
                                onEvent(RecipeImportIntent.UrlChanged(ImportLinks.first(copied) ?: copied.lineSequence().first()))
                            }
                        },
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                        Text(stringResource(Res.string.import_paste))
                    }
                } else {
                    IconButton(onClick = { onEvent(RecipeImportIntent.UrlChanged("")) }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.import_clear_link))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            // The view model ignores it while there's nothing to import.
            onKeyboardAction = { onEvent(RecipeImportIntent.ImportClicked) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        state.duplicate?.let { DuplicateCard(it, onOpen = { onOpenRecipe(it.id) }) }
        Column {
            SectionHeading(stringResource(Res.string.import_bring_along))
            SwitchRow(
                stringResource(Res.string.import_the_sites_tags),
                state.options.includeTags,
                { onEvent(RecipeImportIntent.SwitchToggled(ImportSwitch.Tags)) },
                note = stringResource(Res.string.import_any_you_dont_have_yet_are),
            )
            SwitchRow(
                stringResource(Res.string.import_the_sites_categories),
                state.options.includeCategories,
                { onEvent(RecipeImportIntent.SwitchToggled(ImportSwitch.Categories)) },
            )
        }
    }
}

@Composable
internal fun DuplicateCard(recipe: ExistingRecipe, onOpen: () -> Unit) {
    val [container, content] = amber()
    Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = recipe.image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(MaterialTheme.shapes.small),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(Res.string.import_you_already_have_this_one), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(Res.string.import_was_imported_from_the_same_link, recipe.name, recipe.addedAt.shortDate()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Surface(
                onClick = onOpen,
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(Res.string.import_open_that_recipe), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
            }
        }
    }
}

@Composable
internal fun PhotosForm(
    state: RecipeImportState,
    onEvent: (RecipeImportIntent) -> Unit,
    onBack: () -> Unit,
    onProblem: (String) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val pickers = rememberImportPhotoPickers(onPhotos = { onEvent(RecipeImportIntent.PhotosAdded(it)) }, onProblem = onProblem)
    ImportScaffold(
        title = stringResource(Res.string.import_import_from_photos),
        onBack = onBack,
        snackbar = snackbar,
        modifier = modifier,
        note = { AiNote(state) },
        action = {
            PrimaryAction(
                if (state.photos.isEmpty()) stringResource(Res.string.import_add_a_photo_first) else pluralStringResource(Res.plurals.import_read_photos, state.photos.size, state.photos.size),
                onClick = { onEvent(RecipeImportIntent.ImportClicked) },
                enabled = state.canImport,
                busy = state.isSending,
            )
        },
    ) {
        FormStatus(state)
        if (state.ai.loaded && !state.ai.canReadPhotos) {
            NeedsAiBanner(stringResource(Res.string.import_reading_photos_needs_an_ai_provider))
        }
        FormColumns(
            start = {
                Text(
                    stringResource(Res.string.import_add_every_page_of_one_recipe),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.photos.withIndex().chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { [index, photo] ->
                                PhotoTile(photo, index + 1, onRemove = { onEvent(RecipeImportIntent.PhotoRemoved(photo.key)) }, Modifier.weight(1f))
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    if (DESKTOP_IMPORT) {
                        DropTile(
                            Icons.Outlined.AddPhotoAlternate,
                            if (state.photos.isEmpty()) stringResource(Res.string.import_drop_photos_here_or) else stringResource(Res.string.import_drop_more_photos_here_or),
                            stringResource(Res.string.import_choose_files),
                            pickers.choose,
                        )
                    } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pickers.camera?.let { AddTile(Icons.Outlined.PhotoCamera, stringResource(Res.string.import_take_a_photo), it, Modifier.weight(1f)) }
                        AddTile(Icons.Outlined.PhotoLibrary, stringResource(Res.string.import_choose_photos), pickers.choose, Modifier.weight(1f))
                    }
                }
            },
            end = {
                NoteField(
                    state.note,
                    placeholder = stringResource(Res.string.import_call_it_nanas_lemon_bars_the),
                    onChange = { onEvent(RecipeImportIntent.NoteChanged(it)) },
                )
                AiSwitches(state, onEvent)
            },
        )
    }
}

@Composable
private fun NeedsAiBanner(text: String) {
    ImportBanner(icon = Icons.Outlined.AutoAwesome, text = text, iconTint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PhotoTile(photo: ImportPhoto, number: Int, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.height(150.dp).clip(MaterialTheme.shapes.medium)) {
        AsyncImage(
            model = photo.file.bytes,
            contentDescription = stringResource(Res.string.import_photo, number),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Surface(shape = MaterialTheme.shapes.small, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)) {
            Text(
                if (number == 1) stringResource(Res.string.import_1_cover) else "$number",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd)) {
            Surface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.import_remove_photo, number), modifier = Modifier.padding(5.dp))
            }
        }
    }
}

@Composable
private fun AddTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.heightIn(min = 72.dp)
            .clip(MaterialTheme.shapes.medium)
            .dashedBorder(scheme.outline)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/** A place to drop files on desktop, which also opens the file picker. */
@Composable
internal fun DropTile(icon: ImageVector, text: String, link: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        modifier = modifier.fillMaxWidth().heightIn(min = 96.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(scheme.surfaceContainerLow)
            .dashedBorder(scheme.outline)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Text(
            buildAnnotatedString {
                append("$text ")
                withStyle(SpanStyle(color = scheme.primary, fontWeight = FontWeight.SemiBold)) { append(link) }
            },
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun TextForm(
    state: RecipeImportState,
    onEvent: (RecipeImportIntent) -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    ImportScaffold(
        title = stringResource(Res.string.import_import_from_text),
        onBack = onBack,
        snackbar = snackbar,
        modifier = modifier,
        note = { AiNote(state) },
        action = {
            PrimaryAction(
                stringResource(Res.string.import_import_recipe),
                onClick = { onEvent(RecipeImportIntent.ImportClicked) },
                enabled = state.canImport,
                busy = state.isSending,
            )
        },
    ) {
        FormStatus(state)
        FormColumns(
            startWeight = 1.4f,
            start = {
                SyncedOutlinedTextField(
                    value = state.text,
                    onValueChange = { onEvent(RecipeImportIntent.TextChanged(it)) },
                    label = { Text(stringResource(Res.string.import_recipe_text)) },
                    placeholder = { Text(if (state.ai.enabled) stringResource(Res.string.import_paste_a_recipe_from_a_message) else stringResource(Res.string.import_paste_a_pages_html_or_json)) },
                    supportingText = {
                        Text(
                            if (state.ai.enabled) stringResource(Res.string.import_any_layout_works_page_code_html)
                            else stringResource(Res.string.import_paste_a_pages_html_or_its)
                        )
                    },
                    minLines = if (LocalInImportDialog.current) 14 else 12,
                    maxLines = 16,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            end = if (state.showAiOptions) {
                { AiSwitches(state, onEvent) }
            } else null,
        )
    }
}

@Composable
internal fun FileForm(
    state: RecipeImportState,
    onEvent: (RecipeImportIntent) -> Unit,
    onBack: () -> Unit,
    onProblem: (String) -> Unit,
    snackbar: SnackbarHostState,
    askForFile: Boolean,
    onAsked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pick = rememberImportFilePicker(
        withAi = state.ai.enabled || !state.ai.loaded,
        onFile = { onEvent(RecipeImportIntent.FilePicked(it)) },
        onProblem = onProblem,
    )
    // Coming here means choosing a file, so the picker opens by itself, once.
    LaunchedEffect(Unit) {
        if (askForFile) {
            onAsked()
            if (state.file == null) pick()
        }
    }
    ImportScaffold(
        title = stringResource(Res.string.import_import_from_a_file),
        onBack = onBack,
        snackbar = snackbar,
        modifier = modifier,
        note = { AiNote(state) },
        action = {
            PrimaryAction(
                if (state.file == null) stringResource(Res.string.import_choose_a_file_first) else stringResource(Res.string.import_import_recipe),
                onClick = { onEvent(RecipeImportIntent.ImportClicked) },
                enabled = state.canImport,
                busy = state.isSending,
            )
        },
    ) {
        FormStatus(state)
        val file = state.file
        if (DESKTOP_IMPORT) {
            if (file != null) SourceCard(file.text()) {
                IconButton(onClick = { onEvent(RecipeImportIntent.FileRemoved) }) { Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.import_remove_file)) }
            }
            DropTile(
                Icons.Outlined.UploadFile,
                if (file == null) stringResource(Res.string.import_drop_a_file_here_or) else stringResource(Res.string.import_drop_a_different_file_here_or),
                stringResource(Res.string.import_choose_one),
                pick,
            )
        } else if (file == null) AddTile(Icons.Outlined.UploadFile, stringResource(Res.string.import_choose_a_file), pick, Modifier.fillMaxWidth())
        else SourceCard(file.text()) { TextButton(onClick = pick) { Text(stringResource(Res.string.import_change)) } }
        if (state.needsAi && state.ai.loaded && !state.ai.enabled) {
            NeedsAiBanner(stringResource(Res.string.import_reading_this_kind_of_file_needs))
        }
        if (state.showAiOptions) {
            NoteField(
                state.note,
                placeholder = stringResource(Res.string.import_only_the_green_curry_on_page),
                onChange = { onEvent(RecipeImportIntent.NoteChanged(it)) },
            )
        }
        AiSwitches(state, onEvent)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionHeading(stringResource(Res.string.import_what_you_can_use))
            val lines = if (state.ai.enabled) listOf(
                stringResource(Res.string.import_pdf_word_opendocument_rtf_markdown_plain),
                stringResource(Res.string.import_a_zip_exported_from_mealie_imports),
            ) else listOf(
                stringResource(Res.string.import_a_zip_exported_from_mealie_which),
                stringResource(Res.string.import_a_page_you_saved_as_html),
            )
            lines.forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private enum class OrganizerPick { Tags, Categories }

@Composable
internal fun SeveralForm(
    state: RecipeImportState,
    onEvent: (RecipeImportIntent) -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    var picking by rememberSaveable { mutableStateOf<OrganizerPick?>(null) }
    when (picking) {
        OrganizerPick.Tags -> OrganizerPickerSheet(
            stringResource(Res.string.import_tags), stringResource(Res.string.import_search_tags), state.tagOptions, state.tags,
            onToggle = { onEvent(RecipeImportIntent.TagToggled(it)) },
            onDismiss = { picking = null },
        )
        OrganizerPick.Categories -> OrganizerPickerSheet(
            stringResource(Res.string.import_categories), stringResource(Res.string.import_search_categories), state.categoryOptions, state.categories,
            onToggle = { onEvent(RecipeImportIntent.CategoryToggled(it)) },
            onDismiss = { picking = null },
        )
        null -> Unit
    }
    val links = state.parsedLinks.size
    ImportScaffold(
        title = stringResource(Res.string.import_import_several_links),
        onBack = onBack,
        snackbar = snackbar,
        modifier = modifier,
        note = { FooterNote(Icons.Outlined.CloudDone, stringResource(Res.string.import_your_server_works_through_the_list)) },
        action = {
            PrimaryAction(
                if (links == 0) stringResource(Res.string.import_add_a_link_first) else pluralStringResource(Res.plurals.import_import_links, links, links),
                onClick = { onEvent(RecipeImportIntent.ImportClicked) },
                enabled = state.canImport,
                busy = state.isSending,
            )
        },
    ) {
        FormStatus(state)
        FormColumns(
            startWeight = 1.4f,
            start = {
                SyncedOutlinedTextField(
                    value = state.links,
                    onValueChange = { onEvent(RecipeImportIntent.LinksChanged(it)) },
                    label = { Text(stringResource(Res.string.import_links_one_per_line)) },
                    minLines = if (LocalInImportDialog.current) 11 else 8,
                    maxLines = 12,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    // Turning autocorrect off isn't enough: only on an address field do keyboards leave site names alone.
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            end = {
                val [amberContainer, amberContent] = amber()
                state.duplicates.forEach { [url, recipe] ->
                    ImportBanner(
                        icon = Icons.Outlined.ContentCopy,
                        text = stringResource(Res.string.import_you_already_have_from_one_of, recipe.name),
                        container = amberContainer,
                        content = amberContent,
                        action = {
                            TextButton(onClick = { onEvent(RecipeImportIntent.LinkRemoved(url)) }) { Text(stringResource(Res.string.import_leave_it_out), color = amberContent) }
                        },
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(stringResource(Res.string.import_add_to_all_of_them))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.tags.forEach { tag -> ChosenChip(tag) { onEvent(RecipeImportIntent.TagToggled(tag)) } }
                        state.categories.forEach { category -> ChosenChip(category) { onEvent(RecipeImportIntent.CategoryToggled(category)) } }
                        AddChip(stringResource(Res.string.import_tag)) { picking = OrganizerPick.Tags }
                        AddChip(stringResource(Res.string.import_category)) { picking = OrganizerPick.Categories }
                    }
                    SmallText(stringResource(Res.string.import_the_sites_own_tags_arent_brought))
                }
            },
        )
    }
}

@Composable
private fun ChosenChip(organizer: Organizer, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(organizer.name) },
        trailingIcon = { Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.common_remove), modifier = Modifier.size(18.dp)) },
    )
}

@Composable
private fun AddChip(label: String, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Default.Add, contentDescription = stringResource(Res.string.common_add), modifier = Modifier.size(18.dp)) },
    )
}

// Previews

private val PreviewAi = ImportAi(loaded = true, enabled = true, canReadPhotos = true, provider = "OpenAI", photoProvider = "OpenAI")

@Composable
private fun FormPreview(state: RecipeImportState) = OpenSimmerTheme {
    ImportForm(state, onEvent = {}, onBack = {}, onOpenRecipe = {})
}

@Preview
@Composable
private fun DuplicateLinkPreview() {
    val url = "https://www.example.com/beef-and-broccoli"
    FormPreview(RecipeImportState(url = url, existing = mapOf(url to ExistingRecipe("1", "Beef and Broccoli", "", Clock.System.now()))))
}

@Preview
@Composable
private fun OfflineLinkPreview() = FormPreview(RecipeImportState(url = "https://www.example.com/noodles", isOffline = true))

@Preview
@Composable
private fun PhotosPreview() = FormPreview(
    RecipeImportState(
        way = ImportWay.Photos,
        photos = List(3) { ImportPhoto(it.toLong(), ImportFile("page.jpg", ByteArray(0))) },
        ai = PreviewAi,
        language = "English",
    )
)

@Preview
@Composable
private fun FilePreview() = FormPreview(
    RecipeImportState(way = ImportWay.File, file = ImportFile("Thai curries.pdf", ByteArray(1_200_000)), ai = PreviewAi, language = "English")
)

@Preview
@Composable
private fun SeveralPreview() = FormPreview(
    RecipeImportState(way = ImportWay.Several, links = "https://www.example.com/miso-salmon\nhttps://www.example.com/shakshuka")
)
