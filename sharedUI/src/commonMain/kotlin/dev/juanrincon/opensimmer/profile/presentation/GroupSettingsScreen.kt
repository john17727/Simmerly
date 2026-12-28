package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.flow.drop
import dev.juanrincon.opensimmer.profile.domain.AiRole
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsCard
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsNotice
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsSection
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenHeader
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.profile.presentation.components.SwitchRow
import dev.juanrincon.opensimmer.profile.presentation.components.cssLinearGradient
import dev.juanrincon.opensimmer.profile.presentation.orbit.GroupChange
import dev.juanrincon.opensimmer.profile.presentation.orbit.GroupSettingsIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.GroupSettingsState
import dev.juanrincon.opensimmer.profile.presentation.orbit.KeyValueField
import dev.juanrincon.opensimmer.profile.presentation.orbit.KeyValueKind
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProviderEditor
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProviderField
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProviderTest
import dev.juanrincon.opensimmer.profile.presentation.orbit.RenameDialog
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.*

private val HeroShape = RoundedCornerShape(20.dp)
private val TileShape = RoundedCornerShape(16.dp)
private val CardShape = RoundedCornerShape(12.dp)
private val ChipShape = RoundedCornerShape(6.dp)

/** Group settings as its own phone screen; pickers and the provider editor are bottom sheets here. */
@Composable
fun GroupSettingsRoute(
    onBack: () -> Unit,
    onOpenPrompts: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GroupSettingsViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    SendOpenedOnce(viewModel)
    GroupSettingsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onOpenPrompts = onOpenPrompts,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The phone screen drawn from state, with its sheets and snackbars. */
@Composable
internal fun GroupSettingsScreen(
    state: GroupSettingsState,
    onEvent: (GroupSettingsIntent) -> Unit,
    onBack: () -> Unit,
    onOpenPrompts: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.profile_row_group_settings),
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        GroupSettingsBody(
            state = state,
            onEvent = onEvent,
            onOpenPrompts = onOpenPrompts,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        )
    }
    GroupSettingsOverlays(state, onEvent, snackbar, asSheet = true)
}

/**
 * Group settings in the foldable and desktop detail pane, under the caller's header. The caller
 * scrolls and places [snackbar]'s host; pickers and the provider editor are centred dialogs.
 */
@Composable
fun GroupSettingsPaneRoute(
    snackbar: SnackbarHostState,
    onOpenPrompts: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GroupSettingsViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    SendOpenedOnce(viewModel)
    GroupSettingsBody(state, viewModel::onEvent, onOpenPrompts, modifier.fillMaxWidth())
    GroupSettingsOverlays(state, viewModel::onEvent, snackbar, asSheet = false)
}

/**
 * Group settings in the detail pane with its own header, and the AI prompts and prompt editor
 * opening inside the same pane: settings → prompts → one prompt.
 */
@Composable
fun GroupSettingsPane(
    breadcrumb: String,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
) {
    // Null is the settings; PROMPTS_PAGE the list; "prompt:<name>" one prompt.
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    val prompt = page?.let(::promptOfPage)
    when {
        prompt != null -> {
            val close = { page = PROMPTS_PAGE }
            BackHandler(onBack = close)
            AiPromptEditPaneRoute(name = prompt, onClose = close, snackbar = snackbar)
        }
        page == PROMPTS_PAGE -> {
            val close = { page = null }
            BackHandler(onBack = close)
            SubScreenHeader(
                breadcrumb = stringResource(Res.string.profile_row_group_settings),
                title = stringResource(Res.string.group_prompts),
                onBack = close,
            )
            AiPromptsPaneRoute(onOpenPrompt = { page = promptPage(it) })
        }
        else -> {
            SubScreenHeader(
                breadcrumb = breadcrumb,
                title = stringResource(Res.string.profile_row_group_settings),
                onBack = onBack,
            )
            GroupSettingsPaneRoute(snackbar = snackbar, onOpenPrompts = { page = PROMPTS_PAGE })
        }
    }
}

/** Group settings' [ProfileDestinations.Sub.page] for the AI prompts list. */
internal const val PROMPTS_PAGE = "prompts"

private const val PROMPT_PAGE_PREFIX = "prompt:"

/** The page of one prompt. */
internal fun promptPage(name: String) = PROMPT_PAGE_PREFIX + name

/** The prompt a page opens, or null when it isn't one prompt. */
internal fun promptOfPage(page: String): String? = page.removePrefix(PROMPT_PAGE_PREFIX).takeIf { page.startsWith(PROMPT_PAGE_PREFIX) }

/** Once per opening, surviving rotation but not closing and reopening. */
@Composable
private fun SendOpenedOnce(viewModel: GroupSettingsViewModel) {
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            viewModel.onEvent(GroupSettingsIntent.Opened)
        }
    }
}

@Composable
private fun groupName(state: GroupSettingsState) = state.name.ifBlank { stringResource(Res.string.group_your_group) }

@Composable
internal fun GroupSettingsBody(
    state: GroupSettingsState,
    onEvent: (GroupSettingsIntent) -> Unit,
    onOpenPrompts: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                body = stringResource(Res.string.group_view_only_body),
            )
        }
        GroupHero(state, onRename = { onEvent(GroupSettingsIntent.RenameClicked) })

        SettingsSection(heading = stringResource(Res.string.group_section_privacy)) {
            SettingsCard {
                SwitchRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = stringResource(Res.string.group_private),
                    subtitle = stringResource(
                        if (state.preferences.privateGroup) Res.string.group_private_on else Res.string.group_private_off
                    ),
                    checked = state.preferences.privateGroup,
                    enabled = state.canEdit,
                    onCheckedChange = { onEvent(GroupSettingsIntent.PrivateToggled(it)) },
                    modifier = Modifier.heightIn(min = 72.dp),
                )
            }
        }

        if (state.ai != null) AiSection(state, onEvent)
        if (state.showProviders) ProvidersSection(state, onEvent)
        // Hidden on servers without prompts (before Mealie 3.30): fetching them fails there.
        if (state.showProviders && state.prompts != null) PromptsRow(state, onOpenPrompts)

        Text(
            stringResource(Res.string.group_footer, groupName(state)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** The group's name on a soft accent gradient, with how many households and people are in it. */
@Composable
private fun GroupHero(state: GroupSettingsState, onRename: () -> Unit) {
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
            Icon(Icons.Rounded.Groups, null, Modifier.size(30.dp), tint = scheme.primary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                state.name,
                style = MaterialTheme.typography.headlineSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val households = state.householdCount?.let {
                if (it == 1) stringResource(Res.string.group_households_one) else stringResource(Res.string.group_households, it)
            }
            val people = state.memberCount?.let {
                if (it == 1) stringResource(Res.string.group_people_one) else stringResource(Res.string.group_people, it)
            }
            val counts = when {
                households != null && people != null -> stringResource(Res.string.group_hero_sub, households, people)
                else -> households ?: people
            }
            if (counts != null) {
                Text(counts, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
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
                Icon(Icons.Rounded.Edit, stringResource(Res.string.group_rename), Modifier.size(22.dp))
            }
        }
    }
}

// region AI

@Composable
private fun AiSection(state: GroupSettingsState, onEvent: (GroupSettingsIntent) -> Unit) {
    val ai = state.ai ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Text(
                stringResource(Res.string.group_section_ai),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusChip(on = state.aiEnabled)
        }
        when {
            ai.providers.isNotEmpty() -> SettingsCard {
                AiRole.entries.forEach { role ->
                    if (role != AiRole.Main) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    RoleRow(role, state, onClick = { onEvent(GroupSettingsIntent.RoleClicked(role)) })
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = stringResource(Res.string.group_enrich),
                    subtitle = stringResource(
                        if (state.aiEnabled) Res.string.group_enrich_sub else Res.string.group_enrich_needs_main
                    ),
                    checked = ai.enrichNonAiImports && state.aiEnabled,
                    enabled = state.canEdit && state.aiEnabled,
                    onCheckedChange = { onEvent(GroupSettingsIntent.EnrichToggled(it)) },
                    modifier = Modifier.heightIn(min = 72.dp),
                )
            }
            state.canEdit -> AiEmptyState(onAdd = { onEvent(GroupSettingsIntent.AddProviderClicked) })
            else -> Text(
                stringResource(Res.string.group_ai_off_member),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun StatusChip(on: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Text(
        stringResource(if (on) Res.string.group_ai_on else Res.string.group_ai_off),
        style = MaterialTheme.typography.labelMedium,
        color = if (on) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
        modifier = Modifier
            .clip(ChipShape)
            .background(if (on) scheme.tertiaryContainer else scheme.surfaceContainerHigh)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

private fun AiRole.icon(): ImageVector = when (this) {
    AiRole.Main -> Icons.Rounded.AutoAwesome
    AiRole.Photos -> Icons.Rounded.PhotoCamera
    AiRole.Videos -> Icons.Rounded.Videocam
}

@Composable
private fun AiRole.title() = stringResource(
    when (this) {
        AiRole.Main -> Res.string.group_role_main
        AiRole.Photos -> Res.string.group_role_photos
        AiRole.Videos -> Res.string.group_role_videos
    }
)

@Composable
private fun AiRole.subtitle() = stringResource(
    when (this) {
        AiRole.Main -> Res.string.group_role_main_sub
        AiRole.Photos -> Res.string.group_role_photos_sub
        AiRole.Videos -> Res.string.group_role_videos_sub
    }
)

@Composable
private fun AiRole.pickBody() = stringResource(
    when (this) {
        AiRole.Main -> Res.string.group_role_main_pick
        AiRole.Photos -> Res.string.group_role_photos_pick
        AiRole.Videos -> Res.string.group_role_videos_pick
    }
)

/** What a role reads when nothing is picked, on its row. */
@Composable
private fun AiRole.noneValue() =
    stringResource(if (this == AiRole.Main) Res.string.group_role_none else Res.string.group_role_off)

/** The same, as the picker's first option. */
@Composable
private fun AiRole.noneOption() =
    stringResource(if (this == AiRole.Main) Res.string.group_role_main_none else Res.string.group_role_off)

@Composable
private fun RoleRow(role: AiRole, state: GroupSettingsState, onClick: () -> Unit) {
    val enabled = state.canPick(role)
    // Locked rows dim, as the design's switches do; view-only and offline rows also lose the chevron.
    val dimmed = !enabled
    val picked = state.providerName(state.ai?.providerFor(role))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (dimmed) DISABLED_ALPHA else 1f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 64.dp)
            .padding(start = 16.dp, end = if (state.canEdit) 12.dp else 16.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(role.icon(), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(role.title(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(role.subtitle(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            picked ?: role.noneValue(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 112.dp),
        )
        if (state.canEdit) Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
    }
}

private const val DISABLED_ALPHA = 0.45f

@Composable
private fun AiEmptyState(onAdd: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    SettingsCard {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp).clip(CircleShape).background(scheme.primaryContainer),
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = scheme.onPrimaryContainer)
            }
            Text(
                stringResource(Res.string.group_ai_empty_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(Res.string.group_ai_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onAdd, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                Text(stringResource(Res.string.group_add_provider), Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun ProvidersSection(state: GroupSettingsState, onEvent: (GroupSettingsIntent) -> Unit) {
    val ai = state.ai ?: return
    SettingsSection(heading = stringResource(Res.string.group_section_providers)) {
        SettingsCard {
            ai.providers.forEach { provider ->
                val details = state.providerDetails[provider.id]
                val roles = ai.rolesOf(provider.id).map { it.shortName() }
                val uses = if (roles.isEmpty()) stringResource(Res.string.group_provider_unused) else roles.joinToString(", ")
                ProviderRow(
                    icon = if (details?.baseUrl.isNullOrBlank()) Icons.Rounded.AutoAwesome else Icons.Rounded.Dns,
                    name = provider.name,
                    subtitle = details?.model?.let { stringResource(Res.string.group_provider_sub, it, uses) } ?: uses,
                    onClick = { onEvent(GroupSettingsIntent.ProviderClicked(provider.id)) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onEvent(GroupSettingsIntent.AddProviderClicked) }
                    .defaultMinSize(minHeight = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(Res.string.group_add_provider),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun AiRole.shortName() = if (this == AiRole.Main) stringResource(Res.string.group_use_main) else title()

@Composable
private fun ProviderRow(icon: ImageVector, name: String, subtitle: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 64.dp)
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
    }
}

// endregion

@Composable
private fun PromptsRow(state: GroupSettingsState, onClick: () -> Unit) {
    val prompts = state.prompts ?: return
    val parts = listOfNotNull(
        stringResource(Res.string.group_prompts_sub_global).takeIf { prompts.globalInstructions != null },
        prompts.changedCount.takeIf { it > 0 }?.let { stringResource(Res.string.group_prompts_sub_changed, it) },
    )
    SettingsCard {
        ProviderRow(
            icon = Icons.Rounded.EditNote,
            name = stringResource(Res.string.group_prompts),
            subtitle = parts.joinToString(" · ").ifEmpty { stringResource(Res.string.group_prompts_sub_default) },
            onClick = onClick,
        )
    }
}

// region Overlays

@Composable
private fun GroupSettingsOverlays(
    state: GroupSettingsState,
    onEvent: (GroupSettingsIntent) -> Unit,
    snackbar: SnackbarHostState,
    asSheet: Boolean,
) {
    state.pickerRole?.let { role ->
        if (asSheet) RolePickerSheet(role, state, onEvent) else RolePickerDialog(role, state, onEvent)
    }
    state.editor?.let { editor ->
        if (asSheet) ProviderEditorSheet(editor, onEvent) else ProviderEditorDialog(editor, onEvent)
        if (editor.confirmDelete) DeleteProviderDialog(editor, state, onEvent)
    }
    state.renameDialog?.let { RenameGroupDialog(it, onEvent) }
    state.failedChange?.let { change ->
        val message = change.failureMessage()
        val retry = stringResource(Res.string.household_retry)
        LaunchedEffect(change) {
            val result = snackbar.showSnackbar(message, actionLabel = retry, duration = SnackbarDuration.Long)
            onEvent(
                if (result == SnackbarResult.ActionPerformed) GroupSettingsIntent.RetryClicked
                else GroupSettingsIntent.FailureShown
            )
        }
    }
}

@Composable
private fun GroupChange.failureMessage(): String = when (this) {
    // The setting went back to the opposite of what was asked for.
    is GroupChange.PrivateGroup -> stringResource(
        if (on) Res.string.group_save_failed_off else Res.string.group_save_failed_on,
        stringResource(Res.string.group_private),
    )
    is GroupChange.EnrichImports -> stringResource(
        if (on) Res.string.group_save_failed_off else Res.string.group_save_failed_on,
        stringResource(Res.string.group_enrich),
    )
    is GroupChange.Role -> stringResource(Res.string.group_save_failed_role, role.title(), previous ?: role.noneValue())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RolePickerSheet(role: AiRole, state: GroupSettingsState, onEvent: (GroupSettingsIntent) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(GroupSettingsIntent.PickerDismissed) },
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        RolePickerContent(role, state, onEvent, rowHeight = 64, Modifier.padding(bottom = 24.dp).navigationBarsPadding())
    }
}

@Composable
private fun RolePickerDialog(role: AiRole, state: GroupSettingsState, onEvent: (GroupSettingsIntent) -> Unit) {
    Dialog(onDismissRequest = { onEvent(GroupSettingsIntent.PickerDismissed) }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(top = 24.dp, bottom = 16.dp)) {
                RolePickerContent(role, state, onEvent, rowHeight = 56)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, end = 24.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onEvent(GroupSettingsIntent.PickerDismissed) }) {
                        Text(stringResource(Res.string.profile_cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun RolePickerContent(
    role: AiRole,
    state: GroupSettingsState,
    onEvent: (GroupSettingsIntent) -> Unit,
    rowHeight: Int,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()
    val current = state.ai?.providerFor(role)
    val options = listOf<Pair<String?, Pair<String, String?>>>(null to (role.noneOption() to null)) +
        state.ai?.providers.orEmpty().map { provider ->
            val details = state.providerDetails[provider.id]
            val sub = details?.let { d -> listOfNotNull(d.model, d.baseUrl?.hostOf() ?: OPENAI_HOST).joinToString(" · ") }
            provider.id to (provider.name to sub)
        }
    Column(modifier) {
        Text(
            role.title(),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 4.dp),
        )
        Text(
            role.pickBody(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp),
        )
        Column(Modifier.selectableGroup()) {
            options.forEach { [id, label] ->
                val selected = id == current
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
                                onEvent(GroupSettingsIntent.RolePicked(id))
                            },
                        )
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Column {
                        Text(label.first, style = MaterialTheme.typography.bodyLarge)
                        label.second?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Text(
            stringResource(Res.string.group_pick_foot),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp).padding(top = 12.dp),
        )
    }
}

private const val OPENAI_HOST = "api.openai.com"

/** "http://ollama.home.lan:11434/v1" → "ollama.home.lan:11434". */
private fun String.hostOf(): String = substringAfter("://").substringBefore('/').ifBlank { this }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderEditorSheet(editor: ProviderEditor, onEvent: (GroupSettingsIntent) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(GroupSettingsIntent.EditorDismissed) },
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            EditorHeading(editor)
            EditorFields(editor, onEvent, twoColumns = false)
            EditorAdvanced(editor, onEvent)
            EditorStatus(editor)
            EditorActions(editor, onEvent, Modifier.padding(top = 16.dp, start = 24.dp, end = 24.dp))
        }
    }
}

@Composable
private fun ProviderEditorDialog(editor: ProviderEditor, onEvent: (GroupSettingsIntent) -> Unit) {
    Dialog(
        onDismissRequest = { onEvent(GroupSettingsIntent.EditorDismissed) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.padding(24.dp).widthIn(max = 600.dp).fillMaxWidth().heightIn(max = 856.dp),
        ) {
            Column(Modifier.padding(top = 24.dp, bottom = 20.dp)) {
                EditorHeading(editor)
                val scroll = rememberScrollState()
                if (scroll.canScrollBackward) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.weight(1f, fill = false).verticalScroll(scroll).padding(top = 8.dp)) {
                    EditorFields(editor, onEvent, twoColumns = true)
                    EditorAdvanced(editor, onEvent)
                    EditorStatus(editor)
                }
                if (scroll.canScrollForward) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                EditorActions(editor, onEvent, Modifier.padding(top = 16.dp, start = 24.dp, end = 24.dp))
            }
        }
    }
}

@Composable
private fun EditorHeading(editor: ProviderEditor) {
    Text(
        if (editor.isAdd) stringResource(Res.string.group_editor_add)
        else stringResource(Res.string.group_editor_edit, editor.savedName),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 4.dp),
    )
    Text(
        stringResource(Res.string.group_editor_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp),
    )
}

@Composable
private fun EditorFields(editor: ProviderEditor, onEvent: (GroupSettingsIntent) -> Unit, twoColumns: Boolean) {
    if (editor.loading) {
        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val errors = if (editor.showErrors) editor.errors else emptySet()
    val enabled = !editor.saving
    val change = { field: ProviderField -> { value: String -> onEvent(GroupSettingsIntent.FieldChanged(field, value)) } }
    val name = @Composable { m: Modifier ->
        EditorField(
            value = editor.name, onValueChange = change(ProviderField.Name),
            label = stringResource(Res.string.group_field_name),
            help = stringResource(Res.string.group_field_name_help),
            error = ProviderField.Name in errors, enabled = enabled, modifier = m,
        )
    }
    val url = @Composable { m: Modifier ->
        EditorField(
            value = editor.baseUrl, onValueChange = change(ProviderField.BaseUrl),
            label = stringResource(Res.string.group_field_url),
            placeholder = stringResource(Res.string.group_field_url_placeholder),
            help = stringResource(if (editor.isAdd) Res.string.group_field_url_help_add else Res.string.group_field_url_help_edit),
            keyboardType = KeyboardType.Uri, enabled = enabled, modifier = m,
        )
    }
    val key = @Composable { m: Modifier ->
        SecretField(
            initial = editor.apiKey,
            resetKey = editor.id,
            onValueChange = change(ProviderField.ApiKey),
            label = stringResource(Res.string.group_field_key),
            placeholder = if (editor.isAdd) null else stringResource(Res.string.group_field_key_placeholder_saved),
            help = stringResource(
                when {
                    editor.isAdd -> Res.string.group_field_key_help_add
                    editor.baseUrlChanged -> Res.string.group_field_key_help_moved
                    else -> Res.string.group_field_key_help_edit
                }
            ),
            error = ProviderField.ApiKey in errors, enabled = enabled, modifier = m,
        )
    }
    val model = @Composable { m: Modifier ->
        EditorField(
            value = editor.model, onValueChange = change(ProviderField.Model),
            label = stringResource(Res.string.group_field_model),
            placeholder = stringResource(Res.string.group_field_model_placeholder),
            help = stringResource(Res.string.group_field_model_help),
            error = ProviderField.Model in errors, enabled = enabled, modifier = m,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(horizontal = 24.dp)) {
        if (twoColumns) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { name(Modifier.weight(1f)); url(Modifier.weight(1f)) }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { key(Modifier.weight(1f)); model(Modifier.weight(1f)) }
        } else {
            name(Modifier.fillMaxWidth())
            url(Modifier.fillMaxWidth())
            key(Modifier.fillMaxWidth())
            model(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun EditorField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    help: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: Boolean = false,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    inputTransformation: InputTransformation? = null,
) {
    SyncedOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = { Text(if (error) stringResource(Res.string.group_field_required) else help) },
        isError = error,
        singleLine = true,
        enabled = enabled,
        inputTransformation = inputTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier,
    )
}

/** The API key, hidden as it's typed. Its text lives in the field and is reported up on each change. */
@Composable
private fun SecretField(
    initial: String,
    resetKey: Any?,
    onValueChange: (String) -> Unit,
    label: String,
    help: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: Boolean = false,
    enabled: Boolean = true,
) {
    val field = rememberSaveable(resetKey, saver = TextFieldState.Saver) { TextFieldState(initial) }
    val currentOnChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.drop(1).collect { currentOnChange(it) }
    }
    OutlinedSecureTextField(
        state = field,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = { Text(if (error) stringResource(Res.string.group_field_required) else help) },
        isError = error,
        enabled = enabled,
        modifier = modifier,
    )
}

@Composable
private fun EditorAdvanced(editor: ProviderEditor, onEvent: (GroupSettingsIntent) -> Unit) {
    if (editor.loading) return
    val headers = editor.headers.count { it.saved || it.key.isNotBlank() }
    val params = editor.params.count { it.saved || it.key.isNotBlank() }
    val extras = listOfNotNull(
        headers.takeIf { it > 0 }?.let {
            if (it == 1) stringResource(Res.string.group_advanced_headers_one) else stringResource(Res.string.group_advanced_headers, it)
        },
        params.takeIf { it > 0 }?.let {
            if (it == 1) stringResource(Res.string.group_advanced_params_one) else stringResource(Res.string.group_advanced_params, it)
        },
    ).joinToString(", ").ifEmpty { stringResource(Res.string.group_advanced_none) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .clickable(role = Role.Button) { onEvent(GroupSettingsIntent.AdvancedToggled) }
            .defaultMinSize(minHeight = 56.dp)
            .padding(start = 24.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.group_advanced), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                stringResource(Res.string.group_advanced_summary, editor.timeout.ifBlank { "–" }, extras),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            if (editor.advancedOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (!editor.advancedOpen) return
    val errors = if (editor.showErrors) editor.errors else emptySet()
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp),
    ) {
        EditorField(
            value = editor.timeout,
            onValueChange = { onEvent(GroupSettingsIntent.FieldChanged(ProviderField.Timeout, it)) },
            label = stringResource(Res.string.group_field_timeout),
            help = stringResource(Res.string.group_field_timeout_help),
            error = ProviderField.Timeout in errors,
            keyboardType = KeyboardType.Number,
            // As the view model does: only digits.
            inputTransformation = {
                val digits = asCharSequence().filter(Char::isDigit)
                if (digits.length != length) replace(0, length, digits)
            },
            enabled = !editor.saving,
            modifier = Modifier.widthIn(max = 276.dp).fillMaxWidth(),
        )
        KeyValueGroup(editor, KeyValueKind.Header, onEvent)
        KeyValueGroup(editor, KeyValueKind.Param, onEvent)
        Text(
            stringResource(Res.string.group_kv_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun KeyValueGroup(editor: ProviderEditor, kind: KeyValueKind, onEvent: (GroupSettingsIntent) -> Unit) {
    val rows = editor.rows(kind)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(if (kind == KeyValueKind.Header) Res.string.group_headers else Res.string.group_params),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        rows.forEachIndexed { index, row ->
            if (row.saved && row.value.isEmpty() && !editor.needsValue(row)) {
                SavedValueRow(
                    row = row,
                    onChange = { onEvent(GroupSettingsIntent.RowReplaced(kind, index)) },
                    onRemove = { onEvent(GroupSettingsIntent.RowRemoved(kind, index)) },
                )
            } else {
                NewValueRow(
                    row = row,
                    needsValue = editor.needsValue(row) && (editor.showErrors || row.saved),
                    onChange = { key, value -> onEvent(GroupSettingsIntent.RowChanged(kind, index, key, value)) },
                    onRemove = { onEvent(GroupSettingsIntent.RowRemoved(kind, index)) },
                )
            }
        }
        TextButton(onClick = { onEvent(GroupSettingsIntent.RowAdded(kind)) }, enabled = !editor.saving) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
            Text(
                stringResource(if (kind == KeyValueKind.Header) Res.string.group_add_header else Res.string.group_add_param),
                Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun SavedValueRow(row: KeyValueField, onChange: () -> Unit, onRemove: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .defaultMinSize(minHeight = 56.dp)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                row.key,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stringResource(Res.string.group_kv_saved),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onChange) { Icon(Icons.Rounded.Edit, stringResource(Res.string.group_kv_change, row.key)) }
        IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, stringResource(Res.string.group_kv_remove, row.key)) }
    }
}

@Composable
private fun NewValueRow(
    row: KeyValueField,
    needsValue: Boolean,
    onChange: (String, String) -> Unit,
    onRemove: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SyncedOutlinedTextField(
                value = row.key,
                onValueChange = { onChange(it, row.value) },
                label = { Text(stringResource(Res.string.group_kv_name)) },
                singleLine = true,
                // A saved row's name can't change: Mealie matches hidden values by name.
                readOnly = row.saved,
                isError = needsValue && row.key.isBlank(),
                modifier = Modifier.weight(1f),
            )
            SyncedOutlinedTextField(
                value = row.value,
                onValueChange = { onChange(row.key, it) },
                label = { Text(stringResource(Res.string.group_kv_value)) },
                singleLine = true,
                isError = needsValue && row.value.isEmpty(),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Rounded.Close,
                    if (row.saved) stringResource(Res.string.group_kv_remove, row.key)
                    else stringResource(Res.string.group_kv_remove_new),
                )
            }
        }
        if (row.saved && needsValue) {
            Text(
                stringResource(Res.string.group_kv_new_value),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp),
            )
        }
    }
}

@Composable
private fun EditorStatus(editor: ProviderEditor) {
    val scheme = MaterialTheme.colorScheme
    when (val test = editor.test) {
        is ProviderTest.Connected -> StatusCard(
            icon = Icons.Rounded.CheckCircle,
            title = stringResource(Res.string.group_test_ok),
            body = stringResource(
                if (test.supportsImages) Res.string.group_test_ok_images else Res.string.group_test_ok_text,
                test.model,
            ),
            container = scheme.tertiaryContainer,
            content = scheme.onTertiaryContainer,
            iconTint = scheme.tertiary,
        )
        is ProviderTest.Failed -> StatusCard(
            icon = Icons.Rounded.Error,
            title = stringResource(Res.string.group_test_failed),
            body = test.message?.let { stringResource(Res.string.group_test_failed_body, it.trimEnd('.') + ".") }
                ?: stringResource(Res.string.group_test_unreachable),
            container = scheme.errorContainer,
            content = scheme.onErrorContainer,
            iconTint = scheme.error,
        )
        else -> Unit
    }
    if (editor.saveFailed) {
        StatusCard(
            icon = Icons.Rounded.Error,
            title = null,
            body = stringResource(Res.string.group_save_provider_failed),
            container = scheme.errorContainer,
            content = scheme.onErrorContainer,
            iconTint = scheme.error,
        )
    }
}

@Composable
private fun StatusCard(
    icon: ImageVector,
    title: String?,
    body: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    iconTint: androidx.compose.ui.graphics.Color,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp)
            .fillMaxWidth()
            .clip(CardShape)
            .background(container)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = iconTint)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = content)
            }
            Text(body, style = MaterialTheme.typography.bodySmall, color = content)
        }
    }
}

@Composable
private fun EditorActions(editor: ProviderEditor, onEvent: (GroupSettingsIntent) -> Unit, modifier: Modifier = Modifier) {
    val busy = editor.loading || editor.saving
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (!editor.isAdd) {
            TextButton(
                onClick = { onEvent(GroupSettingsIntent.DeleteClicked) },
                enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(stringResource(Res.string.group_delete))
            }
        }
        Box(Modifier.weight(1f))
        val testing = editor.test == ProviderTest.Running
        OutlinedButton(onClick = { onEvent(GroupSettingsIntent.TestClicked) }, enabled = !busy && !testing) {
            Text(
                stringResource(
                    when {
                        testing -> Res.string.group_testing
                        editor.test != null -> Res.string.group_test_again
                        else -> Res.string.group_test
                    }
                )
            )
        }
        Button(onClick = { onEvent(GroupSettingsIntent.SaveClicked) }, enabled = !busy) {
            if (editor.saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Text(stringResource(Res.string.group_save))
        }
    }
}

@Composable
private fun DeleteProviderDialog(editor: ProviderEditor, state: GroupSettingsState, onEvent: (GroupSettingsIntent) -> Unit) {
    val roles = editor.id?.let { state.ai?.rolesOf(it) }.orEmpty()
    val roleNames = roles.map { if (it == AiRole.Main) stringResource(Res.string.group_role_main_lower) else it.title() }
    val joined = when (roleNames.size) {
        0 -> ""
        1 -> roleNames.single()
        else -> stringResource(Res.string.group_roles_and, roleNames.dropLast(1).joinToString(", "), roleNames.last())
    }
    AlertDialog(
        onDismissRequest = { onEvent(GroupSettingsIntent.DeleteDismissed) },
        icon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(stringResource(Res.string.group_delete_title, editor.savedName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when {
                        AiRole.Main in roles -> stringResource(Res.string.group_delete_body_main, joined, groupName(state))
                        roles.isNotEmpty() -> stringResource(Res.string.group_delete_body_roles, joined)
                        else -> stringResource(Res.string.group_delete_body)
                    }
                )
                if (editor.deleteFailed) {
                    Text(
                        stringResource(Res.string.group_delete_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onEvent(GroupSettingsIntent.DeleteConfirmed) },
                enabled = !editor.deleting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(stringResource(Res.string.group_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(GroupSettingsIntent.DeleteDismissed) }, enabled = !editor.deleting) {
                Text(stringResource(Res.string.profile_cancel))
            }
        },
        modifier = Modifier.widthIn(max = 400.dp),
    )
}

@Composable
private fun RenameGroupDialog(dialog: RenameDialog, onEvent: (GroupSettingsIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onEvent(GroupSettingsIntent.RenameDismissed) },
        title = { Text(stringResource(Res.string.group_rename)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SyncedOutlinedTextField(
                    value = dialog.name,
                    onValueChange = { onEvent(GroupSettingsIntent.RenameChanged(it)) },
                    label = { Text(stringResource(Res.string.group_rename_label)) },
                    singleLine = true,
                    enabled = !dialog.saving,
                    isError = dialog.failed,
                    supportingText = if (dialog.failed) {
                        { Text(stringResource(Res.string.group_rename_failed)) }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                SettingsNotice(icon = Icons.Rounded.LinkOff, body = stringResource(Res.string.group_rename_links))
                Text(
                    stringResource(Res.string.group_rename_admins),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onEvent(GroupSettingsIntent.RenameConfirmed) },
                enabled = dialog.name.isNotBlank() && !dialog.saving,
            ) {
                Text(stringResource(Res.string.group_rename_save))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(GroupSettingsIntent.RenameDismissed) }, enabled = !dialog.saving) {
                Text(stringResource(Res.string.profile_cancel))
            }
        },
        modifier = Modifier.widthIn(max = 440.dp),
    )
}

// endregion

@Preview
@Composable
private fun GroupSettingsPreview() = OpenSimmerTheme(darkTheme = false) {
    GroupSettingsScreen(
        state = GroupSettingsState(loaded = true, name = "Family", householdCount = 2, memberCount = 5, canManage = true),
        onEvent = {},
        onBack = {},
        onOpenPrompts = {},
        snackbar = remember { SnackbarHostState() },
    )
}
