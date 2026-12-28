package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.LocalNetworkBlockedHint
import dev.juanrincon.opensimmer.offline.domain.formatBytes
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsNotice
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchPhase
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchServerIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchServerSideEffect
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchServerState
import dev.juanrincon.opensimmer.welcome.presentation.sageTextColor
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.profile_cancel
import opensimmer.shared.generated.resources.switch_server_account
import opensimmer.shared.generated.resources.switch_server_checking
import opensimmer.shared.generated.resources.switch_server_close
import opensimmer.shared.generated.resources.switch_server_confirm_body
import opensimmer.shared.generated.resources.switch_server_confirm_cached
import opensimmer.shared.generated.resources.switch_server_confirm_footer
import opensimmer.shared.generated.resources.switch_server_confirm_offline
import opensimmer.shared.generated.resources.switch_server_confirm_title
import opensimmer.shared.generated.resources.switch_server_continue
import opensimmer.shared.generated.resources.switch_server_go_to_sign_in
import opensimmer.shared.generated.resources.switch_server_heading
import opensimmer.shared.generated.resources.switch_server_intro
import opensimmer.shared.generated.resources.switch_server_note
import opensimmer.shared.generated.resources.switch_server_same
import opensimmer.shared.generated.resources.switch_server_signed_in_now
import opensimmer.shared.generated.resources.switch_server_title
import opensimmer.shared.generated.resources.welcome_server_address
import opensimmer.shared.generated.resources.welcome_server_checking
import opensimmer.shared.generated.resources.welcome_server_found
import opensimmer.shared.generated.resources.welcome_server_helper
import opensimmer.shared.generated.resources.welcome_server_unreachable

/**
 * Switch server. A phone shows it full screen with ×; two panes as a 520dp dialog. Either way the
 * confirm step is a dialog, and "Go to sign in" closes this for the new server's sign-in.
 */
@Composable
fun SwitchServerRoute(
    asDialog: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SwitchServerViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    val currentOnClose by rememberUpdatedState(onClose)
    LaunchedEffect(viewModel) {
        viewModel.sideEffectFlow.collect { effect ->
            when (effect) {
                SwitchServerSideEffect.Close -> currentOnClose()
            }
        }
    }
    SwitchServerScreen(state, viewModel::onEvent, asDialog, onClose, modifier)
}

@Composable
internal fun SwitchServerScreen(
    state: SwitchServerState,
    onEvent: (SwitchServerIntent) -> Unit,
    asDialog: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (asDialog) {
        // The form gives way to the confirm step, as on the boards: one dialog at a time.
        if (state.confirming) {
            SwitchConfirmDialog(state, onEvent)
        } else {
            Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.padding(24.dp).widthIn(max = 520.dp).fillMaxWidth(),
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                        SwitchHeader(state, onClose)
                        SwitchForm(
                            state = state,
                            onEvent = onEvent,
                            modifier = Modifier.padding(horizontal = 24.dp),
                            fill = false,
                        )
                    }
                }
            }
        }
        return
    }

    BackHandler(onBack = onClose)
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
            SwitchHeader(state, onClose)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
            ) {
                SwitchForm(state, onEvent, fill = true)
            }
        }
    }
    if (state.confirming) {
        SwitchConfirmDialog(state, onEvent)
    }
}

@Composable
private fun SwitchHeader(state: SwitchServerState, onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.switch_server_close, state.currentHost))
        }
        Text(stringResource(Res.string.switch_server_title), style = MaterialTheme.typography.titleLarge)
    }
}

/** The current server, the address of the next one and Continue. */
@Composable
private fun ColumnScope.SwitchForm(
    state: SwitchServerState,
    onEvent: (SwitchServerIntent) -> Unit,
    modifier: Modifier = Modifier,
    fill: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.then(if (fill) Modifier.weight(1f) else Modifier), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        CurrentServerCard(state)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(Res.string.switch_server_heading),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Text(
                stringResource(Res.string.switch_server_intro, state.currentHost),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        AddressField(state, onEvent)
        if (fill) Spacer(Modifier.weight(1f))
        SettingsNotice(icon = Icons.Rounded.Devices, body = stringResource(Res.string.switch_server_note, state.currentHost))
        Button(
            onClick = { onEvent(SwitchServerIntent.OnContinue) },
            enabled = state.canContinue,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text(
                stringResource(
                    if (state.phase == SwitchPhase.Checking) Res.string.switch_server_checking
                    else Res.string.switch_server_continue
                ),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun CurrentServerCard(state: SwitchServerState) {
    val scheme = MaterialTheme.colorScheme
    dev.juanrincon.opensimmer.core.presentation.OutlinedSurface(
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp).background(scheme.tertiaryContainer, RoundedCornerShape(12.dp)),
            ) {
                Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = scheme.onTertiaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.switch_server_signed_in_now), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Text(
                    state.currentHost,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val account = when {
                    state.accountName.isBlank() -> null
                    state.householdName.isBlank() -> state.accountName
                    else -> stringResource(Res.string.switch_server_account, state.accountName, state.householdName)
                }
                account?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun AddressField(state: SwitchServerState, onEvent: (SwitchServerIntent) -> Unit) {
    // Seeded from the state, so a layout swap (fold, resize) keeps what was typed.
    val field = rememberTextFieldState(state.address)
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { currentOnEvent(SwitchServerIntent.OnAddressChanged(it)) }
    }
    val error = state.phase == SwitchPhase.Same || state.phase == SwitchPhase.Unreachable
    OutlinedTextField(
        state = field,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(Res.string.welcome_server_address)) },
        placeholder = { Text("recipes.example.com") },
        leadingIcon = { Icon(Icons.Rounded.Dns, contentDescription = null) },
        trailingIcon = if (state.phase == SwitchPhase.Checking) {
            { CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp) }
        } else {
            null
        },
        supportingText = {
            Column {
                AddressHelp(state.phase)
                if (state.phase == SwitchPhase.Unreachable) {
                    LocalNetworkBlockedHint(state.address, onAllowed = { onEvent(SwitchServerIntent.OnCheckNow) })
                }
            }
        },
        isError = error,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
        onKeyboardAction = {
            if (state.canContinue) onEvent(SwitchServerIntent.OnContinue) else onEvent(SwitchServerIntent.OnCheckNow)
        },
    )
}

@Composable
private fun AddressHelp(phase: SwitchPhase) {
    val [text, icon, color] = when (phase) {
        SwitchPhase.Start -> Triple(stringResource(Res.string.welcome_server_helper), null, null)
        SwitchPhase.Checking -> Triple(stringResource(Res.string.welcome_server_checking), null, null)
        is SwitchPhase.Found -> Triple(
            stringResource(Res.string.welcome_server_found, phase.server.version),
            Icons.Rounded.CheckCircle,
            sageTextColor(),
        )
        SwitchPhase.Same -> Triple(stringResource(Res.string.switch_server_same), Icons.Rounded.Error, null)
        SwitchPhase.Unreachable -> Triple(stringResource(Res.string.welcome_server_unreachable), Icons.Rounded.Error, null)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        // Without a colour of its own, the field's: red for an error, muted for help.
        val tint = color ?: LocalContentColor.current
        icon?.let { Icon(it, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp)) }
        Text(text, color = tint)
    }
}

/** "Switch to <host>?": what this device drops once the new sign-in succeeds. 440dp at most. */
@Composable
private fun SwitchConfirmDialog(state: SwitchServerState, onEvent: (SwitchServerIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val back = { onEvent(SwitchServerIntent.OnConfirmBack) }
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = scheme.surfaceContainerLowest,
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 440.dp).fillMaxWidth(),
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = scheme.error,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Text(
                    stringResource(Res.string.switch_server_confirm_title, state.targetHost),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(Res.string.switch_server_confirm_body, state.currentHost),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    Column(Modifier.padding(start = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val saved = state.footprint
                        if (saved != null && saved.count > 0) {
                            ConfirmItem(
                                Icons.Rounded.DownloadForOffline,
                                pluralStringResource(
                                    Res.plurals.switch_server_confirm_offline,
                                    saved.count,
                                    saved.count,
                                    formatBytes(saved.bytes),
                                ),
                            )
                        }
                        ConfirmItem(Icons.Rounded.History, stringResource(Res.string.switch_server_confirm_cached))
                    }
                    Text(
                        stringResource(Res.string.switch_server_confirm_footer),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton(onClick = back) { Text(stringResource(Res.string.profile_cancel)) }
                    Button(
                        onClick = { onEvent(SwitchServerIntent.OnGoToSignIn) },
                        shape = CircleShape,
                        modifier = Modifier.height(40.dp),
                    ) {
                        Text(stringResource(Res.string.switch_server_go_to_sign_in))
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmItem(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
