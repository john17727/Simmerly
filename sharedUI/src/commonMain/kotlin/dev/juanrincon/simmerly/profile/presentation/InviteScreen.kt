package dev.juanrincon.simmerly.profile.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.juanrincon.simmerly.core.presentation.OutlinedSurface
import dev.juanrincon.simmerly.core.presentation.QrCode
import dev.juanrincon.simmerly.core.presentation.StepperPill
import dev.juanrincon.simmerly.core.presentation.StepperPillSize
import dev.juanrincon.simmerly.core.presentation.plainTextClipEntry
import dev.juanrincon.simmerly.core.presentation.rememberShareText
import dev.juanrincon.simmerly.profile.domain.Invite
import dev.juanrincon.simmerly.profile.presentation.orbit.EmailStatus
import dev.juanrincon.simmerly.profile.presentation.orbit.InviteIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.InviteState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import simmerly.shared.generated.resources.*
import simmerly.shared.generated.resources.Res
import kotlin.time.Duration.Companion.milliseconds

/**
 * Invite someone, over the profile: a bottom sheet on phones ([asSheet]), a centred dialog on
 * foldables and desktop. Closing it ([onDismiss]) and opening it again starts over at setup.
 */
@Composable
fun InviteModal(
    asSheet: Boolean,
    onDismiss: () -> Unit,
    viewModel: InviteViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    // Once per opening, surviving rotation so a link just made isn't lost.
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            viewModel.onEvent(InviteIntent.Opened)
        }
    }
    if (asSheet) InviteSheet(state, viewModel::onEvent, onDismiss) else InviteDialog(state, viewModel::onEvent, onDismiss)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InviteSheet(state: InviteState, onEvent: (InviteIntent) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        InviteContent(
            state = state,
            onEvent = onEvent,
            onClose = onDismiss,
            modifier = Modifier.navigationBarsPadding(),
            headerTop = 4.dp,
        )
    }
}

@Composable
private fun InviteDialog(state: InviteState, onEvent: (InviteIntent) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(max = 840.dp),
        ) {
            InviteContent(state = state, onEvent = onEvent, onClose = onDismiss, headerTop = 20.dp)
        }
    }
}

@Composable
internal fun InviteContent(
    state: InviteState,
    onEvent: (InviteIntent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    headerTop: Dp = 4.dp,
) {
    Column(modifier.fillMaxWidth()) {
        InviteHeader(onClose, Modifier.padding(start = 24.dp, end = 8.dp, top = headerTop, bottom = 12.dp))
        if (state.loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = if (state.loading) 12.dp else 0.dp, bottom = 24.dp),
        ) {
            val invite = state.invite
            if (invite == null) SetupStep(state, onEvent) else ReadyStep(state, invite, onEvent)
        }
    }
}

@Composable
private fun InviteHeader(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Text(stringResource(Res.string.profile_invite_someone), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(Res.string.invite_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.invite_close))
        }
    }
}

// region Setup

@Composable
private fun SetupStep(state: InviteState, onEvent: (InviteIntent) -> Unit) {
    OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column {
            HouseholdRow(state, onEvent)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            UsesRow(state, onEvent)
        }
    }
    state.latestOpenInvite?.let { latest ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OpenInvitesRow(count = state.openInvites.size, latest = latest, onClick = { onEvent(InviteIntent.OpenExistingClicked) })
            Text(
                stringResource(Res.string.invite_open_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onEvent(InviteIntent.CreateClicked) },
            enabled = !state.creating,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            if (state.creating) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = LocalContentColor.current, modifier = Modifier.size(18.dp))
            } else {
                Icon(Icons.Rounded.AddLink, null, Modifier.size(ButtonDefaults.IconSize))
            }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.invite_create))
        }
        if (state.createFailed) StatusLine(Icons.Rounded.Error, stringResource(Res.string.invite_create_failed), MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun HouseholdRow(state: InviteState, onEvent: (InviteIntent) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .then(
                    if (state.canPickHousehold) {
                        Modifier.clickable(role = Role.DropdownList) { expanded = true }
                    } else Modifier
                )
                .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Icon(Icons.Rounded.Home, null, tint = scheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.invite_joins), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Text(
                    householdLabel(state.selectedHouseholdName),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (state.canPickHousehold) Icon(Icons.Rounded.ArrowDropDown, stringResource(Res.string.invite_choose_household), tint = scheme.outline)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            state.households.forEach { household ->
                DropdownMenuItem(
                    text = { Text(householdLabel(household.name)) },
                    trailingIcon = if (household.name == state.selectedHouseholdName) {
                        { Icon(Icons.Rounded.Check, null) }
                    } else null,
                    onClick = {
                        expanded = false
                        // The user's own household is sent as "none", which Mealie reads as theirs.
                        val own = household.name == state.ownHouseholdName
                        onEvent(InviteIntent.HouseholdSelected(if (own) null else household.id))
                    },
                )
            }
        }
    }
}

@Composable
private fun UsesRow(state: InviteState, onEvent: (InviteIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(Icons.Rounded.GroupAdd, null, tint = scheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.invite_uses_title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(stringResource(Res.string.invite_uses_help), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        StepperPill(
            label = pluralStringResource(Res.plurals.invite_uses, state.uses, state.uses),
            onDecrease = { onEvent(InviteIntent.DecreaseUses) },
            onIncrease = { onEvent(InviteIntent.IncreaseUses) },
            decreaseDescription = stringResource(Res.string.invite_fewer_uses),
            increaseDescription = stringResource(Res.string.invite_more_uses),
            canDecrease = state.canDecreaseUses,
            canIncrease = state.canIncreaseUses,
            size = StepperPillSize.Compact,
            labelMinWidth = 60.dp,
        )
    }
}

@Composable
private fun OpenInvitesRow(count: Int, latest: Invite, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val usesLeft = pluralStringResource(Res.plurals.invite_uses_left, latest.usesLeft, latest.usesLeft)
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Icon(Icons.Rounded.Link, null, tint = scheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(
                    pluralStringResource(Res.plurals.invite_open_count, count, count),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    stringResource(
                        if (count == 1) Res.string.invite_open_share_again else Res.string.invite_open_newest_share_again,
                        usesLeft,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = scheme.outline)
        }
    }
}

// endregion

// region Ready

@Composable
private fun ReadyStep(state: InviteState, invite: Invite, onEvent: (InviteIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, scheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            // White behind the code in every theme: cameras need the contrast.
            QrCode(
                text = invite.link,
                contentDescription = stringResource(Res.string.invite_qr_description),
                modifier = Modifier
                    .size(168.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .padding(12.dp),
            )
            Text(stringResource(Res.string.invite_qr_hint), style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer)
        }
    }

    val uses = if (state.inviteIsExisting) {
        pluralStringResource(Res.plurals.invite_uses_left, invite.usesLeft, invite.usesLeft)
    } else {
        pluralStringResource(Res.plurals.invite_uses, invite.usesLeft, invite.usesLeft)
    }
    LinkRow(meta = stringResource(Res.string.invite_meta, householdLabel(state.inviteHouseholdName), uses), link = invite.link)

    val share = rememberShareText(stringResource(Res.string.invite_share_title))
    if (share != null) {
        Button(onClick = { share(invite.link) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Rounded.Share, null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.invite_share))
        }
    }

    if (state.canEmail) EmailSection(state, onEvent)
}

@Composable
private fun LinkRow(meta: String, link: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000.milliseconds)
            copied = false
        }
    }
    val scheme = MaterialTheme.colorScheme
    OutlinedSurface(color = scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(meta, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Text(
                    displayLink(link),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    letterSpacing = 0.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = {
                    scope.launch {
                        clipboard.setClipEntry(plainTextClipEntry(link))
                        copied = true
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (copied) scheme.tertiaryContainer else scheme.primaryContainer,
                    contentColor = if (copied) scheme.onTertiaryContainer else scheme.onPrimaryContainer,
                ),
                contentPadding = PaddingValues(start = 10.dp, end = 14.dp),
                modifier = Modifier.height(40.dp),
            ) {
                Icon(if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(if (copied) Res.string.edit_profile_copied else Res.string.invite_copy))
            }
        }
    }
}

@Composable
private fun EmailSection(state: InviteState, onEvent: (InviteIntent) -> Unit) {
    val failed = state.emailStatus is EmailStatus.Failed
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        Text(
            stringResource(Res.string.invite_email_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.email,
                onValueChange = { onEvent(InviteIntent.EmailChanged(it)) },
                label = { Text(stringResource(Res.string.invite_email_label)) },
                placeholder = { Text(stringResource(Res.string.invite_email_placeholder)) },
                singleLine = true,
                isError = failed,
                enabled = !state.sending,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onEvent(InviteIntent.SendEmailClicked) }),
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { onEvent(InviteIntent.SendEmailClicked) },
                enabled = state.canSendEmail,
                modifier = Modifier.padding(top = 8.dp).heightIn(min = 56.dp),
            ) {
                if (state.sending) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text(stringResource(Res.string.invite_send))
                }
            }
        }
        when (val status = state.emailStatus) {
            is EmailStatus.Sent -> StatusLine(
                Icons.Rounded.CheckCircle,
                stringResource(Res.string.invite_email_sent, status.to),
                MaterialTheme.colorScheme.tertiary,
            )
            is EmailStatus.Failed -> StatusLine(
                Icons.Rounded.Error,
                status.reason?.let { stringResource(Res.string.invite_email_failed_reason, it.trimEnd('.', ' ')) }
                    ?: stringResource(Res.string.invite_email_failed),
                MaterialTheme.colorScheme.error,
            )
            null -> Unit
        }
    }
}

// endregion

@Composable
private fun StatusLine(icon: ImageVector, text: String, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = color)
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

/** "Home household"; a name that already says "household" is left alone. */
@Composable
private fun householdLabel(name: String): String =
    if (name.endsWith("household", ignoreCase = true)) name else stringResource(Res.string.invite_household, name)

/** The link without its scheme and with the token shortened: `mealie.home.lan/register?token=8f3a…c21d`. */
internal fun displayLink(link: String): String {
    val bare = link.substringAfter("://")
    val marker = "token="
    val at = bare.indexOf(marker)
    if (at < 0) return bare
    val token = bare.substring(at + marker.length)
    val short = if (token.length > 12) "${token.take(4)}…${token.takeLast(4)}" else token
    return bare.substring(0, at + marker.length) + short
}
