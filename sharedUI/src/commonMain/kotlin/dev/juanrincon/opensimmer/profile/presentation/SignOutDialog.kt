package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.offline.domain.formatBytes
import dev.juanrincon.opensimmer.profile.presentation.components.SettingsNotice
import dev.juanrincon.opensimmer.profile.presentation.orbit.SignOutUi
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.profile_cancel
import opensimmer.shared.generated.resources.profile_sign_out_body
import opensimmer.shared.generated.resources.profile_sign_out_body_offline
import opensimmer.shared.generated.resources.profile_sign_out_confirm
import opensimmer.shared.generated.resources.profile_sign_out_keeps
import opensimmer.shared.generated.resources.profile_sign_out_offline_note
import opensimmer.shared.generated.resources.profile_sign_out_offline_note_plain
import opensimmer.shared.generated.resources.profile_sign_out_open_edit_profile
import opensimmer.shared.generated.resources.profile_sign_out_title
import opensimmer.shared.generated.resources.profile_sign_out_title_plain
import opensimmer.shared.generated.resources.profile_sign_out_token_note
import opensimmer.shared.generated.resources.profile_signing_out

/**
 * "Sign out of <host>?": what leaves this device, what stays, and (for an API token) that the
 * token keeps working. Inset 24dp on a phone; at most 440dp wide on two panes.
 *
 * @param onEditProfile set on two panes, where the token note links to Edit profile.
 */
@Composable
internal fun SignOutDialog(
    signOut: SignOutUi,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onEditProfile: (() -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !signOut.busy,
            dismissOnClickOutside = !signOut.busy,
        ),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 440.dp).fillMaxWidth(),
        ) {
            SignOutDialogContent(signOut, onConfirm, onDismiss, onEditProfile)
        }
    }
}

@Composable
internal fun SignOutDialogContent(
    signOut: SignOutUi,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onEditProfile: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.Logout,
            contentDescription = null,
            tint = scheme.error,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Text(
            if (signOut.host.isNotBlank()) stringResource(Res.string.profile_sign_out_title, signOut.host)
            else stringResource(Res.string.profile_sign_out_title_plain),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (signOut.offline) {
                SettingsNotice(
                    icon = Icons.Rounded.CloudOff,
                    body = if (signOut.offlineCount > 0) {
                        pluralStringResource(
                            Res.plurals.profile_sign_out_offline_note,
                            signOut.offlineCount,
                            signOut.offlineCount,
                        )
                    } else {
                        stringResource(Res.string.profile_sign_out_offline_note_plain)
                    },
                )
            }
            Text(
                if (signOut.offlineCount > 0) {
                    pluralStringResource(
                        Res.plurals.profile_sign_out_body_offline,
                        signOut.offlineCount,
                        signOut.offlineCount,
                        formatBytes(signOut.offlineBytes),
                    )
                } else {
                    stringResource(Res.string.profile_sign_out_body)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Text(
                stringResource(Res.string.profile_sign_out_keeps),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            if (signOut.apiToken) {
                SettingsNotice(
                    icon = Icons.Rounded.Key,
                    body = stringResource(Res.string.profile_sign_out_token_note),
                    action = onEditProfile
                        ?.takeIf { !signOut.busy }
                        ?.let { stringResource(Res.string.profile_sign_out_open_edit_profile) to it },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(onClick = onDismiss, enabled = !signOut.busy) {
                Text(stringResource(Res.string.profile_cancel))
            }
            Button(
                onClick = { if (!signOut.busy) onConfirm() },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = scheme.error,
                    contentColor = scheme.onError,
                    // Stays red while signing out: the spinner says it's busy.
                    disabledContainerColor = scheme.error,
                    disabledContentColor = scheme.onError,
                ),
                enabled = !signOut.busy,
                modifier = Modifier.height(40.dp).semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                if (signOut.busy) {
                    CircularProgressIndicator(
                        color = scheme.onError,
                        strokeWidth = 2.dp,
                        modifier = Modifier.padding(end = 8.dp).size(16.dp),
                    )
                }
                Text(
                    stringResource(if (signOut.busy) Res.string.profile_signing_out else Res.string.profile_sign_out_confirm)
                )
            }
        }
    }
}
