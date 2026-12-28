package dev.juanrincon.opensimmer.welcome.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.LocalNetworkBlockedHint
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.welcome.presentation.model.CredentialType
import dev.juanrincon.opensimmer.welcome.presentation.orbit.ServerStatus
import dev.juanrincon.opensimmer.welcome.presentation.orbit.SsoStatus
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeIntent
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeState
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.passkey
import opensimmer.shared.generated.resources.welcome_api_token
import opensimmer.shared.generated.resources.welcome_checking
import opensimmer.shared.generated.resources.welcome_continue
import opensimmer.shared.generated.resources.welcome_continue_with
import opensimmer.shared.generated.resources.welcome_credentials
import opensimmer.shared.generated.resources.welcome_finishing
import opensimmer.shared.generated.resources.welcome_hide_password
import opensimmer.shared.generated.resources.welcome_hide_token
import opensimmer.shared.generated.resources.welcome_login
import opensimmer.shared.generated.resources.welcome_or
import opensimmer.shared.generated.resources.welcome_password
import opensimmer.shared.generated.resources.welcome_server_address
import opensimmer.shared.generated.resources.welcome_server_checking
import opensimmer.shared.generated.resources.welcome_server_found
import opensimmer.shared.generated.resources.welcome_server_helper
import opensimmer.shared.generated.resources.welcome_server_unreachable
import opensimmer.shared.generated.resources.welcome_show_password
import opensimmer.shared.generated.resources.welcome_show_token
import opensimmer.shared.generated.resources.welcome_sign_in_with
import opensimmer.shared.generated.resources.welcome_signing_in
import opensimmer.shared.generated.resources.welcome_sso_only
import opensimmer.shared.generated.resources.welcome_token_only
import opensimmer.shared.generated.resources.welcome_use_password_or_token
import opensimmer.shared.generated.resources.welcome_use_token
import opensimmer.shared.generated.resources.welcome_username

private val ButtonHeight = 56.dp

/**
 * Everything under the header: the server's address first, then whichever ways of signing in that
 * server turns out to offer.
 */
@Composable
internal fun SignInForm(
    state: WelcomeState,
    onEvent: (WelcomeIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    // Held here, not by the fields, so that text survives a field being hidden. Seeded from the
    // state because folding or resizing swaps layouts and builds the form anew.
    val addressField = rememberTextFieldState(state.serverAddress)
    val usernameField = rememberTextFieldState(state.username)
    val passwordField = rememberTextFieldState(state.password)
    ReportText(addressField) { onEvent(WelcomeIntent.OnServerAddressChanged(it)) }
    ReportText(usernameField) { onEvent(WelcomeIntent.OnUsernameChanged(it)) }
    ReportText(passwordField) { onEvent(WelcomeIntent.OnPasswordChanged(it)) }
    // A sign-in resumed after the process was restarted brings its own address.
    LaunchedEffect(state.serverInfo) {
        if (state.serverInfo != null && addressField.text.isEmpty()) {
            addressField.setTextAndPlaceCursorAtEnd(state.serverAddress)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        ServerAddressField(state, addressField, onContinue = { onEvent(WelcomeIntent.OnContinueClicked) })
        if (state.serverInfo == null) {
            ContinueButton(state, onClick = { onEvent(WelcomeIntent.OnContinueClicked) })
        }
        if (state.ssoProviderName != null) {
            SsoSection(state, onEvent)
        }
        AnimatedVisibility(visible = state.showCredentialForm) {
            CredentialForm(state, usernameField, passwordField, onEvent)
        }
    }
}

@Composable
private fun ReportText(field: TextFieldState, onChange: (String) -> Unit) {
    val currentOnChange by rememberUpdatedState(onChange)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { currentOnChange(it) }
    }
}

@Composable
private fun ServerAddressField(
    state: WelcomeState,
    field: TextFieldState,
    onContinue: () -> Unit,
) {
    val unreachable = state.server == ServerStatus.Unreachable
    OutlinedTextField(
        state = field,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(Res.string.welcome_server_address)) },
        leadingIcon = { Icon(Icons.Default.Dns, contentDescription = null) },
        trailingIcon = if (state.server == ServerStatus.Checking) {
            { CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp) }
        } else {
            null
        },
        supportingText = { ServerStatusText(state, onRetry = onContinue) },
        isError = unreachable,
        enabled = !state.isLoading && !state.isSigningIn,
        // Switch server already found this server; signing in here is only for it.
        readOnly = !state.isAddressEditable,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(
            imeAction = if (state.serverInfo == null) ImeAction.Go else ImeAction.Next,
            keyboardType = KeyboardType.Uri
        ),
        onKeyboardAction = { performDefault -> if (state.serverInfo == null) onContinue() else performDefault() },
    )
}

@Composable
private fun ServerStatusText(state: WelcomeState, onRetry: () -> Unit) {
    when (val server = state.server) {
        ServerStatus.Unchecked -> Text(stringResource(Res.string.welcome_server_helper))
        ServerStatus.Checking -> Text(stringResource(Res.string.welcome_server_checking))
        ServerStatus.Unreachable -> Column {
            StatusLine(
                icon = { Icon(Icons.Default.Error, contentDescription = null, modifier = Modifier.size(16.dp)) },
                text = stringResource(Res.string.welcome_server_unreachable),
            )
            LocalNetworkBlockedHint(state.serverAddress, onAllowed = onRetry)
        }

        is ServerStatus.Found -> {
            val color = sageTextColor()
            StatusLine(
                icon = {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                },
                text = stringResource(Res.string.welcome_server_found, server.info.version),
                color = color,
            )
        }
    }
}

@Composable
private fun StatusLine(
    icon: @Composable () -> Unit,
    text: String,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        icon()
        Text(text, color = color)
    }
}

@Composable
private fun ContinueButton(state: WelcomeState, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = state.isContinueEnabled,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth().height(ButtonHeight),
    ) {
        ButtonLabel(
            stringResource(
                if (state.server == ServerStatus.Checking) Res.string.welcome_checking
                else Res.string.welcome_continue
            )
        )
    }
}

@Composable
private fun ButtonLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
}

@Composable
private fun SsoSection(state: WelcomeState, onEvent: (WelcomeIntent) -> Unit) {
    val provider = state.ssoProviderName?.asString().orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            // Stays live while the browser is out, so a lost tab can be opened again.
            onClick = { onEvent(WelcomeIntent.OnSsoClicked) },
            enabled = !state.isLoading && state.sso != SsoStatus.Exchanging,
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.primary,
                disabledContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(ButtonHeight),
        ) {
            if (state.isSigningIn) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp).testTag("sso_loading_indicator"),
                )
            } else {
                Icon(painterResource(Res.drawable.passkey), contentDescription = null, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            ButtonLabel(
                if (state.isSigningIn) stringResource(Res.string.welcome_signing_in)
                else stringResource(Res.string.welcome_continue_with, provider)
            )
        }
        if (state.isSigningIn) {
            Note(stringResource(Res.string.welcome_finishing))
            return@Column
        }
        if (!state.passwordLoginAllowed) {
            Note(stringResource(Res.string.welcome_sso_only, provider))
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f))
                Text(
                    stringResource(Res.string.welcome_or),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(modifier = Modifier.weight(1f))
            }
            TextButton(
                onClick = { onEvent(WelcomeIntent.OnToggleOtherWays) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text(
                    stringResource(
                        if (state.passwordLoginAllowed) Res.string.welcome_use_password_or_token
                        else Res.string.welcome_use_token
                    )
                )
                Spacer(Modifier.size(4.dp))
                Icon(
                    if (state.otherWaysExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun TokenOnlyNote() {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(stringResource(Res.string.welcome_token_only), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CredentialForm(
    state: WelcomeState,
    usernameField: TextFieldState,
    passwordField: TextFieldState,
    onEvent: (WelcomeIntent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (state.passwordLoginAllowed) {
            CredentialTypeToggle(state, onEvent)
        } else if (state.ssoProviderName == null) {
            TokenOnlyNote()
        }
        AnimatedContent(
            targetState = state.effectiveCredentialType,
            label = "CredentialFields",
            transitionSpec = { fadeIn() togetherWith fadeOut() }
        ) { type ->
            CredentialFields(type, state, usernameField, passwordField, onLogin = { onEvent(WelcomeIntent.OnLoginClicked) })
        }
        LoginButton(state, onClick = { onEvent(WelcomeIntent.OnLoginClicked) })
    }
}

@Composable
private fun CredentialTypeToggle(state: WelcomeState, onEvent: (WelcomeIntent) -> Unit) {
    val haptics = rememberAppHaptics()
    val description = stringResource(Res.string.welcome_sign_in_with)
    Row(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        CredentialType.entries.forEach { type ->
            val credentials = type == CredentialType.CREDENTIALS
            ToggleButton(
                checked = state.effectiveCredentialType == type,
                onCheckedChange = {
                    if (it) haptics.tick()
                    onEvent(WelcomeIntent.OnCredentialTypeChanged(type))
                },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                enabled = !state.isLoading,
                shapes = if (credentials) {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                },
            ) {
                Icon(if (credentials) Icons.Default.Person else Icons.Default.Key, contentDescription = null)
                Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
                Text(stringResource(if (credentials) Res.string.welcome_credentials else Res.string.welcome_api_token))
            }
        }
    }
}

@Composable
private fun CredentialFields(
    type: CredentialType,
    state: WelcomeState,
    usernameField: TextFieldState,
    passwordField: TextFieldState,
    onLogin: () -> Unit,
) {
    var secretVisible by remember { mutableStateOf(false) }
    val credentials = type == CredentialType.CREDENTIALS
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (credentials) {
            OutlinedTextField(
                state = usernameField,
                label = { Text(stringResource(Res.string.welcome_username)) },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                enabled = !state.isLoading,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next, keyboardType = KeyboardType.Email),
            )
        }
        OutlinedSecureTextField(
            state = passwordField,
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(stringResource(if (credentials) Res.string.welcome_password else Res.string.welcome_api_token))
            },
            leadingIcon = {
                Icon(if (credentials) Icons.Default.Lock else Icons.Default.Key, contentDescription = null)
            },
            onKeyboardAction = { onLogin() },
            enabled = !state.isLoading,
            textObfuscationMode = if (secretVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
            trailingIcon = {
                val description = stringResource(
                    when {
                        credentials && secretVisible -> Res.string.welcome_hide_password
                        credentials -> Res.string.welcome_show_password
                        secretVisible -> Res.string.welcome_hide_token
                        else -> Res.string.welcome_show_token
                    }
                )
                IconButton(onClick = { secretVisible = !secretVisible }) {
                    Icon(if (secretVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, description)
                }
            }
        )
    }
}

@Composable
private fun LoginButton(state: WelcomeState, onClick: () -> Unit) {
    // Beside single sign-on this is the second choice, so it steps back.
    val secondary = state.ssoProviderName != null
    Button(
        onClick = onClick,
        enabled = state.isLoginButtonEnabled,
        colors = if (secondary) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            ButtonDefaults.buttonColors()
        },
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth().height(ButtonHeight),
    ) {
        AnimatedContent(targetState = state.isLoading, label = "LoginButtonContent") { isLoading ->
            if (isLoading) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp).testTag("login_loading_indicator")
                )
            } else {
                ButtonLabel(stringResource(Res.string.welcome_login))
            }
        }
    }
}
