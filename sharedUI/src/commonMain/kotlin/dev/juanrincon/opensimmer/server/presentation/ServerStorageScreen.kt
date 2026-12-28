package dev.juanrincon.opensimmer.server.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.profile.presentation.components.LinkRow
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsCard
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsNotice
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsSection
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.server.domain.CleanTarget
import dev.juanrincon.opensimmer.server.domain.Cleanable
import dev.juanrincon.opensimmer.server.domain.ServerActionError
import dev.juanrincon.opensimmer.server.domain.StorageReport
import dev.juanrincon.opensimmer.server.domain.StorageUsage
import dev.juanrincon.opensimmer.server.domain.formatServerSize
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerStorageIntent
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerStorageSideEffect
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerStorageState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import dev.juanrincon.opensimmer.welcome.presentation.sageTextColor
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.profile_cancel
import opensimmer.shared.generated.resources.server_backups
import opensimmer.shared.generated.resources.server_error_offline
import opensimmer.shared.generated.resources.server_error_said
import opensimmer.shared.generated.resources.server_error_status
import opensimmer.shared.generated.resources.server_error_unknown
import opensimmer.shared.generated.resources.server_error_unreachable
import opensimmer.shared.generated.resources.server_retry
import opensimmer.shared.generated.resources.server_storage
import opensimmer.shared.generated.resources.server_try_again
import opensimmer.shared.generated.resources.storage_back_up_first
import opensimmer.shared.generated.resources.storage_backups_size
import opensimmer.shared.generated.resources.storage_backups_use
import opensimmer.shared.generated.resources.storage_clean
import opensimmer.shared.generated.resources.storage_clean_failed
import opensimmer.shared.generated.resources.storage_clean_up
import opensimmer.shared.generated.resources.storage_cleaned_folders
import opensimmer.shared.generated.resources.storage_cleaned_generic
import opensimmer.shared.generated.resources.storage_cleaned_images
import opensimmer.shared.generated.resources.storage_cleaned_temp
import opensimmer.shared.generated.resources.storage_cleaning
import opensimmer.shared.generated.resources.storage_confirm_folders_body
import opensimmer.shared.generated.resources.storage_confirm_folders_title
import opensimmer.shared.generated.resources.storage_confirm_images_body
import opensimmer.shared.generated.resources.storage_confirm_images_title
import opensimmer.shared.generated.resources.storage_confirm_temp_body
import opensimmer.shared.generated.resources.storage_confirm_temp_title
import opensimmer.shared.generated.resources.storage_data_folder
import opensimmer.shared.generated.resources.storage_delete
import opensimmer.shared.generated.resources.storage_folders
import opensimmer.shared.generated.resources.storage_folders_sub
import opensimmer.shared.generated.resources.storage_foot
import opensimmer.shared.generated.resources.storage_freed
import opensimmer.shared.generated.resources.storage_images
import opensimmer.shared.generated.resources.storage_images_sub
import opensimmer.shared.generated.resources.storage_load_failed
import opensimmer.shared.generated.resources.storage_nothing
import opensimmer.shared.generated.resources.storage_part_backups
import opensimmer.shared.generated.resources.storage_part_groups
import opensimmer.shared.generated.resources.storage_part_recipes
import opensimmer.shared.generated.resources.storage_part_temp
import opensimmer.shared.generated.resources.storage_part_users
import opensimmer.shared.generated.resources.storage_temp
import opensimmer.shared.generated.resources.storage_temp_sub

/** Storage and cleanup on a phone, full screen. */
@Composable
fun ServerStorageRoute(
    onBack: () -> Unit,
    onOpenBackups: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServerStorageViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    CollectStorageEffects(viewModel, snackbar, onOpenBackups)
    ServerStorageScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onOpenBackups = onOpenBackups,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The phone screen drawn from state, with its confirmation. */
@Composable
internal fun ServerStorageScreen(
    state: ServerStorageState,
    onEvent: (ServerStorageIntent) -> Unit,
    onBack: () -> Unit,
    onOpenBackups: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.server_storage),
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        ServerStorageBody(
            state = state,
            onEvent = onEvent,
            onOpenBackups = onOpenBackups,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        )
    }
    state.confirming?.let { CleanConfirmDialog(it, state, onEvent) }
}

/** The body without a header, for the two-pane layout. */
@Composable
fun ServerStoragePaneRoute(
    snackbar: SnackbarHostState,
    onOpenBackups: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServerStorageViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    CollectStorageEffects(viewModel, snackbar, onOpenBackups)
    ServerStorageBody(state, viewModel::onEvent, onOpenBackups, modifier)
    state.confirming?.let { CleanConfirmDialog(it, state, viewModel::onEvent) }
}

@Composable
private fun CollectStorageEffects(
    viewModel: ServerStorageViewModel,
    snackbar: SnackbarHostState,
    onOpenBackups: () -> Unit,
) {
    val currentOpenBackups by rememberUpdatedState(onOpenBackups)
    LaunchedEffect(viewModel) {
        val effectScope = this
        viewModel.sideEffectFlow.collect { effect ->
            when (effect) {
                ServerStorageSideEffect.OpenBackups -> currentOpenBackups()
                is ServerStorageSideEffect.Cleaned -> effectScope.launch {
                    snackbar.showSnackbar(cleanedMessage(effect))
                }
                is ServerStorageSideEffect.CleanFailed -> effectScope.launch {
                    val result = snackbar.showSnackbar(
                        message = getString(Res.string.storage_clean_failed, actionErrorMessage(effect.error)),
                        actionLabel = getString(Res.string.server_retry),
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onEvent(ServerStorageIntent.CleanRetried(effect.target))
                    }
                }
            }
        }
    }
}

@Composable
internal fun ServerStorageBody(
    state: ServerStorageState,
    onEvent: (ServerStorageIntent) -> Unit,
    onOpenBackups: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        val report = state.report
        when {
            report != null -> {
                UsageCard(state.host, report.usage)
                CleanupSection(state, onEvent)
                val backups = report.usage.backups
                val backupCount = state.backupCount
                SettingsCard {
                    LinkRow(
                        icon = Icons.Rounded.SettingsBackupRestore,
                        title = stringResource(Res.string.server_backups),
                        subtitle = when {
                            backups == null -> null
                            backupCount != null -> pluralStringResource(
                                Res.plurals.storage_backups_use, backupCount, backupCount, formatServerSize(backups),
                            )
                            else -> stringResource(Res.string.storage_backups_size, formatServerSize(backups))
                        },
                        onClick = onOpenBackups,
                    )
                }
            }
            state.loading -> Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> state.loadError?.let { error ->
                SettingsNotice(
                    icon = Icons.Rounded.Storage,
                    body = stringResource(Res.string.storage_load_failed, actionErrorText(error)),
                    isError = true,
                    action = stringResource(Res.string.server_try_again) to { onEvent(ServerStorageIntent.RetryClicked) },
                )
            }
        }
    }
}

// region Usage

private data class UsagePart(val label: String, val bytes: Long, val color: Color)

@Composable
private fun UsageCard(host: String, usage: StorageUsage) {
    val scheme = MaterialTheme.colorScheme
    val parts = listOf(
        UsagePart(stringResource(Res.string.storage_part_recipes), usage.recipes ?: 0, scheme.primary),
        UsagePart(stringResource(Res.string.storage_part_backups), usage.backups ?: 0, sageTextColor()),
        UsagePart(stringResource(Res.string.storage_part_groups), usage.groups ?: 0, scheme.outline),
        UsagePart(stringResource(Res.string.storage_part_temp), usage.temp ?: 0, scheme.outlineVariant),
        UsagePart(stringResource(Res.string.storage_part_users), usage.users ?: 0, scheme.inverseSurface),
    )
    val total = usage.total
    val description = parts.joinToString { "${it.label} ${formatServerSize(it.bytes)}" }
    // A Surface, not a background, so the text inside takes the right content colour in dark mode.
    Surface(shape = RoundedCornerShape(20.dp), color = scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(Res.string.storage_data_folder, host),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Text(formatServerSize(total), style = MaterialTheme.typography.displaySmall)
        }
        // One bar, a segment per part, in proportion to its size.
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(CircleShape)
                .background(scheme.surfaceContainerLowest)
                .semantics { contentDescription = description },
        ) {
            parts.filter { it.bytes > 0 }.forEach { part ->
                Box(Modifier.weight(part.bytes.toFloat() / total.coerceAtLeast(1)).fillMaxHeight().background(part.color))
            }
        }
        // The legend, two to a row.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            parts.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    pair.forEach { part -> LegendItem(part, Modifier.weight(1f)) }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
    }
}

@Composable
private fun LegendItem(part: UsagePart, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(part.color))
        Text(
            part.label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(formatServerSize(part.bytes), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

// endregion

// region Cleanup

@Composable
private fun CleanupSection(state: ServerStorageState, onEvent: (ServerStorageIntent) -> Unit) {
    SettingsSection(
        heading = stringResource(Res.string.storage_clean_up),
        footnote = stringResource(Res.string.storage_foot),
    ) {
        SettingsCard {
            CleanTarget.entries.forEachIndexed { index, target ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CleanupRow(target, state, onEvent)
            }
        }
    }
}

@Composable
private fun CleanupRow(target: CleanTarget, state: ServerStorageState, onEvent: (ServerStorageIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val amount = state.amount(target) ?: 0
    val nothing = amount <= 0
    val busy = state.cleaning == target
    val [icon, title] = when (target) {
        CleanTarget.Images -> Icons.Rounded.HideImage to stringResource(Res.string.storage_images)
        CleanTarget.RecipeFolders -> Icons.Rounded.FolderOff to stringResource(Res.string.storage_folders)
        CleanTarget.Temp -> Icons.Rounded.AutoDelete to stringResource(Res.string.storage_temp)
    }
    val subtitle = when {
        nothing -> stringResource(Res.string.storage_nothing)
        target == CleanTarget.Images -> pluralStringResource(Res.plurals.storage_images_sub, amount.toInt(), amount.toInt())
        target == CleanTarget.RecipeFolders -> pluralStringResource(Res.plurals.storage_folders_sub, amount.toInt(), amount.toInt())
        else -> stringResource(Res.string.storage_temp_sub, formatServerSize(amount))
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Icon(
            if (nothing) Icons.Rounded.CheckCircle else icon,
            contentDescription = null,
            tint = if (nothing) sageTextColor() else scheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        when {
            busy -> {
                val cleaning = stringResource(Res.string.storage_cleaning)
                Box(
                    Modifier.size(40.dp).semantics {
                        contentDescription = cleaning
                        liveRegion = LiveRegionMode.Polite
                    },
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp) }
            }
            !nothing -> FilledTonalButton(
                onClick = { onEvent(ServerStorageIntent.CleanClicked(target)) },
                enabled = state.cleaning == null,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = scheme.surfaceContainerHighest,
                    contentColor = scheme.onSurface,
                ),
            ) { Text(stringResource(Res.string.storage_clean)) }
        }
    }
}

@Composable
private fun CleanConfirmDialog(target: CleanTarget, state: ServerStorageState, onEvent: (ServerStorageIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val count = (state.amount(target) ?: 0).toInt()
    val [title, body] = when (target) {
        CleanTarget.Images -> pluralStringResource(Res.plurals.storage_confirm_images_title, count, count) to
            stringResource(Res.string.storage_confirm_images_body, state.host)
        CleanTarget.RecipeFolders -> pluralStringResource(Res.plurals.storage_confirm_folders_title, count, count) to
            stringResource(Res.string.storage_confirm_folders_body, state.host)
        CleanTarget.Temp -> stringResource(Res.string.storage_confirm_temp_title) to
            stringResource(Res.string.storage_confirm_temp_body, state.host)
    }
    AlertDialog(
        onDismissRequest = { onEvent(ServerStorageIntent.CleanCancelled) },
        icon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = scheme.error) },
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onEvent(ServerStorageIntent.BackUpFirstClicked) }) {
                    Text(stringResource(Res.string.storage_back_up_first))
                }
                Box(Modifier.weight(1f))
                TextButton(onClick = { onEvent(ServerStorageIntent.CleanCancelled) }) {
                    Text(stringResource(Res.string.profile_cancel))
                }
                Box(Modifier.width(8.dp))
                Button(
                    onClick = { onEvent(ServerStorageIntent.CleanConfirmed) },
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
                ) { Text(stringResource(Res.string.storage_delete)) }
            }
        },
    )
}

private suspend fun cleanedMessage(effect: ServerStorageSideEffect.Cleaned): String {
    val count = effect.count
    val what = when (effect.target) {
        CleanTarget.Images if count != null ->
            getPluralString(Res.plurals.storage_cleaned_images, count, count)
        CleanTarget.RecipeFolders if count != null ->
            getPluralString(Res.plurals.storage_cleaned_folders, count, count)
        CleanTarget.Temp -> getString(Res.string.storage_cleaned_temp)
        else -> getString(Res.string.storage_cleaned_generic)
    }
    val freed = effect.freed?.let { getString(Res.string.storage_freed, formatServerSize(it)) }
    return listOfNotNull(what, freed).joinToString(" ")
}

// endregion

/** Why a maintenance action failed, as a sentence. */
internal suspend fun actionErrorMessage(error: ServerActionError): String = when (error) {
    ServerActionError.Offline -> getString(Res.string.server_error_offline)
    ServerActionError.Unreachable -> getString(Res.string.server_error_unreachable)
    is ServerActionError.Rejected -> {
        val [status, message] = error
        when {
            message != null -> getString(Res.string.server_error_said, message.trimEnd('.'))
            status != null -> getString(Res.string.server_error_status, status)
            else -> getString(Res.string.server_error_unknown)
        }
    }
}

@Composable
internal fun actionErrorText(error: ServerActionError): String = when (error) {
    ServerActionError.Offline -> stringResource(Res.string.server_error_offline)
    ServerActionError.Unreachable -> stringResource(Res.string.server_error_unreachable)
    is ServerActionError.Rejected -> {
        val [status, message] = error
        when {
            message != null -> stringResource(Res.string.server_error_said, message.trimEnd('.'))
            status != null -> stringResource(Res.string.server_error_status, status)
            else -> stringResource(Res.string.server_error_unknown)
        }
    }
}

@Preview
@Composable
private fun ServerStoragePreview() = OpenSimmerTheme(darkTheme = false) {
    ServerStorageScreen(
        state = ServerStorageState(
            host = "mealie.example.com",
            loading = false,
            report = StorageReport(StorageUsage(420_000_000, 96_000_000, 2_000_000, 8_000_000, 1_000_000), Cleanable(images = 12, folders = 0)),
            backupCount = 2,
        ),
        onEvent = {},
        onBack = {},
        onOpenBackups = {},
        snackbar = remember { SnackbarHostState() },
    )
}
