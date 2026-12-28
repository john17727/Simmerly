package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CommentsDisabled
import androidx.compose.material.icons.rounded.CropLandscape
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditOff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.displayName
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.profile.presentation.components.LinkRow
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsCard
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsNotice
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsSection
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.profile.presentation.components.SwitchRow
import dev.juanrincon.opensimmer.profile.presentation.components.cssLinearGradient
import dev.juanrincon.opensimmer.profile.presentation.orbit.HouseholdChange
import dev.juanrincon.opensimmer.profile.presentation.orbit.HouseholdSettingsIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.HouseholdSettingsState
import dev.juanrincon.opensimmer.profile.presentation.orbit.HouseholdSwitch
import dev.juanrincon.opensimmer.profile.presentation.orbit.RenameDialog
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.datetime.DayOfWeek
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.*

private val HeroShape = RoundedCornerShape(20.dp)
private val TileShape = RoundedCornerShape(16.dp)

/** Mealie's week starts are any day; listed from Sunday as Mealie numbers them. */
private val WeekDays = listOf(DayOfWeek.SUNDAY) + DayOfWeek.entries.filter { it != DayOfWeek.SUNDAY }

/** Household settings as its own phone screen; the week picker is a bottom sheet here. */
@Composable
fun HouseholdSettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HouseholdSettingsViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    SendOpenedOnce(viewModel)
    HouseholdSettingsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The phone screen drawn from state, with its sheets and snackbars. */
@Composable
internal fun HouseholdSettingsScreen(
    state: HouseholdSettingsState,
    onEvent: (HouseholdSettingsIntent) -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.profile_row_household_settings),
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        HouseholdSettingsBody(
            state = state,
            onEvent = onEvent,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        )
    }
    HouseholdSettingsOverlays(state, onEvent, snackbar, asSheet = true)
}

/**
 * Household settings in the foldable and desktop detail pane, under the caller's header. The caller
 * scrolls and places [snackbar]'s host; the week picker is a centred dialog.
 */
@Composable
fun HouseholdSettingsPaneRoute(
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    viewModel: HouseholdSettingsViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    SendOpenedOnce(viewModel)
    HouseholdSettingsBody(state, viewModel::onEvent, modifier.fillMaxWidth())
    HouseholdSettingsOverlays(state, viewModel::onEvent, snackbar, asSheet = false)
}

/** Once per opening, surviving rotation but not closing and reopening. */
@Composable
private fun SendOpenedOnce(viewModel: HouseholdSettingsViewModel) {
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            viewModel.onEvent(HouseholdSettingsIntent.Opened)
        }
    }
}

@Composable
internal fun HouseholdSettingsBody(
    state: HouseholdSettingsState,
    onEvent: (HouseholdSettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val householdName = state.name.ifBlank { stringResource(Res.string.household_your_household) }
    Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = modifier) {
        if (state.isOffline) {
            SettingsNotice(
                icon = Icons.Rounded.CloudOff,
                title = stringResource(Res.string.household_offline_title),
                body = state.syncedAt?.let { stringResource(Res.string.household_offline_body, formatSyncMoment(it)) }
                    ?: stringResource(Res.string.household_offline_body_unknown),
            )
        }
        if (!state.canManage && state.loaded) {
            SettingsNotice(
                icon = Icons.Rounded.Lock,
                title = stringResource(Res.string.household_view_only_title),
                body = stringResource(Res.string.household_view_only_body),
            )
        }
        HouseholdHero(state, onRename = { onEvent(HouseholdSettingsIntent.RenameClicked) })

        SettingsSection(heading = stringResource(Res.string.household_section_meal_plan)) {
            SettingsCard {
                LinkRow(
                    icon = Icons.Rounded.CalendarMonth,
                    title = stringResource(Res.string.household_week_start),
                    subtitle = stringResource(Res.string.household_week_start_sub),
                    value = state.preferences.firstDayOfWeek.displayName(),
                    trailing = if (state.canEdit) Icons.Rounded.ChevronRight else null,
                    enabled = state.canEdit,
                    onClick = { onEvent(HouseholdSettingsIntent.WeekPickerOpened) },
                )
            }
        }

        SettingsSection(heading = stringResource(Res.string.household_section_privacy)) {
            SettingsCard {
                HouseholdSwitchRow(HouseholdSwitch.PrivateHousehold, state, householdName, onEvent, minHeight = 72)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                HouseholdSwitchRow(HouseholdSwitch.LockRecipeEdits, state, householdName, onEvent, minHeight = 72)
            }
        }

        SettingsSection(
            heading = stringResource(Res.string.household_section_defaults),
            footnote = stringResource(Res.string.household_defaults_note),
        ) {
            SettingsCard {
                listOf(
                    HouseholdSwitch.RecipePublic,
                    HouseholdSwitch.ShowNutrition,
                    HouseholdSwitch.ShowAssets,
                    HouseholdSwitch.LandscapeView,
                    HouseholdSwitch.DisableComments,
                ).forEachIndexed { index, switch ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    HouseholdSwitchRow(switch, state, householdName, onEvent)
                }
            }
        }

        Text(
            stringResource(Res.string.household_footer, householdName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** The household's name on a soft accent gradient, with the member count and group under it. */
@Composable
private fun HouseholdHero(state: HouseholdSettingsState, onRename: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val brush = remember(scheme.primaryContainer, scheme.surfaceContainerLowest) {
        cssLinearGradient(160f, scheme.primaryContainer, scheme.surfaceContainerLowest, endStop = 1f)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(HeroShape)
            .background(brush)
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .shadow(2.dp, TileShape)
                .clip(TileShape)
                .background(scheme.surfaceContainerLowest),
        ) {
            Icon(Icons.Rounded.Home, null, Modifier.size(30.dp), tint = scheme.primary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                state.name,
                style = MaterialTheme.typography.headlineSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val members = if (state.memberCount == 1) stringResource(Res.string.household_members_count_one)
            else stringResource(Res.string.household_members_count, state.memberCount)
            Text(
                if (state.groupName.isBlank()) members
                else stringResource(Res.string.household_hero_sub, members, state.groupName),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        if (state.isAdmin) {
            IconButton(
                onClick = onRename,
                enabled = state.canRename,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = scheme.surfaceContainerLowest.copy(alpha = 0.7f),
                    contentColor = scheme.onSurfaceVariant,
                ),
            ) {
                Icon(Icons.Rounded.Edit, stringResource(Res.string.household_rename), Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun HouseholdSwitchRow(
    switch: HouseholdSwitch,
    state: HouseholdSettingsState,
    householdName: String,
    onEvent: (HouseholdSettingsIntent) -> Unit,
    minHeight: Int = 64,
) {
    val lockedByPrivate = switch == HouseholdSwitch.RecipePublic && state.publicLockedByPrivate
    SwitchRow(
        icon = switch.icon(),
        title = switch.title(householdName),
        subtitle = if (lockedByPrivate) stringResource(Res.string.household_public_locked)
        else switch.subtitle(state, householdName),
        checked = state.isOn(switch),
        enabled = state.canEdit && !lockedByPrivate,
        onCheckedChange = { onEvent(HouseholdSettingsIntent.Toggled(switch, it)) },
        modifier = Modifier.heightIn(min = minHeight.dp),
    )
}

private fun HouseholdSwitch.icon() = when (this) {
    HouseholdSwitch.PrivateHousehold -> Icons.Rounded.VisibilityOff
    HouseholdSwitch.LockRecipeEdits -> Icons.Rounded.EditOff
    HouseholdSwitch.RecipePublic -> Icons.Rounded.Public
    HouseholdSwitch.ShowNutrition -> Icons.Rounded.Restaurant
    HouseholdSwitch.ShowAssets -> Icons.Rounded.AttachFile
    HouseholdSwitch.LandscapeView -> Icons.Rounded.CropLandscape
    HouseholdSwitch.DisableComments -> Icons.Rounded.CommentsDisabled
}

@Composable
private fun HouseholdSwitch.title(householdName: String): String = when (this) {
    HouseholdSwitch.PrivateHousehold -> stringResource(Res.string.household_private)
    HouseholdSwitch.LockRecipeEdits -> stringResource(Res.string.household_lock_edits, householdName)
    HouseholdSwitch.RecipePublic -> stringResource(Res.string.household_public)
    HouseholdSwitch.ShowNutrition -> stringResource(Res.string.household_show_nutrition)
    HouseholdSwitch.ShowAssets -> stringResource(Res.string.household_show_assets)
    HouseholdSwitch.LandscapeView -> stringResource(Res.string.household_landscape)
    HouseholdSwitch.DisableComments -> stringResource(Res.string.household_disable_comments)
}

@Composable
private fun HouseholdSwitch.subtitle(state: HouseholdSettingsState, householdName: String): String = when (this) {
    HouseholdSwitch.PrivateHousehold -> if (state.preferences.privateHousehold) {
        stringResource(Res.string.household_private_on, householdName)
    } else {
        stringResource(Res.string.household_private_off)
    }
    HouseholdSwitch.LockRecipeEdits -> stringResource(Res.string.household_lock_edits_sub)
    HouseholdSwitch.RecipePublic -> stringResource(Res.string.household_public_sub)
    HouseholdSwitch.ShowNutrition -> stringResource(Res.string.household_show_nutrition_sub)
    HouseholdSwitch.ShowAssets -> stringResource(Res.string.household_show_assets_sub)
    HouseholdSwitch.LandscapeView -> stringResource(Res.string.household_landscape_sub)
    HouseholdSwitch.DisableComments -> stringResource(Res.string.household_disable_comments_sub)
}

// region Overlays

@Composable
private fun HouseholdSettingsOverlays(
    state: HouseholdSettingsState,
    onEvent: (HouseholdSettingsIntent) -> Unit,
    snackbar: SnackbarHostState,
    asSheet: Boolean,
) {
    val householdName = state.name.ifBlank { stringResource(Res.string.household_your_household) }
    if (state.weekPickerOpen) {
        if (asSheet) WeekStartSheet(state, householdName, onEvent) else WeekStartDialog(state, householdName, onEvent)
    }
    state.renameDialog?.let { RenameHouseholdDialog(it, onEvent) }
    state.failedChange?.let { change ->
        val message = change.failureMessage(householdName)
        val retry = stringResource(Res.string.household_retry)
        LaunchedEffect(change) {
            val result = snackbar.showSnackbar(message, actionLabel = retry, duration = SnackbarDuration.Long)
            onEvent(
                if (result == SnackbarResult.ActionPerformed) HouseholdSettingsIntent.RetryClicked
                else HouseholdSettingsIntent.FailureShown
            )
        }
    }
}

@Composable
private fun HouseholdChange.failureMessage(householdName: String): String = when (this) {
    is HouseholdChange.Toggle -> {
        val title = switch.title(householdName)
        // The setting went back to the opposite of what was asked for.
        if (on) stringResource(Res.string.household_save_failed_off, title)
        else stringResource(Res.string.household_save_failed_on, title)
    }
    is HouseholdChange.WeekStart -> stringResource(Res.string.household_save_failed_week, previous.displayName())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekStartSheet(
    state: HouseholdSettingsState,
    householdName: String,
    onEvent: (HouseholdSettingsIntent) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(HouseholdSettingsIntent.WeekPickerDismissed) },
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        WeekStartContent(state, householdName, onEvent, rowHeight = 56, Modifier.padding(bottom = 24.dp).navigationBarsPadding())
    }
}

@Composable
private fun WeekStartDialog(
    state: HouseholdSettingsState,
    householdName: String,
    onEvent: (HouseholdSettingsIntent) -> Unit,
) {
    Dialog(onDismissRequest = { onEvent(HouseholdSettingsIntent.WeekPickerDismissed) }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(top = 24.dp, bottom = 16.dp)) {
                WeekStartContent(state, householdName, onEvent, rowHeight = 48)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, end = 24.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onEvent(HouseholdSettingsIntent.WeekPickerDismissed) }) {
                        Text(stringResource(Res.string.profile_cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStartContent(
    state: HouseholdSettingsState,
    householdName: String,
    onEvent: (HouseholdSettingsIntent) -> Unit,
    rowHeight: Int,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()
    Column(modifier) {
        Text(
            stringResource(Res.string.household_week_start),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 4.dp),
        )
        Text(
            stringResource(Res.string.household_week_sheet_body, householdName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp),
        )
        Column(Modifier.selectableGroup()) {
            WeekDays.forEach { day ->
                val selected = day == state.preferences.firstDayOfWeek
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = rowHeight.dp)
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = {
                                if (!selected) haptics.tick()
                                onEvent(HouseholdSettingsIntent.WeekStartPicked(day))
                            },
                        )
                        .padding(horizontal = 24.dp),
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(day.displayName(), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun RenameHouseholdDialog(dialog: RenameDialog, onEvent: (HouseholdSettingsIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onEvent(HouseholdSettingsIntent.RenameDismissed) },
        icon = { Icon(Icons.Rounded.Home, null) },
        title = { Text(stringResource(Res.string.household_rename)) },
        text = {
            SyncedOutlinedTextField(
                value = dialog.name,
                onValueChange = { onEvent(HouseholdSettingsIntent.RenameChanged(it)) },
                label = { Text(stringResource(Res.string.household_rename_label)) },
                singleLine = true,
                enabled = !dialog.saving,
                isError = dialog.failed,
                supportingText = if (dialog.failed) {
                    { Text(stringResource(Res.string.household_rename_failed)) }
                } else null,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onEvent(HouseholdSettingsIntent.RenameConfirmed) },
                enabled = dialog.name.isNotBlank() && !dialog.saving,
            ) {
                Text(stringResource(Res.string.household_rename_save))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(HouseholdSettingsIntent.RenameDismissed) }, enabled = !dialog.saving) {
                Text(stringResource(Res.string.profile_cancel))
            }
        },
    )
}

// endregion

@Preview
@Composable
private fun HouseholdSettingsPreview() = OpenSimmerTheme(darkTheme = false) {
    HouseholdSettingsScreen(
        state = HouseholdSettingsState(loaded = true, name = "Lakeside", groupName = "Family", memberCount = 3, canManage = true),
        onEvent = {},
        onBack = {},
        snackbar = remember { SnackbarHostState() },
    )
}
