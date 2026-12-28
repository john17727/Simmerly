package dev.juanrincon.opensimmer.server.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.core.presentation.clockLabel
import dev.juanrincon.opensimmer.core.presentation.monthDayLabel
import dev.juanrincon.opensimmer.core.presentation.rememberIs24HourClock
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsCard
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsNotice
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsSection
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.server.domain.BackupFile
import dev.juanrincon.opensimmer.server.domain.ServerActionError
import dev.juanrincon.opensimmer.server.domain.formatServerSize
import dev.juanrincon.opensimmer.server.presentation.orbit.BackupAction
import dev.juanrincon.opensimmer.server.presentation.orbit.DeleteBackup
import dev.juanrincon.opensimmer.server.presentation.orbit.RestoreFlow
import dev.juanrincon.opensimmer.server.presentation.orbit.RestoreStep
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerBackupsIntent
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerBackupsSideEffect
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerBackupsState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import dev.juanrincon.opensimmer.welcome.presentation.sageTextColor
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.sink
import io.github.vinceglb.filekit.size
import io.github.vinceglb.filekit.source
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.backups_back_up_first
import opensimmer.shared.generated.resources.backups_backup_failed_body
import opensimmer.shared.generated.resources.backups_backup_failed_title
import opensimmer.shared.generated.resources.backups_close
import opensimmer.shared.generated.resources.backups_create
import opensimmer.shared.generated.resources.backups_created
import opensimmer.shared.generated.resources.backups_created_plain
import opensimmer.shared.generated.resources.backups_creating
import opensimmer.shared.generated.resources.backups_delete_body
import opensimmer.shared.generated.resources.backups_delete_this
import opensimmer.shared.generated.resources.backups_delete_title
import opensimmer.shared.generated.resources.backups_deleted
import opensimmer.shared.generated.resources.backups_download
import opensimmer.shared.generated.resources.backups_download_cd
import opensimmer.shared.generated.resources.backups_download_device
import opensimmer.shared.generated.resources.backups_download_phone
import opensimmer.shared.generated.resources.backups_empty_body
import opensimmer.shared.generated.resources.backups_empty_title
import opensimmer.shared.generated.resources.backups_failed_create
import opensimmer.shared.generated.resources.backups_failed_delete
import opensimmer.shared.generated.resources.backups_failed_download
import opensimmer.shared.generated.resources.backups_failed_upload
import opensimmer.shared.generated.resources.backups_foot_device
import opensimmer.shared.generated.resources.backups_foot_phone
import opensimmer.shared.generated.resources.backups_intro
import opensimmer.shared.generated.resources.backups_load_failed
import opensimmer.shared.generated.resources.backups_more_cd
import opensimmer.shared.generated.resources.backups_new
import opensimmer.shared.generated.resources.backups_on_server
import opensimmer.shared.generated.resources.backups_restore
import opensimmer.shared.generated.resources.backups_restore_body
import opensimmer.shared.generated.resources.backups_restore_failed
import opensimmer.shared.generated.resources.backups_restore_failed_lost
import opensimmer.shared.generated.resources.backups_restore_failed_other
import opensimmer.shared.generated.resources.backups_restore_failed_status
import opensimmer.shared.generated.resources.backups_restore_log
import opensimmer.shared.generated.resources.backups_restore_safety
import opensimmer.shared.generated.resources.backups_restore_safety_button
import opensimmer.shared.generated.resources.backups_restore_this
import opensimmer.shared.generated.resources.backups_restore_title
import opensimmer.shared.generated.resources.backups_restoring
import opensimmer.shared.generated.resources.backups_restoring_body
import opensimmer.shared.generated.resources.backups_row_sub
import opensimmer.shared.generated.resources.backups_saved
import opensimmer.shared.generated.resources.backups_step_backup
import opensimmer.shared.generated.resources.backups_step_backup_done
import opensimmer.shared.generated.resources.backups_step_restore
import opensimmer.shared.generated.resources.backups_step_signout_device
import opensimmer.shared.generated.resources.backups_step_signout_phone
import opensimmer.shared.generated.resources.backups_today
import opensimmer.shared.generated.resources.backups_upload
import opensimmer.shared.generated.resources.backups_uploaded
import opensimmer.shared.generated.resources.backups_uploading
import opensimmer.shared.generated.resources.profile_cancel
import opensimmer.shared.generated.resources.server_backups
import opensimmer.shared.generated.resources.server_try_again
import opensimmer.shared.generated.resources.storage_delete
import kotlin.time.Clock

/** Backups on a phone, full screen. */
@Composable
fun ServerBackupsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServerBackupsViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val actions = rememberBackupActions(viewModel, snackbar)
    ServerBackupsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onDownload = actions.download,
        onUpload = actions.upload,
        onBack = onBack,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The phone screen drawn from state, with its sheets and dialogs. */
@Composable
internal fun ServerBackupsScreen(
    state: ServerBackupsState,
    onEvent: (ServerBackupsIntent) -> Unit,
    onDownload: (BackupFile) -> Unit,
    onUpload: () -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.server_backups),
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        ServerBackupsBody(
            state = state,
            onEvent = onEvent,
            pane = false,
            onDownload = onDownload,
            onUpload = onUpload,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        )
    }
    ServerBackupsOverlays(state, onEvent, pane = false, onDownload = onDownload)
}

/** The body without a header, for the two-pane layout. */
@Composable
fun ServerBackupsPaneRoute(
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    viewModel: ServerBackupsViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val actions = rememberBackupActions(viewModel, snackbar)
    ServerBackupsBody(
        state = state,
        onEvent = viewModel::onEvent,
        pane = true,
        onDownload = actions.download,
        onUpload = actions.upload,
        modifier = modifier,
    )
    ServerBackupsOverlays(state, viewModel::onEvent, pane = true, onDownload = actions.download)
}

private class BackupActions(val download: (BackupFile) -> Unit, val upload: () -> Unit)

/** Opens the system's file pickers, and shows the ViewModel's results in [snackbar]. */
@Composable
private fun rememberBackupActions(viewModel: ServerBackupsViewModel, snackbar: SnackbarHostState): BackupActions {
    val onEvent = viewModel::onEvent

    // The saver asks where to put the file; the backup it's for is remembered until it answers.
    var saving by remember { mutableStateOf<BackupFile?>(null) }
    val saver = rememberFileSaverLauncher(FileKitDialogSettings.createDefault()) { file: PlatformFile? ->
        val backup = saving
        saving = null
        if (file != null && backup != null) onEvent(ServerBackupsIntent.DownloadTo(backup) { file.sink() })
    }
    val download: (BackupFile) -> Unit = { backup ->
        saving = backup
        saver.launch(suggestedName = backup.name.removeSuffix(".zip"), defaultExtension = "zip")
    }
    val picker = rememberFilePickerLauncher(type = FileKitType.File(extensions = setOf("zip"))) { file ->
        if (file != null) {
            onEvent(ServerBackupsIntent.UploadPicked(file.name, runCatching { file.size() }.getOrNull()) { file.source() })
        }
    }

    val currentDownload by rememberUpdatedState(download)
    LaunchedEffect(viewModel) {
        val effectScope = this
        viewModel.sideEffectFlow.collect { effect ->
            effectScope.launch {
                when (effect) {
                    is ServerBackupsSideEffect.Created -> {
                        val made = effect.backup
                        val result = snackbar.showSnackbar(
                            message = made?.size?.let { getString(Res.string.backups_created, formatServerSize(it)) }
                                ?: getString(Res.string.backups_created_plain),
                            actionLabel = made?.let { getString(Res.string.backups_download) },
                            duration = SnackbarDuration.Long,
                        )
                        if (result == SnackbarResult.ActionPerformed && made != null) currentDownload(made)
                    }
                    is ServerBackupsSideEffect.Uploaded ->
                        snackbar.showSnackbar(getString(Res.string.backups_uploaded, effect.fileName))
                    is ServerBackupsSideEffect.Downloaded ->
                        snackbar.showSnackbar(getString(Res.string.backups_saved, effect.backup.name))
                    is ServerBackupsSideEffect.Deleted ->
                        snackbar.showSnackbar(getString(Res.string.backups_deleted, backupDay(effect.backup)))
                    is ServerBackupsSideEffect.Failed -> {
                        val reason = actionErrorMessage(effect.error)
                        val text = when (effect.action) {
                            BackupAction.Create -> getString(Res.string.backups_failed_create, reason)
                            BackupAction.Upload -> getString(Res.string.backups_failed_upload, reason)
                            BackupAction.Download -> getString(Res.string.backups_failed_download, reason)
                            BackupAction.Delete -> getString(Res.string.backups_failed_delete, reason)
                            BackupAction.Load -> getString(Res.string.backups_load_failed, reason)
                        }
                        snackbar.showSnackbar(text, duration = SnackbarDuration.Long)
                    }
                }
            }
        }
    }
    return BackupActions(download = download, upload = { picker.launch() })
}

@Composable
private fun ServerBackupsOverlays(
    state: ServerBackupsState,
    onEvent: (ServerBackupsIntent) -> Unit,
    pane: Boolean,
    onDownload: (BackupFile) -> Unit,
) {
    if (!pane) state.actionsFor?.let { BackupActionsSheet(it, onEvent, onDownload) }
    state.delete?.let { DeleteDialog(it, state.host, onEvent) }
    when (val restore = state.restore) {
        is RestoreFlow.Confirm -> RestoreConfirmDialog(restore, state.host, onEvent)
        is RestoreFlow.Running -> RestoringOverlay(restore, pane)
        is RestoreFlow.Failed -> RestoreFailedDialog(restore, state.host, onEvent)
        null -> Unit
    }
}

/**
 * In a [pane], rows carry their own Download button and a menu, and the wording says "this device".
 */
@Composable
internal fun ServerBackupsBody(
    state: ServerBackupsState,
    onEvent: (ServerBackupsIntent) -> Unit,
    pane: Boolean,
    onDownload: (BackupFile) -> Unit,
    onUpload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(Res.string.backups_intro, state.host),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Stays coloured while it works, as the board shows; the view model ignores a second tap.
                Button(
                    onClick = { onEvent(ServerBackupsIntent.CreateClicked) },
                    enabled = !state.busy || state.creating,
                    shape = CircleShape,
                    modifier = Modifier.height(48.dp).then(if (pane) Modifier else Modifier.weight(1f)),
                ) {
                    BusyIcon(busy = state.creating, icon = Icons.Rounded.Add, color = scheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(if (state.creating) Res.string.backups_creating else Res.string.backups_create),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                OutlinedButton(
                    onClick = { if (!state.busy) onUpload() },
                    enabled = !state.busy || state.uploading,
                    shape = CircleShape,
                    modifier = Modifier.height(48.dp),
                ) {
                    BusyIcon(busy = state.uploading, icon = Icons.Rounded.Upload, color = scheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(if (state.uploading) Res.string.backups_uploading else Res.string.backups_upload),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        when {
            state.backups.isNotEmpty() -> SettingsSection(
                heading = stringResource(Res.string.backups_on_server),
                footnote = stringResource(if (pane) Res.string.backups_foot_device else Res.string.backups_foot_phone),
            ) {
                SettingsCard {
                    state.backups.forEachIndexed { index, backup ->
                        if (index > 0) HorizontalDivider(color = scheme.outlineVariant)
                        BackupRow(
                            backup = backup,
                            isNew = backup.name in state.created,
                            downloading = state.downloading == backup.name,
                            pane = pane,
                            menuOpen = pane && state.actionsFor == backup,
                            onEvent = onEvent,
                            onDownload = onDownload,
                        )
                    }
                }
            }
            state.isEmpty -> EmptyBackups()
            state.loading -> Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> state.loadError?.let { error ->
                SettingsNotice(
                    icon = Icons.Rounded.SettingsBackupRestore,
                    body = stringResource(Res.string.backups_load_failed, actionErrorText(error)),
                    isError = true,
                    action = stringResource(Res.string.server_try_again) to { onEvent(ServerBackupsIntent.RetryClicked) },
                )
            }
        }
    }
}

@Composable
private fun BusyIcon(busy: Boolean, icon: ImageVector, color: Color) {
    if (busy) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = color)
    } else {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun BackupRow(
    backup: BackupFile,
    isNew: Boolean,
    downloading: Boolean,
    pane: Boolean,
    menuOpen: Boolean,
    onEvent: (ServerBackupsIntent) -> Unit,
    onDownload: (BackupFile) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val whenText = backupWhen(backup)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isNew) sageTextColor().copy(alpha = 0.06f) else Color.Transparent)
            .then(
                // On a phone the whole row opens the actions; in the pane the buttons do.
                if (pane) Modifier else Modifier.clickable { onEvent(ServerBackupsIntent.ActionsOpened(backup)) }
            )
            .defaultMinSize(minHeight = 72.dp)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = scheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(whenText, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                backupSubtitle(backup),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isNew) {
            Text(
                stringResource(Res.string.backups_new),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onTertiaryContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheme.tertiaryContainer)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        if (downloading) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        } else if (pane) {
            IconButton(onClick = { onDownload(backup) }) {
                Icon(Icons.Rounded.Download, contentDescription = stringResource(Res.string.backups_download_cd, whenText))
            }
        }
        if (pane) {
            Box {
                IconButton(
                    onClick = {
                        onEvent(if (menuOpen) ServerBackupsIntent.ActionsClosed else ServerBackupsIntent.ActionsOpened(backup))
                    },
                    colors = if (menuOpen) {
                        IconButtonDefaults.iconButtonColors(containerColor = scheme.surfaceContainerHighest)
                    } else {
                        IconButtonDefaults.iconButtonColors()
                    },
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(Res.string.backups_more_cd, whenText))
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { onEvent(ServerBackupsIntent.ActionsClosed) },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.backups_download_device)) },
                        leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                        onClick = {
                            onEvent(ServerBackupsIntent.ActionsClosed)
                            onDownload(backup)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.backups_restore_this)) },
                        leadingIcon = { Icon(Icons.Rounded.Restore, contentDescription = null) },
                        onClick = { onEvent(ServerBackupsIntent.RestoreClicked(backup)) },
                    )
                    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = scheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.backups_delete_this), color = scheme.error) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = scheme.error) },
                        onClick = { onEvent(ServerBackupsIntent.DeleteClicked(backup)) },
                    )
                }
            }
        } else {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyBackups() {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
    ) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
        }
        Text(
            stringResource(Res.string.backups_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = scheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(Res.string.backups_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// region Dialogs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackupActionsSheet(backup: BackupFile, onEvent: (ServerBackupsIntent) -> Unit, onDownload: (BackupFile) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = { onEvent(ServerBackupsIntent.ActionsClosed) },
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = scheme.surfaceContainerLowest,
    ) {
        Column(Modifier.padding(bottom = 24.dp).navigationBarsPadding()) {
            Text(
                backupWhen(backup),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() },
            )
            Text(
                backupSubtitle(backup),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 12.dp),
            )
            SheetAction(Icons.Rounded.Download, stringResource(Res.string.backups_download_phone)) {
                onEvent(ServerBackupsIntent.ActionsClosed)
                onDownload(backup)
            }
            SheetAction(Icons.Rounded.Restore, stringResource(Res.string.backups_restore_this)) {
                onEvent(ServerBackupsIntent.RestoreClicked(backup))
            }
            SheetAction(Icons.Rounded.Delete, stringResource(Res.string.backups_delete_this), color = scheme.error) {
                onEvent(ServerBackupsIntent.DeleteClicked(backup))
            }
        }
    }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, color: Color = Color.Unspecified, onClick: () -> Unit) {
    val tint = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else color
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .height(56.dp)
            .padding(horizontal = 24.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color)
    }
}

@Composable
private fun DangerButton(text: String, enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = scheme.onError)
            Spacer(Modifier.width(8.dp))
        }
        Text(text)
    }
}

@Composable
private fun DeleteDialog(delete: DeleteBackup, host: String, onEvent: (ServerBackupsIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onEvent(ServerBackupsIntent.DeleteCancelled) },
        icon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(stringResource(Res.string.backups_delete_title, backupDay(delete.backup))) },
        text = { Text(stringResource(Res.string.backups_delete_body, delete.backup.name, host)) },
        dismissButton = {
            TextButton(onClick = { onEvent(ServerBackupsIntent.DeleteCancelled) }, enabled = !delete.deleting) {
                Text(stringResource(Res.string.profile_cancel))
            }
        },
        confirmButton = {
            DangerButton(stringResource(Res.string.storage_delete), busy = delete.deleting) {
                onEvent(ServerBackupsIntent.DeleteConfirmed)
            }
        },
    )
}

@Composable
private fun RestoreConfirmDialog(confirm: RestoreFlow.Confirm, host: String, onEvent: (ServerBackupsIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val day = backupDay(confirm.backup)
    AlertDialog(
        onDismissRequest = { onEvent(ServerBackupsIntent.RestoreDismissed) },
        icon = { Icon(Icons.Rounded.Restore, contentDescription = null, tint = scheme.error) },
        title = { Text(stringResource(Res.string.backups_restore_title, day)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(Res.string.backups_restore_body, host, day))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .toggleable(
                            value = confirm.backUpFirst,
                            role = Role.Checkbox,
                            onValueChange = { onEvent(ServerBackupsIntent.BackUpFirstToggled(it)) },
                        ),
                ) {
                    Checkbox(
                        checked = confirm.backUpFirst,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = scheme.error, checkmarkColor = scheme.onError),
                    )
                    Text(stringResource(Res.string.backups_back_up_first), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(ServerBackupsIntent.RestoreDismissed) }) {
                Text(stringResource(Res.string.profile_cancel))
            }
        },
        confirmButton = {
            DangerButton(stringResource(Res.string.backups_restore)) { onEvent(ServerBackupsIntent.RestoreConfirmed) }
        },
    )
}

/** Covers everything while the restore runs; it can't be closed. */
@Composable
private fun RestoringOverlay(running: RestoreFlow.Running, pane: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val day = backupDay(running.backup)
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(color = scheme.surface, modifier = Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 40.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                CircularProgressIndicator(Modifier.size(48.dp))
                Text(
                    stringResource(Res.string.backups_restoring),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(Res.string.backups_restoring_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 420.dp),
                )
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val currentIndex = running.steps.indexOf(running.current)
                    running.steps.forEachIndexed { index, step ->
                        val label = when (step) {
                            RestoreStep.BackUp -> stringResource(
                                if (index < currentIndex) Res.string.backups_step_backup_done else Res.string.backups_step_backup
                            )
                            RestoreStep.Restore -> stringResource(Res.string.backups_step_restore, day)
                            RestoreStep.SignOut -> stringResource(
                                if (pane) Res.string.backups_step_signout_device else Res.string.backups_step_signout_phone
                            )
                        }
                        StepRow(label, done = index < currentIndex, current = index == currentIndex)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepRow(label: String, done: Boolean, current: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val [icon, tint] = when {
        done -> Icons.Rounded.CheckCircle to sageTextColor()
        current -> Icons.Rounded.RadioButtonChecked to scheme.primary
        else -> Icons.Rounded.RadioButtonUnchecked to scheme.onSurfaceVariant
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (current) FontWeight.Medium else FontWeight.Normal,
            color = when {
                done -> sageTextColor()
                current -> scheme.onSurface
                else -> scheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun RestoreFailedDialog(failed: RestoreFlow.Failed, host: String, onEvent: (ServerBackupsIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val safety = failed.safety
    val beforeRestore = failed.failedAt == RestoreStep.BackUp
    AlertDialog(
        onDismissRequest = { onEvent(ServerBackupsIntent.RestoreDismissed) },
        icon = { Icon(Icons.Rounded.Error, contentDescription = null, tint = scheme.error) },
        title = {
            Text(stringResource(if (beforeRestore) Res.string.backups_backup_failed_title else Res.string.backups_restore_failed))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val error = failed.error
                Text(
                    when {
                        beforeRestore -> stringResource(Res.string.backups_backup_failed_body, host)
                        error is ServerActionError.Rejected && error.status != null ->
                            stringResource(Res.string.backups_restore_failed_status, error.status ?: 0, host)
                        error is ServerActionError.Rejected -> stringResource(Res.string.backups_restore_failed_other, host)
                        else -> stringResource(Res.string.backups_restore_failed_lost, host)
                    }
                )
                Text(
                    listOfNotNull(
                        (error as? ServerActionError.Rejected)?.message?.trimEnd('.')?.plus("."),
                        stringResource(Res.string.backups_restore_log),
                    ).joinToString(" ").takeIf { error is ServerActionError.Rejected } ?: actionErrorText(error),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.surfaceContainerLow)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
                if (safety != null && !beforeRestore) {
                    Text(stringResource(Res.string.backups_restore_safety, backupTime(safety)))
                }
            }
        },
        dismissButton = if (safety != null && !beforeRestore) {
            {
                TextButton(onClick = { onEvent(ServerBackupsIntent.RestoreDismissed) }) {
                    Text(stringResource(Res.string.backups_close))
                }
            }
        } else {
            null
        },
        confirmButton = {
            if (safety != null && !beforeRestore) {
                Button(onClick = { onEvent(ServerBackupsIntent.RestoreClicked(safety)) }) {
                    Text(stringResource(Res.string.backups_restore_safety_button, backupTime(safety)))
                }
            } else {
                TextButton(onClick = { onEvent(ServerBackupsIntent.RestoreDismissed) }) {
                    Text(stringResource(Res.string.backups_close))
                }
            }
        },
    )
}

// endregion

// region Formatting

/** "Today, 9:41 AM" or "Dec 14, 8:20 PM". */
@Composable
private fun backupWhen(backup: BackupFile): String {
    val date = backup.date ?: return backup.name
    return if (isToday(date)) stringResource(Res.string.backups_today, backupTime(backup)) else formatBackupTime(date)
}

@Composable
private fun backupSubtitle(backup: BackupFile): String =
    backup.size?.let { stringResource(Res.string.backups_row_sub, formatServerSize(it), backup.name) } ?: backup.name

/** "Dec 12", for titles. */
private fun backupDay(backup: BackupFile): String =
    backup.date?.let { it.date.monthDayLabel() } ?: backup.name

/** "9:41 AM" or "09:41". */
@Composable
private fun backupTime(backup: BackupFile): String =
    backup.date?.let { it.time.clockLabel(rememberIs24HourClock()) } ?: backup.name

private fun isToday(date: LocalDateTime): Boolean =
    date.date == Clock.System.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date

// endregion

@Preview
@Composable
private fun ServerBackupsPreview() = OpenSimmerTheme(darkTheme = false) {
    ServerBackupsScreen(
        state = ServerBackupsState(
            host = "mealie.example.com",
            loading = false,
            backups = listOf(BackupFile("mealie_2026.12.20.zip", LocalDateTime(2026, 12, 20, 9, 30), 48_000_000)),
        ),
        onEvent = {},
        onDownload = {},
        onUpload = {},
        onBack = {},
        snackbar = remember { SnackbarHostState() },
    )
}
