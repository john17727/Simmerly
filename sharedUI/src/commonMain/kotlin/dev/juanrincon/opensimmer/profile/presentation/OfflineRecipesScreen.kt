package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoSizeSelectSmall
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.OutlinedSurface
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipe
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipeStatus
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncStatus
import dev.juanrincon.opensimmer.offline.domain.formatBytes
import dev.juanrincon.opensimmer.profile.presentation.components.ConnectedChoice
import dev.juanrincon.opensimmer.profile.presentation.components.RadioOption
import dev.juanrincon.opensimmer.profile.presentation.components.RadioSection
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsCard
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsSection
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenHeader
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.profile.presentation.components.SwitchRow
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import dev.juanrincon.opensimmer.settings.presentation.OfflineRecipesIntent
import dev.juanrincon.opensimmer.settings.presentation.OfflineRecipesState
import dev.juanrincon.opensimmer.settings.presentation.OfflineRecipesViewModel
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.*
import opensimmer.shared.generated.resources.Res

/** How many saved recipes the main view lists before "See all". */
private const val SAVED_PREVIEW_ROWS = 4

/** The storage bar is drawn against at least this much, so a few recipes don't fill it. */
private const val BAR_MIN_SCALE_BYTES = 45_000_000L

/** Offline recipes as its own phone screen. "See all" opens [onSeeAll], a screen of its own. */
@Composable
fun OfflineRecipesRoute(
    onBack: () -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OfflineRecipesViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val onIntent: (OfflineRecipesIntent) -> Unit = { intent ->
        if (intent == OfflineRecipesIntent.SeeAllOpened) onSeeAll() else viewModel.onIntent(intent)
    }
    RemovedSnackbar(state.removingAll, snackbar, viewModel::onIntent)
    OfflineRecipesScreen(
        state = state,
        onIntent = onIntent,
        onBack = onBack,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The phone screen drawn from state, with its confirmation. */
@Composable
internal fun OfflineRecipesScreen(
    state: OfflineRecipesState,
    onIntent: (OfflineRecipesIntent) -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    if (state.confirmingAll) ConfirmDownloadAllDialog(state, onIntent)
    SubScreenScaffold(
        title = stringResource(Res.string.profile_row_offline_recipes),
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        OfflineRecipesBody(
            state = state,
            onIntent = onIntent,
            modifier = Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        )
    }
}

/** Every saved recipe as its own phone screen, under the same top app bar as the other settings. */
@Composable
fun SavedRecipesRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OfflineRecipesViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    SavedRecipesScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBack = onBack,
        modifier = modifier,
    )
}

/** Every saved recipe as a phone screen drawn from state. */
@Composable
internal fun SavedRecipesScreen(
    state: OfflineRecipesState,
    onIntent: (OfflineRecipesIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.offline_all_title),
        subtitle = savedSummary(state),
        onBack = onBack,
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        SavedRecipesList(
            state = state,
            onIntent = onIntent,
            modifier = Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        )
    }
}

/**
 * Offline recipes in the two-pane detail pane, header included: "See all" replaces the setting in
 * the same pane, with its own header, and back (the arrow or the system gesture) returns to it.
 * [snackbar] shows "Offline copies removed" with Undo; the caller places its host.
 */
@Composable
fun OfflineRecipesPaneRoute(
    breadcrumb: String,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    viewModel: OfflineRecipesViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    RemovedSnackbar(state.removingAll, snackbar, viewModel::onIntent)
    OfflineRecipesPane(state, viewModel::onIntent, breadcrumb, onBack)
}

/** The detail pane drawn from state: the setting, or every saved recipe once "See all" is open. */
@Composable
internal fun OfflineRecipesPane(
    state: OfflineRecipesState,
    onIntent: (OfflineRecipesIntent) -> Unit,
    breadcrumb: String,
    onBack: () -> Unit,
) {
    if (state.confirmingAll) ConfirmDownloadAllDialog(state, onIntent)

    if (state.showingAll) {
        val closeAll = { onIntent(OfflineRecipesIntent.SeeAllClosed) }
        BackHandler(onBack = closeAll)
        SubScreenHeader(
            breadcrumb = stringResource(Res.string.profile_row_offline_recipes),
            title = stringResource(Res.string.offline_all_title),
            onBack = closeAll,
        )
        Text(
            savedSummary(state),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 56.dp),
        )
        SavedRecipesList(state, onIntent)
    } else {
        SubScreenHeader(
            breadcrumb = breadcrumb,
            title = stringResource(Res.string.profile_row_offline_recipes),
            onBack = onBack,
        )
        OfflineRecipesBody(state, onIntent)
    }
}

@Composable
private fun savedSummary(state: OfflineRecipesState): String =
    pluralStringResource(Res.plurals.offline_all_sub, state.shown.size, state.shown.size, formatBytes(state.totalBytes))

@Composable
internal fun OfflineRecipesBody(
    state: OfflineRecipesState,
    onIntent: (OfflineRecipesIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = modifier.fillMaxWidth().padding(bottom = 32.dp),
    ) {
        if (state.deviceFull) DeviceFullBanner(state, onIntent)
        StorageCard(state, onIntent)
        KeepSection(state, onIntent)
        PhotosSection(state, onIntent)
        if (state.shown.isNotEmpty()) {
            SavedSection(state, onIntent)
            TextButton(
                onClick = { onIntent(OfflineRecipesIntent.RemoveAll) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.offline_remove_all))
            }
        }
    }
}

@Composable
private fun DeviceFullBanner(state: OfflineRecipesState, onIntent: (OfflineRecipesIntent) -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    Icons.Rounded.Storage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 2.dp).size(20.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(Res.string.offline_full_title),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        stringResource(Res.string.offline_full_body, state.savedCount, state.shown.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.settings.photos == OfflinePhotos.Full) {
                FilledTonalButton(
                    onClick = { onIntent(OfflineRecipesIntent.UseSmallerPhotos) },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(Res.string.offline_use_smaller))
                }
            }
        }
    }
}

@Composable
private fun StorageCard(state: OfflineRecipesState, onIntent: (OfflineRecipesIntent) -> Unit) {
    val photoColor = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.tertiary
    OutlinedSurface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(formatBytes(state.totalBytes), style = MaterialTheme.typography.headlineLarge)
                Text(
                    stringResource(Res.string.offline_on_device),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            StorageBar(state.photoBytes, state.textBytes, photoColor, textColor)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendItem(photoColor, stringResource(Res.string.offline_legend_photos, formatBytes(state.photoBytes)))
                LegendItem(textColor, stringResource(Res.string.offline_legend_recipes, formatBytes(state.textBytes)))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Text(countLabel(state), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    val [line, isError] = statusLine(state)
                    Text(
                        line,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = { onIntent(OfflineRecipesIntent.SyncNow) },
                    enabled = state.canSyncNow,
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                ) {
                    SpinningSyncIcon(spinning = state.syncing)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (state.syncing) Res.string.offline_syncing else Res.string.offline_sync_now))
                }
            }
        }
    }
}

/** Photos then recipes, scaled to at least [BAR_MIN_SCALE_BYTES]; a sliver of text always shows. */
@Composable
private fun StorageBar(photoBytes: Long, textBytes: Long, photoColor: androidx.compose.ui.graphics.Color, textColor: androidx.compose.ui.graphics.Color) {
    val total = photoBytes + textBytes
    val scale = maxOf(total, BAR_MIN_SCALE_BYTES).toFloat()
    val photoFraction = if (total > 0) photoBytes / scale else 0f
    val textFraction = if (total > 0) maxOf(0.015f, textBytes / scale) else 0f
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (photoFraction > 0f) Box(Modifier.fillMaxHeight().weight(photoFraction).background(photoColor))
        if (textFraction > 0f) Box(Modifier.fillMaxHeight().weight(textFraction).background(textColor))
        val rest = 1f - photoFraction - textFraction
        if (rest > 0f) Spacer(Modifier.weight(rest))
    }
}

@Composable
private fun LegendItem(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SpinningSyncIcon(spinning: Boolean) {
    val angle = if (spinning) {
        val transition = rememberInfiniteTransition()
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        ).value
    } else 0f
    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp).rotate(angle))
}

@Composable
private fun countLabel(state: OfflineRecipesState): String = when {
    state.shown.isEmpty() -> stringResource(Res.string.offline_saved_none)
    state.savedCount < state.shown.size && !state.syncing ->
        stringResource(Res.string.offline_saved_partial, state.savedCount, state.shown.size)
    else -> pluralStringResource(Res.plurals.offline_saved_count, state.savedCount, state.savedCount)
}

/** The line under the count, and whether it reports a problem. */
@Composable
private fun statusLine(state: OfflineRecipesState): Pair<String, Boolean> {
    val status = state.status
    return when {
        status is OfflineSyncStatus.Syncing && status.total > 0 ->
            stringResource(Res.string.offline_status_syncing_count, status.done + 1, status.total) to false
        status is OfflineSyncStatus.Syncing -> stringResource(Res.string.offline_status_syncing) to false
        state.deviceFull -> stringResource(Res.string.offline_status_full) to true
        state.failedCount > 0 ->
            pluralStringResource(Res.plurals.offline_status_failed, state.failedCount, state.failedCount) to true
        state.keep == OfflineKeep.OnlyOpened && state.shown.isEmpty() ->
            stringResource(Res.string.offline_status_only_opened) to false
        else -> state.lastSynced?.let {
            stringResource(Res.string.offline_status_synced, formatSyncMoment(it)) to false
        } ?: (stringResource(Res.string.offline_status_never) to false)
    }
}

@Composable
private fun KeepSection(state: OfflineRecipesState, onIntent: (OfflineRecipesIntent) -> Unit) {
    val all = state.allCount
    val allSub = if (all == null) {
        stringResource(Res.string.offline_keep_all_sub_unknown)
    } else {
        pluralStringResource(
            Res.plurals.offline_keep_all_sub,
            all,
            all,
            formatBytes(state.estimate.bytesFor(all, state.settings.photos)),
        )
    }
    RadioSection(
        heading = stringResource(Res.string.offline_keep),
        footnote = stringResource(Res.string.offline_keep_note),
        options = listOf(
            RadioOption(OfflineKeep.All, Res.string.offline_keep_all, allSub, Icons.AutoMirrored.Rounded.MenuBook),
            RadioOption(
                OfflineKeep.PlannedAndFavorites,
                Res.string.offline_keep_planned,
                pluralStringResource(Res.plurals.offline_keep_planned_sub, state.plannedCount, state.plannedCount),
                Icons.Rounded.CalendarMonth,
            ),
            RadioOption(
                OfflineKeep.OnlyOpened,
                Res.string.offline_keep_opened,
                stringResource(Res.string.offline_keep_opened_sub),
                Icons.Rounded.Cloud,
            ),
        ),
        selected = state.keep,
        onSelect = { onIntent(OfflineRecipesIntent.KeepPicked(it)) },
    )
}

@Composable
private fun PhotosSection(state: OfflineRecipesState, onIntent: (OfflineRecipesIntent) -> Unit) {
    // The Wi-Fi switch belongs with the photos, so it sits closer than the next section.
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PhotoSizeChoice(state, onIntent)
        if (state.wifiSettingSupported) {
            SettingsCard {
                SwitchRow(
                    icon = Icons.Rounded.Wifi,
                    title = stringResource(Res.string.offline_wifi_only),
                    subtitle = stringResource(Res.string.offline_wifi_only_sub),
                    checked = state.settings.wifiOnly,
                    onCheckedChange = { onIntent(OfflineRecipesIntent.WifiOnlyChanged(it)) },
                )
            }
        }
    }
}

@Composable
private fun PhotoSizeChoice(state: OfflineRecipesState, onIntent: (OfflineRecipesIntent) -> Unit) {
    SettingsSection(
        heading = stringResource(Res.string.offline_photos),
        footnote = stringResource(
            when (state.settings.photos) {
                OfflinePhotos.Full -> Res.string.offline_photos_full_note
                OfflinePhotos.Smaller -> Res.string.offline_photos_smaller_note
                OfflinePhotos.None -> Res.string.offline_photos_none_note
            }
        ),
    ) {
        ConnectedChoice(
            options = OfflinePhotos.entries,
            selected = state.settings.photos,
            onSelect = { onIntent(OfflineRecipesIntent.PhotosPicked(it)) },
        ) { photos ->
            val [icon, label] = when (photos) {
                OfflinePhotos.Full -> Icons.Rounded.Image to Res.string.offline_photos_full
                OfflinePhotos.Smaller -> Icons.Rounded.PhotoSizeSelectSmall to Res.string.offline_photos_smaller
                OfflinePhotos.None -> Icons.Rounded.HideImage to Res.string.offline_photos_none
            }
            Icon(icon, contentDescription = null, modifier = Modifier.size(ToggleButtonDefaults.IconSize))
            Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
            Text(stringResource(label), maxLines = 1)
        }
    }
}

@Composable
private fun SavedSection(state: OfflineRecipesState, onIntent: (OfflineRecipesIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
            Text(
                stringResource(Res.string.offline_saved_recipes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            TextButton(onClick = { onIntent(OfflineRecipesIntent.SeeAllOpened) }) {
                Text(stringResource(Res.string.offline_see_all, state.shown.size))
            }
        }
        SettingsCard {
            state.shown.take(SAVED_PREVIEW_ROWS).forEachIndexed { index, recipe ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SavedRecipeRow(recipe, thumbnail = 48.dp, photosOff = state.settings.photos == OfflinePhotos.None)
            }
        }
    }
}

@Composable
private fun SavedRecipeRow(
    recipe: OfflineRecipe,
    thumbnail: Dp,
    photosOff: Boolean,
    trailing: (@Composable () -> Unit)? = null,
) {
    val dimmed = recipe.status != OfflineRecipeStatus.Saved
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = thumbnail + 16.dp)
            .padding(start = 8.dp, end = if (trailing == null) 16.dp else 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        AsyncImage(
            model = recipe.image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = if (dimmed) 0.6f else 1f,
            modifier = Modifier
                .size(thumbnail)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Column(Modifier.weight(1f)) {
            Text(
                recipe.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = if (trailing == null) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            val [meta, isError] = rowMeta(recipe, photosOff)
            Text(
                meta,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (trailing != null) trailing() else RowStatusIcon(recipe)
    }
}

@Composable
private fun rowMeta(recipe: OfflineRecipe, photosOff: Boolean): Pair<String, Boolean> = when {
    recipe.deviceFull && recipe.status != OfflineRecipeStatus.Saved ->
        stringResource(Res.string.offline_row_full) to true
    recipe.status == OfflineRecipeStatus.Failed -> stringResource(Res.string.offline_row_failed) to true
    recipe.status == OfflineRecipeStatus.Downloading -> stringResource(Res.string.offline_row_downloading) to false
    recipe.status == OfflineRecipeStatus.Queued -> stringResource(Res.string.offline_row_queued) to false
    recipe.photoBytes == 0L && !photosOff ->
        stringResource(Res.string.offline_row_no_photo, formatBytes(recipe.totalBytes)) to false
    else -> formatBytes(recipe.totalBytes) to false
}

@Composable
private fun RowStatusIcon(recipe: OfflineRecipe) {
    when (recipe.status) {
        OfflineRecipeStatus.Downloading -> {
            val label = stringResource(Res.string.offline_state_downloading)
            CircularProgressIndicator(
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(22.dp).semantics { contentDescription = label },
            )
        }
        OfflineRecipeStatus.Failed -> StatusIcon(
            Icons.Rounded.Error,
            stringResource(Res.string.offline_state_failed),
            MaterialTheme.colorScheme.error,
        )
        OfflineRecipeStatus.Queued -> StatusIcon(
            Icons.Rounded.Schedule,
            stringResource(Res.string.offline_row_queued),
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OfflineRecipeStatus.Saved -> StatusIcon(
            Icons.Rounded.DownloadDone,
            stringResource(Res.string.offline_state_saved),
            MaterialTheme.colorScheme.tertiary,
        )
    }
}

@Composable
private fun StatusIcon(icon: ImageVector, label: String, tint: androidx.compose.ui.graphics.Color) {
    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
}

/** Every saved recipe, largest first, each removable on its own. The caller supplies the header. */
@Composable
private fun SavedRecipesList(
    state: OfflineRecipesState,
    onIntent: (OfflineRecipesIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(bottom = 32.dp)) {
        if (state.shown.isEmpty()) {
            Text(
                stringResource(Res.string.offline_saved_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp, horizontal = 4.dp),
            )
            return@Column
        }
        SettingsCard {
            state.shown.forEachIndexed { index, recipe ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SavedRecipeRow(recipe, thumbnail = 56.dp, photosOff = state.settings.photos == OfflinePhotos.None) {
                    IconButton(onClick = { onIntent(OfflineRecipesIntent.RemoveOne(recipe.id)) }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = stringResource(Res.string.offline_remove_one, recipe.name),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmDownloadAllDialog(state: OfflineRecipesState, onIntent: (OfflineRecipesIntent) -> Unit) {
    val count = state.allCount
    val photoWord = stringResource(
        when (state.settings.photos) {
            OfflinePhotos.Full -> Res.string.offline_photo_word_full
            OfflinePhotos.Smaller -> Res.string.offline_photo_word_smaller
            OfflinePhotos.None -> Res.string.offline_photo_word_none
        }
    )
    val body = buildString {
        append(
            if (count == null) {
                stringResource(Res.string.offline_confirm_body_unknown, photoWord)
            } else {
                stringResource(
                    Res.string.offline_confirm_body,
                    formatBytes(state.estimate.bytesFor(count, state.settings.photos)),
                    photoWord,
                )
            }
        )
        if (state.wifiSettingSupported && state.settings.wifiOnly) {
            append(' ')
            append(stringResource(Res.string.offline_confirm_wifi))
        }
    }
    AlertDialog(
        onDismissRequest = { onIntent(OfflineRecipesIntent.DownloadAllDismissed) },
        icon = { Icon(Icons.Rounded.Download, contentDescription = null) },
        title = {
            Text(
                if (count == null) stringResource(Res.string.offline_confirm_title_unknown)
                else pluralStringResource(Res.plurals.offline_confirm_title, count, count)
            )
        },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = { onIntent(OfflineRecipesIntent.DownloadAllConfirmed) }) {
                Text(stringResource(Res.string.offline_confirm_download))
            }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(OfflineRecipesIntent.DownloadAllDismissed) }) {
                Text(stringResource(Res.string.offline_cancel))
            }
        },
    )
}

/** Shows "Offline copies removed" while a removal is pending; Undo cancels it, anything else commits it. */
@Composable
private fun RemovedSnackbar(
    pending: Boolean,
    snackbar: SnackbarHostState,
    onIntent: (OfflineRecipesIntent) -> Unit,
) {
    val message = stringResource(Res.string.offline_removed)
    val undo = stringResource(Res.string.offline_undo)
    val currentOnIntent by rememberUpdatedState(onIntent)
    val currentPending by rememberUpdatedState(pending)
    // Leaving while the snackbar is up still removes the copies (the two-pane ViewModel outlives the pane).
    DisposableEffect(Unit) {
        onDispose { if (currentPending) currentOnIntent(OfflineRecipesIntent.RemoveAllCommitted) }
    }
    LaunchedEffect(pending) {
        if (!pending) return@LaunchedEffect
        val result = snackbar.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Short)
        currentOnIntent(
            if (result == SnackbarResult.ActionPerformed) OfflineRecipesIntent.RemoveAllUndone
            else OfflineRecipesIntent.RemoveAllCommitted
        )
    }
}

@Preview
@Composable
private fun OfflineRecipesPreview() = OpenSimmerTheme(darkTheme = false) {
    OfflineRecipesScreen(
        state = OfflineRecipesState(
            saved = listOf("Miso Salmon", "Shakshuka").map {
                OfflineRecipe(it, it, OfflineRecipeStatus.Saved, textBytes = 12_000, photoBytes = 900_000, image = "")
            },
            serverCount = 42,
        ),
        onIntent = {},
        onBack = {},
        snackbar = remember { SnackbarHostState() },
    )
}
