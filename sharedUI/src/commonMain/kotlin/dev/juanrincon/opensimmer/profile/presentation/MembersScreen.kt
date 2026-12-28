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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.MoveDown
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.profile.domain.HouseholdMember
import dev.juanrincon.opensimmer.profile.presentation.components.LinkRow
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsCard
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsNotice
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsSection
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.profile.presentation.components.SwitchRow
import dev.juanrincon.opensimmer.profile.presentation.orbit.DeleteDialog
import dev.juanrincon.opensimmer.profile.presentation.orbit.MemberPermission
import dev.juanrincon.opensimmer.profile.presentation.orbit.MembersIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.MembersMessage
import dev.juanrincon.opensimmer.profile.presentation.orbit.MembersState
import dev.juanrincon.opensimmer.profile.presentation.orbit.MoveDialog
import dev.juanrincon.opensimmer.profile.presentation.orbit.has
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.*

private const val DISABLED_ALPHA = 0.45f

/** Mealie's admin page for every user; moving and deleting also live there. */
internal const val MEALIE_USERS_PATH = "/admin/manage/users"

/** Members as its own phone screen. The member sheet, move picker and snackbars are phone-sized. */
@Composable
fun MembersRoute(
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onOpenWeb: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MembersViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    SendOpenedOnce(viewModel)
    MembersScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onInvite = onInvite,
        onOpenWeb = onOpenWeb,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The phone screen drawn from state, with its sheets and snackbars. */
@Composable
internal fun MembersScreen(
    state: MembersState,
    onEvent: (MembersIntent) -> Unit,
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onOpenWeb: (String) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.profile_row_members),
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        MembersBody(
            state = state,
            onEvent = onEvent,
            onInvite = onInvite,
            onOpenWeb = onOpenWeb,
            touch = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        )
    }
    MembersOverlays(state, onEvent, snackbar, asSheet = true)
}

/** Members in the foldable and desktop detail pane; the caller scrolls and places [snackbar]'s host. */
@Composable
fun MembersPaneRoute(
    snackbar: SnackbarHostState,
    onInvite: () -> Unit,
    onOpenWeb: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MembersViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    SendOpenedOnce(viewModel)
    MembersBody(state, viewModel::onEvent, onInvite, onOpenWeb, touch = false, modifier = modifier.fillMaxWidth())
    MembersOverlays(state, viewModel::onEvent, snackbar, asSheet = false)
}

@Composable
private fun SendOpenedOnce(viewModel: MembersViewModel) {
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            viewModel.onEvent(MembersIntent.Opened)
        }
    }
}

/** [touch] picks "Tap" (phone) or "Click" (foldable and desktop) wording, as the boards do. */
@Composable
internal fun MembersBody(
    state: MembersState,
    onEvent: (MembersIntent) -> Unit,
    onInvite: () -> Unit,
    onOpenWeb: (String) -> Unit,
    touch: Boolean,
    modifier: Modifier = Modifier,
) {
    val householdName = state.householdName.ifBlank { stringResource(Res.string.household_your_household) }
    Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = modifier) {
        if (state.isOffline) {
            SettingsNotice(
                icon = Icons.Rounded.CloudOff,
                title = stringResource(Res.string.household_offline_title),
                body = state.syncedAt?.let { stringResource(Res.string.members_offline_body, formatSyncMoment(it)) }
                    ?: stringResource(Res.string.members_offline_body_unknown),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 4.dp),
            ) {
                val count = if (state.members.size == 1) stringResource(Res.string.members_person)
                else stringResource(Res.string.members_people, state.members.size)
                Text(
                    stringResource(Res.string.members_count_in, count, householdName),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (state.canInvite) {
                    FilledTonalButton(
                        onClick = onInvite,
                        enabled = !state.isOffline,
                        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                    ) {
                        Icon(Icons.Rounded.PersonAdd, null, Modifier.size(18.dp))
                        Text(stringResource(Res.string.members_invite), Modifier.padding(start = 8.dp))
                    }
                }
            }
            SettingsCard {
                state.members.forEachIndexed { index, member ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MemberRow(
                        member = member,
                        isYou = member.id == state.meId,
                        editable = state.canEditPermissions,
                        onClick = { onEvent(MembersIntent.MemberClicked(member.id)) },
                    )
                }
            }
            Text(
                stringResource(
                    when {
                        !state.canManageGroup -> Res.string.members_note_view_only
                        touch -> Res.string.members_note_tap
                        else -> Res.string.members_note_click
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        val latest = state.latestOpenInvite
        if (state.canInvite && latest != null) {
            SettingsSection(heading = stringResource(Res.string.members_open_invites)) {
                SettingsCard {
                    LinkRow(
                        icon = Icons.Rounded.Link,
                        title = if (state.openInvites.size == 1) stringResource(Res.string.members_invite_link)
                        else stringResource(Res.string.members_invite_links, state.openInvites.size),
                        subtitle = when {
                            latest.usesLeft == 1 && touch -> stringResource(Res.string.members_invite_use_tap)
                            latest.usesLeft == 1 -> stringResource(Res.string.members_invite_use_click)
                            touch -> stringResource(Res.string.members_invite_uses_tap, latest.usesLeft)
                            else -> stringResource(Res.string.members_invite_uses_click, latest.usesLeft)
                        },
                        enabled = !state.isOffline,
                        onClick = onInvite,
                    )
                }
            }
        }

        if (state.isAdmin) {
            SettingsSection(heading = stringResource(Res.string.members_admin)) {
                SettingsCard {
                    LinkRow(
                        icon = Icons.Rounded.ManageAccounts,
                        title = stringResource(Res.string.members_web_users),
                        subtitle = stringResource(Res.string.members_web_users_sub),
                        trailing = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = { onOpenWeb(MEALIE_USERS_PATH) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberRow(member: HouseholdMember, isYou: Boolean, editable: Boolean, onClick: () -> Unit) {
    val label = if (editable) stringResource(Res.string.members_change_permissions, member.fullName) else member.fullName
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = editable, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .defaultMinSize(minHeight = 76.dp)
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
    ) {
        MemberAvatar(member, isYou, 44.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    member.fullName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isYou) {
                    Text(
                        stringResource(Res.string.members_you),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (member.admin) AdminBadge()
            }
            memberSummary(member)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (editable) Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun AdminBadge() {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            stringResource(Res.string.members_admin_badge),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** "@maria · Manage household, Invite people"; null when only the name is known. */
@Composable
private fun memberSummary(member: HouseholdMember): String? {
    if (!member.detailed) return null
    val labels = MemberPermission.entries.filter { member.permissions.has(it) }.map { it.title() }
    val summary = when {
        member.admin -> stringResource(Res.string.members_can_do_everything)
        labels.isEmpty() -> stringResource(Res.string.members_can_view)
        else -> labels.joinToString(", ")
    }
    return if (member.username.isBlank()) summary else stringResource(Res.string.members_handle_summary, member.username, summary)
}

@Composable
private fun MemberAvatar(member: HouseholdMember, isYou: Boolean, size: Dp) {
    val [background, content] = avatarColors(member.id, isYou)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size).clip(CircleShape).background(background),
    ) {
        Text(
            initialsOf(member.fullName),
            style = if (size >= 52.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            color = content,
        )
    }
}

/** The signed-in user is green, as on their own profile; everyone else gets a steady colour by id. */
@Composable
private fun avatarColors(id: String, isYou: Boolean): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    if (isYou) return scheme.tertiaryContainer to scheme.onTertiaryContainer
    val options = listOf(
        scheme.primaryContainer to scheme.onPrimaryContainer,
        scheme.secondaryContainer to scheme.onSecondaryContainer,
        scheme.surfaceContainerHighest to scheme.onSurfaceVariant,
    )
    return options[(id.hashCode() and Int.MAX_VALUE) % options.size]
}

internal fun initialsOf(name: String): String =
    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

private fun MemberPermission.icon(): ImageVector = when (this) {
    MemberPermission.ManageHousehold -> Icons.Rounded.AdminPanelSettings
    MemberPermission.Invite -> Icons.Rounded.PersonAdd
    MemberPermission.Organize -> Icons.Rounded.Sell
    MemberPermission.ManageGroup -> Icons.Rounded.Groups
}

@Composable
private fun MemberPermission.title(): String = stringResource(
    when (this) {
        MemberPermission.ManageHousehold -> Res.string.members_perm_manage_household
        MemberPermission.Invite -> Res.string.members_perm_invite
        MemberPermission.Organize -> Res.string.members_perm_organize
        MemberPermission.ManageGroup -> Res.string.members_perm_manage_group
    }
)

@Composable
private fun MemberPermission.subtitle(): String = stringResource(
    when (this) {
        MemberPermission.ManageHousehold -> Res.string.members_perm_manage_household_sub
        MemberPermission.Invite -> Res.string.members_perm_invite_sub
        MemberPermission.Organize -> Res.string.members_perm_organize_sub
        MemberPermission.ManageGroup -> Res.string.members_perm_manage_group_sub
    }
)

private fun firstName(name: String) = name.trim().substringBefore(' ').ifBlank { name }

// region Overlays

@Composable
private fun MembersOverlays(
    state: MembersState,
    onEvent: (MembersIntent) -> Unit,
    snackbar: SnackbarHostState,
    asSheet: Boolean,
) {
    val member = state.openMember
    // The member sheet steps aside while its move picker or delete confirmation is up.
    if (member != null && state.move == null && state.delete == null) {
        if (asSheet) MemberSheet(state, member, onEvent) else MemberDialog(state, member, onEvent)
    }
    state.move?.let { move ->
        state.member(move.memberId)?.let { target ->
            if (asSheet) MoveSheet(state, move, target, onEvent) else MoveDialogWindow(state, move, target, onEvent)
        }
    }
    state.delete?.let { delete ->
        state.member(delete.memberId)?.let { target -> DeleteAccountDialog(state, delete, target, onEvent) }
    }
    state.message?.let { message ->
        val text = when (message) {
            is MembersMessage.Moved -> stringResource(Res.string.members_moved, message.name, message.household)
            is MembersMessage.Deleted -> stringResource(Res.string.members_deleted, message.name)
        }
        LaunchedEffect(message) {
            snackbar.showSnackbar(text, duration = SnackbarDuration.Short)
            onEvent(MembersIntent.MessageShown)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberSheet(state: MembersState, member: HouseholdMember, onEvent: (MembersIntent) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(MembersIntent.SheetDismissed) },
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp).navigationBarsPadding()) {
            MemberDetails(state, member, onEvent, showClose = false)
        }
    }
}

@Composable
private fun MemberDialog(state: MembersState, member: HouseholdMember, onEvent: (MembersIntent) -> Unit) {
    Dialog(
        onDismissRequest = { onEvent(MembersIntent.SheetDismissed) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(24.dp),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 24.dp, bottom = 20.dp)) {
                MemberDetails(state, member, onEvent, showClose = true)
            }
        }
    }
}

/** The member sheet's content: who they are, what they can do and (admins) the account actions. */
@Composable
private fun MemberDetails(
    state: MembersState,
    member: HouseholdMember,
    onEvent: (MembersIntent) -> Unit,
    showClose: Boolean,
) {
    val isSelf = member.id == state.meId
    val first = firstName(member.fullName)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(start = 24.dp, end = if (showClose) 12.dp else 24.dp, bottom = 16.dp),
    ) {
        MemberAvatar(member, isSelf, 52.dp)
        Column(Modifier.weight(1f)) {
            Text(member.fullName, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val handle = listOfNotNull(
                member.username.takeIf { it.isNotBlank() }?.let { "@$it" },
                member.email.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (handle.isNotBlank()) {
                Text(
                    handle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showClose) {
            IconButton(onClick = { onEvent(MembersIntent.SheetDismissed) }, modifier = Modifier.align(Alignment.Top)) {
                Icon(Icons.Rounded.Close, stringResource(Res.string.members_close))
            }
        }
    }
    if (isSelf) {
        SettingsNotice(
            icon = Icons.Rounded.Lock,
            body = stringResource(Res.string.members_self_note),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        )
    }
    Text(
        if (isSelf) stringResource(Res.string.members_what_you_can_do) else stringResource(Res.string.members_what_can_do, first),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
    MemberPermission.entries.forEach { permission ->
        SwitchRow(
            icon = permission.icon(),
            title = permission.title(),
            subtitle = permission.subtitle(),
            checked = member.permissions.has(permission),
            enabled = !isSelf && state.canEditPermissions,
            onCheckedChange = { onEvent(MembersIntent.PermissionToggled(permission, it)) },
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
    if (!isSelf) {
        Text(
            stringResource(Res.string.members_saves_now, first),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
        )
    }
    if (state.isAdmin && !isSelf) {
        HorizontalDivider(Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
        ) {
            Text(
                stringResource(Res.string.members_admin),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(Res.string.members_admin_only),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinkRow(
            icon = Icons.Rounded.MoveDown,
            title = stringResource(Res.string.members_move),
            subtitle = stringResource(Res.string.members_now_in, state.householdName),
            enabled = !state.isOffline,
            onClick = { onEvent(MembersIntent.MoveClicked) },
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        LinkRow(
            icon = Icons.Rounded.PersonRemove,
            title = stringResource(Res.string.members_delete),
            subtitle = stringResource(Res.string.members_delete_sub, first),
            trailing = null,
            danger = true,
            enabled = !state.isOffline,
            onClick = { onEvent(MembersIntent.DeleteClicked) },
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
    state.failedPermission?.takeIf { it.memberId == member.id }?.let {
        Snackbar(
            action = {
                TextButton(onClick = { onEvent(MembersIntent.RetryPermission) }) {
                    Text(stringResource(Res.string.members_retry), color = MaterialTheme.colorScheme.inversePrimary)
                }
            },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        ) {
            Text(stringResource(Res.string.members_perm_failed, first))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoveSheet(state: MembersState, move: MoveDialog, target: HouseholdMember, onEvent: (MembersIntent) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(MembersIntent.DialogDismissed) },
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp).navigationBarsPadding()) {
            MoveContent(state, move, target, onEvent)
        }
    }
}

@Composable
private fun MoveDialogWindow(state: MembersState, move: MoveDialog, target: HouseholdMember, onEvent: (MembersIntent) -> Unit) {
    Dialog(onDismissRequest = { onEvent(MembersIntent.DialogDismissed) }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 24.dp, bottom = 20.dp)) {
                MoveContent(state, move, target, onEvent)
            }
        }
    }
}

@Composable
private fun MoveContent(state: MembersState, move: MoveDialog, target: HouseholdMember, onEvent: (MembersIntent) -> Unit) {
    val first = firstName(target.fullName)
    val haptics = rememberAppHaptics()
    Text(
        stringResource(Res.string.members_move_title, first),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 4.dp),
    )
    Text(
        stringResource(Res.string.members_move_body, first),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp),
    )
    if (move.loading) {
        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    }
    Column(Modifier.selectableGroup()) {
        move.households.forEach { household ->
            val current = state.isCurrent(household)
            val selected = household.id == move.destinationId
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (current) DISABLED_ALPHA else 1f)
                    .selectable(
                        selected = selected,
                        enabled = !current && !move.moving,
                        role = Role.RadioButton,
                        onClick = {
                            if (!selected) haptics.tick()
                            onEvent(MembersIntent.DestinationPicked(household.id))
                        },
                    )
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                RadioButton(selected = selected, onClick = null, enabled = !current)
                Column(Modifier.weight(1f)) {
                    Text(household.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    if (current) {
                        Text(
                            stringResource(Res.string.members_move_current),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    if (move.failed) {
        SettingsNotice(
            icon = Icons.Rounded.Error,
            body = stringResource(Res.string.members_move_failed, first, state.householdName),
            isError = true,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp),
    ) {
        TextButton(onClick = { onEvent(MembersIntent.DialogDismissed) }, enabled = !move.moving) {
            Text(stringResource(Res.string.profile_cancel))
        }
        Button(
            onClick = { onEvent(MembersIntent.MoveConfirmed) },
            enabled = move.destinationId != null && !move.moving,
        ) {
            Text(stringResource(if (move.failed) Res.string.members_try_again else Res.string.members_move_confirm))
        }
    }
}

@Composable
private fun DeleteAccountDialog(
    state: MembersState,
    delete: DeleteDialog,
    target: HouseholdMember,
    onEvent: (MembersIntent) -> Unit,
) {
    val first = firstName(target.fullName)
    val word = state.confirmWord(target)
    val scheme = MaterialTheme.colorScheme
    Dialog(onDismissRequest = { onEvent(MembersIntent.DialogDismissed) }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = scheme.surfaceContainerLowest,
            modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(24.dp)) {
                Icon(Icons.Rounded.PersonRemove, null, tint = scheme.error, modifier = Modifier.align(Alignment.CenterHorizontally))
                Text(
                    stringResource(Res.string.members_delete_title, target.fullName),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(Res.string.members_delete_body, first, state.householdName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                SyncedOutlinedTextField(
                    value = delete.typed,
                    onValueChange = { onEvent(MembersIntent.DeleteTyped(it)) },
                    label = { Text(stringResource(Res.string.members_delete_type, word)) },
                    singleLine = true,
                    enabled = !delete.deleting,
                    isError = delete.failed,
                    supportingText = if (delete.failed) {
                        { Text(stringResource(Res.string.members_delete_failed)) }
                    } else null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = scheme.error,
                        focusedLabelColor = scheme.error,
                        cursorColor = scheme.error,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { onEvent(MembersIntent.DialogDismissed) }, enabled = !delete.deleting) {
                        Text(stringResource(Res.string.profile_cancel))
                    }
                    Button(
                        onClick = { onEvent(MembersIntent.DeleteConfirmed) },
                        enabled = delete.typed.trim() == word && !delete.deleting,
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
                    ) {
                        Text(stringResource(Res.string.members_delete))
                    }
                }
            }
        }
    }
}

// endregion

@Preview
@Composable
private fun MembersPreview() = OpenSimmerTheme(darkTheme = false) {
    MembersScreen(
        state = MembersState(
            loaded = true,
            householdName = "Lakeside",
            members = listOf("Robin Vale", "Sam Reyes").mapIndexed { index, name ->
                HouseholdMember("$index", name, name.substringBefore(' ').lowercase(), "", index == 0, UserPermissions(), detailed = true)
            },
            meId = "0",
            isAdmin = true,
            canManageGroup = true,
            canInvite = true,
        ),
        onEvent = {},
        onBack = {},
        onInvite = {},
        onOpenWeb = {},
        snackbar = remember { SnackbarHostState() },
    )
}
