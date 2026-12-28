package dev.juanrincon.opensimmer.recipes.presentation.imports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.navigation.isRecipeLibraryWidth
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportJob
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportAi
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_done
import opensimmer.shared.generated.resources.import_a_cookbook_page_a_recipe_card
import opensimmer.shared.generated.resources.import_a_recipe_page_or_a_cooking_video
import opensimmer.shared.generated.resources.import_a_zip_saved_from_another_mealie
import opensimmer.shared.generated.resources.import_bring_over_a_whole_list_at
import opensimmer.shared.generated.resources.import_dont_import
import opensimmer.shared.generated.resources.import_from_a_file
import opensimmer.shared.generated.resources.import_from_a_link
import opensimmer.shared.generated.resources.import_from_a_mealie_export
import opensimmer.shared.generated.resources.import_from_page_code
import opensimmer.shared.generated.resources.import_from_photos
import opensimmer.shared.generated.resources.import_from_text
import opensimmer.shared.generated.resources.import_html_or_json_you_copied_from
import opensimmer.shared.generated.resources.import_import_a_recipe
import opensimmer.shared.generated.resources.import_needs_ai
import opensimmer.shared.generated.resources.import_needs_ai_ask_admin
import opensimmer.shared.generated.resources.import_nothing_matches
import opensimmer.shared.generated.resources.import_paste_copied_link
import opensimmer.shared.generated.resources.import_paste_it_from_a_message_or
import opensimmer.shared.generated.resources.import_pdf_word_or_a_mealie_export
import opensimmer.shared.generated.resources.import_reading_a_recipe_in_your_browser
import opensimmer.shared.generated.resources.import_set_up_ai
import opensimmer.shared.generated.resources.import_several_links
import opensimmer.shared.generated.resources.import_there_are_none_on_your_server
import opensimmer.shared.generated.resources.import_theres_no_link_in_what_you_copied
import opensimmer.shared.generated.resources.import_these_import_the_next_time_opensimmer
import opensimmer.shared.generated.resources.import_waiting_to_import

/** A bottom sheet on a phone, and a dialog on wide windows, where a sheet would sit far from what opened it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportBottomSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val body = @Composable { columnModifier: Modifier ->
        Column(columnModifier.padding(bottom = 16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp).semantics { heading() },
            )
            content()
        }
    }
    if (isRecipeLibraryWidth()) {
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.padding(24.dp).widthIn(max = 480.dp).fillMaxWidth(),
            ) { body(Modifier.padding(top = 24.dp)) }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        ) { body(Modifier.navigationBarsPadding()) }
    }
}

/** "Import a recipe": every way in that works with this group's AI settings. */
@Composable
internal fun ImportWaysSheet(
    ai: ImportAi,
    onDismiss: () -> Unit,
    onPick: (way: ImportWay, url: String?) -> Unit,
    onSetUpAi: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var nothingCopied by remember { mutableStateOf(false) }
    ImportBottomSheet(stringResource(Res.string.import_import_a_recipe), onDismiss) {
        ImportWays(
            ai = ai,
            nothingCopied = nothingCopied,
            onPaste = {
                scope.launch {
                    val link = clipboard.copiedLink()
                    if (link == null) nothingCopied = true else onPick(ImportWay.Link, link)
                }
            },
            onPick = { onPick(it, null) },
            onSetUpAi = onSetUpAi,
        )
    }
}

@Composable
private fun ImportWays(
    ai: ImportAi,
    nothingCopied: Boolean,
    onPaste: () -> Unit,
    onPick: (ImportWay) -> Unit,
    onSetUpAi: () -> Unit,
) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        ) {
            PrimaryAction(stringResource(Res.string.import_paste_copied_link), onPaste, icon = Icons.Outlined.ContentPaste)
            if (nothingCopied) SmallText(stringResource(Res.string.import_theres_no_link_in_what_you_copied))
        }
        ImportWayRows(ai, onPick)
        val bannerPadding = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
        if (ai.needsSetUp) SetUpAiBanner(ai, onSetUpAi, bannerPadding) else ShareTip(bannerPadding)
    }
}

/** Known to have no AI provider, which half the ways in need. */
internal val ImportAi.needsSetUp: Boolean get() = loaded && !enabled

@Composable
internal fun ImportWayRows(ai: ImportAi, onPick: (ImportWay) -> Unit) {
    WayRow(Icons.Outlined.Link, stringResource(Res.string.import_from_a_link), stringResource(Res.string.import_a_recipe_page_or_a_cooking_video)) { onPick(ImportWay.Link) }
    if (ai.enabled) {
        if (ai.canReadPhotos) {
            val icon = if (DESKTOP_IMPORT) Icons.Outlined.PhotoLibrary else Icons.Outlined.PhotoCamera
            WayRow(icon, stringResource(Res.string.import_from_photos), stringResource(Res.string.import_a_cookbook_page_a_recipe_card)) { onPick(ImportWay.Photos) }
        }
        WayRow(Icons.AutoMirrored.Outlined.Notes, stringResource(Res.string.import_from_text), stringResource(Res.string.import_paste_it_from_a_message_or)) { onPick(ImportWay.Text) }
        WayRow(Icons.Outlined.Description, stringResource(Res.string.import_from_a_file), stringResource(Res.string.import_pdf_word_or_a_mealie_export)) { onPick(ImportWay.File) }
    } else {
        WayRow(Icons.Outlined.Code, stringResource(Res.string.import_from_page_code), stringResource(Res.string.import_html_or_json_you_copied_from)) { onPick(ImportWay.Text) }
        WayRow(Icons.Outlined.FolderZip, stringResource(Res.string.import_from_a_mealie_export), stringResource(Res.string.import_a_zip_saved_from_another_mealie)) { onPick(ImportWay.File) }
    }
    WayRow(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(Res.string.import_several_links), stringResource(Res.string.import_bring_over_a_whole_list_at)) { onPick(ImportWay.Several) }
}

/** Points out the quickest way in on Android, which starts outside the app. */
@Composable
internal fun ShareTip(modifier: Modifier = Modifier) {
    ImportBanner(
        icon = Icons.Outlined.Share,
        text = stringResource(Res.string.import_reading_a_recipe_in_your_browser),
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
internal fun SetUpAiBanner(ai: ImportAi, onSetUpAi: () -> Unit, modifier: Modifier = Modifier) {
    ImportBanner(
        icon = Icons.Outlined.AutoAwesome,
        text = if (ai.canSetUp) stringResource(Res.string.import_needs_ai)
        else stringResource(Res.string.import_needs_ai_ask_admin),
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
        action = if (ai.canSetUp) {
            { TextButton(onClick = onSetUpAi) { Text(stringResource(Res.string.import_set_up_ai)) } }
        } else null,
    )
}

@Composable
internal fun WayRow(
    icon: ImageVector,
    title: String,
    sub: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    ListItem(
        onClick = onClick,
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        supportingContent = { Text(sub, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.padding(horizontal = 8.dp),
    ) { Text(title, fontWeight = FontWeight.Medium) }
}

/** The links kept while the server was out of reach, to look at or drop. */
@Composable
internal fun WaitingLinksSheet(
    waiting: List<ImportJob>,
    onOpen: (ImportJob) -> Unit,
    onRemove: (ImportJob) -> Unit,
    onDismiss: () -> Unit,
) {
    ImportBottomSheet(stringResource(Res.string.import_waiting_to_import), onDismiss) {
        SmallText(
            stringResource(Res.string.import_these_import_the_next_time_opensimmer),
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        Column(Modifier.verticalScroll(rememberScrollState())) {
            waiting.forEach { job ->
                val source = job.source.text()
                ListItem(
                    onClick = { onOpen(job) },
                    supportingContent = { Text(source.sub, maxLines = 1) },
                    trailingContent = {
                        IconButton(onClick = { onRemove(job) }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.import_dont_import, source.sub))
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) { Text(source.title) }
            }
        }
    }
}

/** Tags or categories to put on every recipe in a list of links. */
@Composable
internal fun OrganizerPickerSheet(
    title: String,
    searchLabel: String,
    options: List<Organizer>,
    chosen: List<Organizer>,
    onToggle: (Organizer) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val shown = options.filter { it.name.contains(query.trim(), ignoreCase = true) }
    ImportBottomSheet(title, onDismiss) {
        SyncedOutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(searchLabel) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        )
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
            if (shown.isEmpty()) {
                SmallText(
                    if (options.isEmpty()) stringResource(Res.string.import_there_are_none_on_your_server) else stringResource(Res.string.import_nothing_matches),
                    Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }
            shown.forEach { option ->
                val checked = chosen.any { it.id == option.id }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle(option) })
                        .heightIn(min = 48.dp).padding(horizontal = 24.dp),
                ) {
                    Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(end = 16.dp).size(24.dp))
                    Text(option.name, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Button(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(horizontal = 24.dp, vertical = 8.dp)) { Text(stringResource(Res.string.common_done)) }
    }
}

@Preview
@Composable
private fun ImportWaysPreview() {
    OpenSimmerTheme {
        ImportWays(ImportAi(loaded = true, enabled = true, canReadPhotos = true), false, {}, {}, {})
    }
}

@Preview
@Composable
private fun ImportWaysWithoutAiPreview() {
    OpenSimmerTheme {
        ImportWays(ImportAi(loaded = true, canSetUp = true), false, {}, {}, {})
    }
}
