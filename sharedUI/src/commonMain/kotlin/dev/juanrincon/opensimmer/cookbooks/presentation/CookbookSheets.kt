package dev.juanrincon.opensimmer.cookbooks.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookIntent
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookState
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_cancel
import opensimmer.shared.generated.resources.common_delete
import opensimmer.shared.generated.resources.common_save
import opensimmer.shared.generated.resources.cookbooks_anyone_with_the_link_can_browse
import opensimmer.shared.generated.resources.cookbooks_built_in_mealie_with_an_or
import opensimmer.shared.generated.resources.cookbooks_change_filters
import opensimmer.shared.generated.resources.cookbooks_copy_public_link
import opensimmer.shared.generated.resources.cookbooks_delete
import opensimmer.shared.generated.resources.cookbooks_delete_cookbook
import opensimmer.shared.generated.resources.cookbooks_description_optional
import opensimmer.shared.generated.resources.cookbooks_edit_cookbook
import opensimmer.shared.generated.resources.cookbooks_edit_filters_in_mealie
import opensimmer.shared.generated.resources.cookbooks_edit_name_and_details
import opensimmer.shared.generated.resources.cookbooks_make_a_copy_for_my_household
import opensimmer.shared.generated.resources.cookbooks_name
import opensimmer.shared.generated.resources.cookbooks_needs_your_server
import opensimmer.shared.generated.resources.cookbooks_public
import opensimmer.shared.generated.resources.cookbooks_public_link
import opensimmer.shared.generated.resources.cookbooks_reorder_cookbooks
import opensimmer.shared.generated.resources.cookbooks_set_up_in_mealie
import opensimmer.shared.generated.resources.cookbooks_shows
import opensimmer.shared.generated.resources.cookbooks_today_new_ones_that_match_join
import opensimmer.shared.generated.resources.cookbooks_whats_in_it_in_a_line
import opensimmer.shared.generated.resources.cookbooks_your_recipes_stay_where_they_are

@Composable
internal fun CookbookSheets(
    sheet: CookbookSheet?,
    cookbook: Cookbook,
    state: CookbookState,
    listState: RecipeListState,
    onEvent: (CookbookIntent) -> Unit,
    onChangeFilters: () -> Unit,
    onReorder: () -> Unit,
    onOpenSheet: (CookbookSheet) -> Unit,
    onDismiss: () -> Unit,
    /** Foldable and desktop: Edit is a centered dialog, and the menu is anchored elsewhere. */
    asDialogs: Boolean = false,
) {
    when (sheet) {
        null -> Unit
        CookbookSheet.Menu -> MenuSheet(
            cookbook = cookbook,
            offline = listState.offline,
            onEdit = { onOpenSheet(CookbookSheet.Edit) },
            onChangeFilters = {
                onDismiss()
                if (cookbook.isAdvanced) onEvent(CookbookIntent.OnEditInMealie) else onChangeFilters()
            },
            onReorder = {
                onDismiss()
                onReorder()
            },
            onCopyLink = {
                onDismiss()
                onEvent(CookbookIntent.OnCopyPublicLink)
            },
            onCopy = {
                onDismiss()
                onEvent(CookbookIntent.OnCopy)
            },
            onDelete = { onOpenSheet(CookbookSheet.Delete) },
            onDismiss = onDismiss,
        )
        CookbookSheet.Edit -> EditSheet(
            asDialog = asDialogs,
            cookbook = cookbook,
            listState = listState,
            isSaving = state.isSaving,
            onSave = { name, description, public ->
                onEvent(CookbookIntent.OnSaveDetails(name, description, public))
                onDismiss()
            },
            onChangeFilters = {
                onDismiss()
                onChangeFilters()
            },
            onEditInMealie = { onEvent(CookbookIntent.OnEditInMealie) },
            onDismiss = onDismiss,
        )
        CookbookSheet.Delete -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(Res.string.cookbooks_delete, cookbook.name)) },
            text = { Text(stringResource(Res.string.cookbooks_your_recipes_stay_where_they_are)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDismiss()
                        onEvent(CookbookIntent.OnDelete)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text(stringResource(Res.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CookbookSheetFrame(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.navigationBarsPadding().imePadding(), content = content)
    }
}

/** The ⋮ menu. Other households' cookbooks can only be copied or shared. */
@Composable
private fun MenuSheet(
    cookbook: Cookbook,
    offline: Boolean,
    onEdit: () -> Unit,
    onChangeFilters: () -> Unit,
    onReorder: () -> Unit,
    onCopyLink: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    CookbookSheetFrame(onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp)) {
            Text(cookbook.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(
                listOf(recipeCount(cookbook.total), if (cookbook.public) stringResource(Res.string.cookbooks_public) else "").filter { it.isNotEmpty() }.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!cookbook.isMine) {
            Text(
                otherHouseholdNote(cookbook),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.tertiaryContainer)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        cookbookActions(cookbook, offline, onEdit, onChangeFilters, onReorder, onCopyLink, onCopy, onDelete).forEach {
            MenuRow(it.label, it.icon, it.onClick, sub = it.sub, enabled = it.enabled, danger = it.danger)
        }
        Spacer(Modifier.padding(bottom = 8.dp))
    }
}

@Composable
internal fun otherHouseholdNote(cookbook: Cookbook): String = CookbookText.otherHouseholdNote(cookbook).asString()

/** One thing the cookbook menu can do. */
internal data class CookbookAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val sub: String? = null,
    val enabled: Boolean = true,
    val danger: Boolean = false,
)

/** The menu's actions: other households' cookbooks can only be copied or shared. */
@Composable internal fun cookbookActions(
    cookbook: Cookbook,
    offline: Boolean,
    onEdit: () -> Unit,
    onChangeFilters: () -> Unit,
    onReorder: () -> Unit,
    onCopyLink: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
): List<CookbookAction> {
    val needsServer = if (offline) stringResource(Res.string.cookbooks_needs_your_server) else null
    return if (!cookbook.isMine) {
        listOfNotNull(
            CookbookAction(stringResource(Res.string.cookbooks_make_a_copy_for_my_household), Icons.Rounded.ContentCopy, onCopy, sub = needsServer, enabled = !offline),
            if (cookbook.public) CookbookAction(stringResource(Res.string.cookbooks_copy_public_link), Icons.Rounded.Link, onCopyLink, sub = needsServer, enabled = !offline) else null,
        )
    } else {
        listOfNotNull(
            CookbookAction(stringResource(Res.string.cookbooks_edit_name_and_details), Icons.Rounded.Edit, onEdit, sub = needsServer, enabled = !offline),
            CookbookAction(
                stringResource(Res.string.cookbooks_change_filters),
                Icons.Rounded.Tune,
                onChangeFilters,
                sub = needsServer ?: if (cookbook.isAdvanced) stringResource(Res.string.cookbooks_set_up_in_mealie) else null,
                enabled = !offline,
            ),
            CookbookAction(stringResource(Res.string.cookbooks_reorder_cookbooks), Icons.Rounded.SwapVert, onReorder, sub = needsServer, enabled = !offline),
            if (cookbook.public) CookbookAction(stringResource(Res.string.cookbooks_copy_public_link), Icons.Rounded.Link, onCopyLink, sub = needsServer, enabled = !offline) else null,
            CookbookAction(stringResource(Res.string.cookbooks_delete_cookbook), Icons.Rounded.Delete, onDelete, sub = needsServer, enabled = !offline, danger = true),
        )
    }
}

/** The ⋮ menu as a dropdown anchored to its button, for the foldable and desktop library. */
@Composable
internal fun CookbookMoreMenu(
    expanded: Boolean,
    cookbook: Cookbook,
    offline: Boolean,
    onEdit: () -> Unit,
    onChangeFilters: () -> Unit,
    onReorder: () -> Unit,
    onCopyLink: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Column(Modifier.width(300.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(cookbook.name, style = MaterialTheme.typography.titleSmall)
            Text(
                listOf(recipeCount(cookbook.total), if (cookbook.public) stringResource(Res.string.cookbooks_public) else "").filter { it.isNotEmpty() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            if (!cookbook.isMine) {
                Text(
                    otherHouseholdNote(cookbook),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onTertiaryContainer,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(colors.tertiaryContainer)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
        val close = { action: () -> Unit -> { onDismiss(); action() } }
        cookbookActions(cookbook, offline, close(onEdit), close(onChangeFilters), close(onReorder), close(onCopyLink), close(onCopy), close(onDelete))
            .forEach { action ->
                val tint = if (action.danger) colors.error else colors.onSurface
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(action.label, color = if (action.enabled) tint else tint.copy(alpha = 0.38f))
                            action.sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
                        }
                    },
                    leadingIcon = {
                        Icon(action.icon, contentDescription = null, tint = if (action.danger) colors.error else colors.onSurfaceVariant)
                    },
                    enabled = action.enabled,
                    onClick = action.onClick,
                )
            }
    }
}

@Composable
private fun MenuRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    sub: String? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    ListItem(
        onClick = onClick,
        enabled = enabled,
        leadingContent = { Icon(icon, contentDescription = null) },
        supportingContent = sub?.let { { Text(it) } },
        colors = ListItemDefaults.colors(
            containerColor = colors.surfaceContainerLow,
            contentColor = if (danger) colors.error else colors.onSurface,
            leadingContentColor = if (danger) colors.error else colors.onSurfaceVariant,
        ),
    ) {
        Text(label)
    }
}

@Composable
private fun EditSheet(
    asDialog: Boolean,
    cookbook: Cookbook,
    listState: RecipeListState,
    isSaving: Boolean,
    onSave: (name: String, description: String, public: Boolean) -> Unit,
    onChangeFilters: () -> Unit,
    onEditInMealie: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(cookbook.name) }
    var description by rememberSaveable { mutableStateOf(cookbook.description) }
    var public by rememberSaveable { mutableStateOf(cookbook.public) }
    val fields: @Composable () -> Unit = {
        SyncedOutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(Res.string.cookbooks_name)) },
            singleLine = true,
            isError = name.isBlank(),
            modifier = Modifier.fillMaxWidth(),
        )
        SyncedOutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(stringResource(Res.string.cookbooks_description_optional)) },
            placeholder = { Text(stringResource(Res.string.cookbooks_whats_in_it_in_a_line)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        ShowsBox(cookbook, listState, onChangeFilters, onEditInMealie)
        PublicSwitch(public, onChange = { public = it })
    }
    val canSave = name.isNotBlank() && !isSaving
    if (asDialog) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(Res.string.cookbooks_edit_cookbook)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    fields()
                }
            },
            confirmButton = { Button(onClick = { onSave(name, description, public) }, enabled = canSave) { Text(stringResource(Res.string.common_save)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
        )
        return
    }
    CookbookSheetFrame(onDismiss) {
        Text(
            stringResource(Res.string.cookbooks_edit_cookbook),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 4.dp).semantics { heading() },
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            fields()
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        ) {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
            Button(onClick = { onSave(name, description, public) }, enabled = canSave) { Text(stringResource(Res.string.common_save)) }
        }
    }
}

/** What the cookbook shows and how many, with the way to change it (here, or in Mealie). */
@Composable
private fun ShowsBox(
    cookbook: Cookbook,
    listState: RecipeListState,
    onChangeFilters: () -> Unit,
    onEditInMealie: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(colors.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(stringResource(Res.string.cookbooks_shows), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Text(cookbookSummary(cookbook, listState), style = MaterialTheme.typography.bodyMedium)
        (listState.libraryCount ?: cookbook.total)?.let {
            Text(
                stringResource(Res.string.cookbooks_today_new_ones_that_match_join, recipeCount(it)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        if (cookbook.isAdvanced) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.secondaryContainer)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(Res.string.cookbooks_built_in_mealie_with_an_or),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSecondaryContainer,
                )
            }
            OutlinedButton(onClick = onEditInMealie) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(Res.string.cookbooks_edit_filters_in_mealie))
            }
        } else {
            FilledTonalButton(onClick = onChangeFilters) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(Res.string.cookbooks_change_filters))
            }
        }
    }
}

@Composable
private fun PublicSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
    ) {
        Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Text(stringResource(Res.string.cookbooks_public_link), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(Res.string.cookbooks_anyone_with_the_link_can_browse),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
