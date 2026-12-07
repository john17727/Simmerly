package dev.juanrincon.simmerly.profile.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.juanrincon.simmerly.core.presentation.BackHandler
import dev.juanrincon.simmerly.core.presentation.OutlinedSurface
import dev.juanrincon.simmerly.profile.domain.ApiToken
import dev.juanrincon.simmerly.profile.presentation.components.ProfileAvatar
import dev.juanrincon.simmerly.profile.presentation.components.SettingsCard
import dev.juanrincon.simmerly.profile.presentation.components.SubScreenHeader
import dev.juanrincon.simmerly.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.simmerly.profile.presentation.components.SwitchRow
import dev.juanrincon.simmerly.profile.presentation.orbit.AccountPermission
import dev.juanrincon.simmerly.profile.presentation.orbit.DetailsError
import dev.juanrincon.simmerly.profile.presentation.orbit.EditProfileIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.EditProfileState
import dev.juanrincon.simmerly.profile.presentation.orbit.PasswordError
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileAccount
import dev.juanrincon.simmerly.profile.presentation.orbit.SignInMethod
import dev.juanrincon.simmerly.profile.presentation.orbit.TokenDialog
import dev.juanrincon.simmerly.timeline.presentation.rememberCameraCapture
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.extension
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import simmerly.shared.generated.resources.*
import simmerly.shared.generated.resources.Res

private const val DISABLED_ALPHA = 0.45f

/** Edit profile as its own phone screen. The token dialog is a bottom sheet here. */
@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditProfileViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    SendOpenedOnce(viewModel)
    SubScreenScaffold(
        title = stringResource(Res.string.edit_profile_title),
        onBack = onBack,
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        ) {
            EditProfileBody(state, viewModel::onEvent)
        }
    }
    EditProfileDialogs(state, viewModel::onEvent, tokenAsSheet = true)
}

/**
 * Edit profile in the foldable and desktop detail pane, under its back-arrow header. The caller
 * scrolls; the token dialog is centred over the window.
 */
@Composable
fun EditProfilePane(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditProfileViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    SendOpenedOnce(viewModel)
    BackHandler(onBack = onBack)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier.fillMaxWidth()) {
        SubScreenHeader(
            breadcrumb = stringResource(Res.string.edit_profile_breadcrumb),
            title = stringResource(Res.string.edit_profile_title),
            onBack = onBack,
        )
        EditProfileBody(state, viewModel::onEvent)
    }
    EditProfileDialogs(state, viewModel::onEvent, tokenAsSheet = false)
}

/** Once per opening, surviving rotation (so typing isn't wiped) but not closing and reopening. */
@Composable
private fun SendOpenedOnce(viewModel: EditProfileViewModel) {
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            viewModel.onEvent(EditProfileIntent.Opened)
        }
    }
}

@Composable
internal fun EditProfileBody(
    state: EditProfileState,
    onEvent: (EditProfileIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(28.dp), modifier = modifier.fillMaxWidth()) {
        if (state.isOffline) {
            Notice(
                icon = Icons.Rounded.CloudOff,
                title = stringResource(Res.string.edit_profile_offline_title),
                body = stringResource(Res.string.edit_profile_offline_body),
            )
        }
        when (state.detailsError) {
            DetailsError.NoResponse, DetailsError.Rejected -> Notice(
                icon = Icons.Rounded.Error,
                title = stringResource(Res.string.edit_profile_save_failed_title),
                body = stringResource(
                    if (state.detailsError == DetailsError.NoResponse) Res.string.edit_profile_save_failed_no_response
                    else Res.string.edit_profile_save_failed_rejected
                ),
                isError = true,
                action = stringResource(Res.string.profile_try_again) to { onEvent(EditProfileIntent.SaveDetails) },
            )
            else -> Unit
        }
        PhotoSection(state, onEvent)
        DetailsSection(state, onEvent)
        if (!state.isManagedElsewhere) PasswordSection(state, onEvent)
        PreferencesSection(state, onEvent)
        TokensSection(state, onEvent)
        if (state.permissions.isNotEmpty()) PermissionsSection(state.permissions)
    }
}

// region Sections

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Footnote(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun PhotoSection(state: EditProfileState, onEvent: (EditProfileIntent) -> Unit) {
    val scope = rememberCoroutineScope()
    val onFile: (PlatformFile) -> Unit = { file ->
        scope.launch {
            onEvent(EditProfileIntent.PhotoPicked(file.readBytes(), file.extension.lowercase().ifEmpty { "jpg" }))
        }
    }
    val picker = rememberFilePickerLauncher(type = FileKitType.Image) { file: PlatformFile? -> file?.let(onFile) }
    val camera = rememberCameraCapture(onFile)
    var menuOpen by remember { mutableStateOf(false) }
    val enabled = state.canEdit && !state.uploadingPhoto
    val changePhoto = stringResource(Res.string.profile_change_photo)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box {
            ProfileAvatar(state.toAccount(), size = 96.dp)
            if (state.uploadingPhoto) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(96.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(32.dp))
                }
            }
            // A 48dp target around the 40dp badge, on the photo's lower corner.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 8.dp, y = 8.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .alpha(if (enabled) 1f else DISABLED_ALPHA)
                    .clickable(enabled = enabled, role = Role.Button, onClickLabel = changePhoto) {
                        if (camera != null) menuOpen = true else picker.launch()
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.background, CircleShape)
                        .padding(3.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                ) {
                    Icon(
                        Icons.Rounded.PhotoCamera,
                        contentDescription = changePhoto,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    camera?.let { takePhoto ->
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.edit_profile_take_photo)) },
                            leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null) },
                            onClick = { menuOpen = false; takePhoto() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.edit_profile_choose_photo)) },
                        leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, null) },
                        onClick = { menuOpen = false; picker.launch() },
                    )
                }
            }
        }
        when {
            state.uploadingPhoto -> Footnote(stringResource(Res.string.edit_profile_photo_uploading))
            state.photoFailed -> Footnote(stringResource(Res.string.edit_profile_photo_failed), MaterialTheme.colorScheme.error)
            else -> Footnote(stringResource(Res.string.edit_profile_photo_note))
        }
    }
}

@Composable
private fun DetailsSection(state: EditProfileState, onEvent: (EditProfileIntent) -> Unit) {
    val provider = state.signIn.label()
    val locked = state.isManagedElsewhere
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(stringResource(Res.string.edit_profile_details))
        if (locked) {
            Notice(icon = Icons.Rounded.Badge, body = stringResource(Res.string.edit_profile_managed_note, provider))
        }
        OutlinedTextField(
            value = state.fullName,
            onValueChange = { onEvent(EditProfileIntent.FullNameChanged(it)) },
            label = { Text(stringResource(Res.string.edit_profile_full_name)) },
            singleLine = true,
            enabled = state.loaded,
            isError = state.loaded && state.fullName.isBlank(),
            supportingText = if (state.loaded && state.fullName.isBlank()) {
                { Text(stringResource(Res.string.edit_profile_full_name_required)) }
            } else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        val usernameError = when {
            state.detailsError == DetailsError.UsernameTaken -> stringResource(Res.string.edit_profile_username_taken)
            !locked && state.loaded && state.username.isBlank() -> stringResource(Res.string.edit_profile_username_required)
            else -> null
        }
        OutlinedTextField(
            value = state.username,
            onValueChange = { onEvent(EditProfileIntent.UsernameChanged(it)) },
            label = { Text(stringResource(Res.string.edit_profile_username)) },
            prefix = { Text("@") },
            singleLine = true,
            enabled = state.loaded && !locked,
            isError = usernameError != null,
            trailingIcon = when {
                usernameError != null -> { { Icon(Icons.Rounded.Error, null) } }
                locked -> { { Icon(Icons.Rounded.Lock, null) } }
                else -> null
            },
            supportingText = {
                Text(
                    usernameError
                        ?: if (locked) stringResource(Res.string.edit_profile_managed_by, provider)
                        else stringResource(Res.string.edit_profile_username_help)
                )
            },
            colors = lockedFieldColors(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next, keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxWidth(),
        )
        val emailInvalid = !locked && state.loaded && state.email.isNotBlank() && !state.detailsValid &&
            state.fullName.isNotBlank() && state.username.isNotBlank()
        val emailError = when {
            state.detailsError == DetailsError.EmailTaken -> stringResource(Res.string.edit_profile_email_taken)
            emailInvalid || (!locked && state.loaded && state.email.isBlank()) ->
                stringResource(Res.string.edit_profile_email_invalid)
            else -> null
        }
        OutlinedTextField(
            value = state.email,
            onValueChange = { onEvent(EditProfileIntent.EmailChanged(it)) },
            label = { Text(stringResource(Res.string.edit_profile_email)) },
            singleLine = true,
            enabled = state.loaded && !locked,
            isError = emailError != null,
            trailingIcon = when {
                emailError != null -> { { Icon(Icons.Rounded.Error, null) } }
                locked -> { { Icon(Icons.Rounded.Lock, null) } }
                else -> null
            },
            supportingText = when {
                emailError != null -> { { Text(emailError) } }
                locked -> { { Text(stringResource(Res.string.edit_profile_managed_by, provider)) } }
                else -> null
            },
            colors = lockedFieldColors(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
        )
        val saved = state.detailsSaved && !state.detailsChanged
        OutlinedButton(
            onClick = { onEvent(EditProfileIntent.SaveDetails) },
            enabled = state.canSaveDetails,
            modifier = Modifier.align(Alignment.End),
        ) {
            when {
                state.savingDetails -> {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                saved -> {
                    Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
            }
            Text(stringResource(if (saved) Res.string.edit_profile_saved else Res.string.edit_profile_save_details))
        }
    }
}

/** Locked (SSO) fields read as filled grey rather than faded out. */
@Composable
private fun lockedFieldColors() = OutlinedTextFieldDefaults.colors(
    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledPrefixColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun PasswordSection(state: EditProfileState, onEvent: (EditProfileIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(Res.string.edit_profile_password))
        SettingsCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, enabled = state.loaded) { onEvent(EditProfileIntent.TogglePassword) }
                    .defaultMinSize(minHeight = 64.dp)
                    .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.edit_profile_change_password),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    if (state.passwordChanged) {
                        Text(
                            stringResource(Res.string.edit_profile_password_updated),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                Icon(
                    if (state.passwordOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
            AnimatedVisibility(visible = state.passwordOpen, enter = expandVertically(), exit = shrinkVertically()) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PasswordForm(state, onEvent)
                }
            }
        }
    }
}

@Composable
private fun PasswordForm(state: EditProfileState, onEvent: (EditProfileIntent) -> Unit) {
    val wrongCurrent = state.passwordError == PasswordError.WrongCurrent
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
    ) {
        PasswordField(
            value = state.currentPassword,
            onValueChange = { onEvent(EditProfileIntent.CurrentPasswordChanged(it)) },
            label = stringResource(Res.string.edit_profile_current_password),
            isError = wrongCurrent,
            supporting = if (wrongCurrent) {
                { ErrorLine(stringResource(Res.string.edit_profile_current_password_wrong)) }
            } else null,
            imeAction = ImeAction.Next,
        )
        PasswordField(
            value = state.newPassword,
            onValueChange = { onEvent(EditProfileIntent.NewPasswordChanged(it)) },
            label = stringResource(Res.string.edit_profile_new_password),
            supporting = { StrengthMeter(state.newPassword, state.passwordStrength) },
            imeAction = ImeAction.Next,
        )
        PasswordField(
            value = state.confirmPassword,
            onValueChange = { onEvent(EditProfileIntent.ConfirmPasswordChanged(it)) },
            label = stringResource(Res.string.edit_profile_confirm_password),
            isError = state.confirmPassword.isNotEmpty() && !state.passwordsMatch &&
                state.confirmPassword.length >= state.newPassword.length,
            supporting = when {
                state.passwordsMatch -> { { SuccessLine(stringResource(Res.string.edit_profile_passwords_match)) } }
                state.confirmPassword.isNotEmpty() && state.confirmPassword.length >= state.newPassword.length ->
                    { { ErrorLine(stringResource(Res.string.edit_profile_passwords_differ)) } }
                else -> null
            },
            imeAction = ImeAction.Done,
        )
        if (state.passwordError == PasswordError.NoResponse) {
            ErrorLine(stringResource(Res.string.edit_profile_password_no_response))
        }
        OutlinedButton(
            onClick = { onEvent(EditProfileIntent.UpdatePassword) },
            enabled = state.canUpdatePassword,
            modifier = Modifier.align(Alignment.End),
        ) {
            if (state.savingPassword) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(stringResource(Res.string.edit_profile_update_password))
        }
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    imeAction: ImeAction,
    isError: Boolean = false,
    supporting: (@Composable () -> Unit)? = null,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    // The secure field keeps its own text; mirror it both ways so the form can also clear it.
    val field = rememberTextFieldState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.drop(1).collect { currentOnValueChange(it) }
    }
    LaunchedEffect(value) {
        if (value != field.text.toString()) field.setTextAndPlaceCursorAtEnd(value)
    }
    OutlinedSecureTextField(
        state = field,
        label = { Text(label) },
        isError = isError,
        supportingText = supporting,
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = stringResource(
                        if (visible) Res.string.edit_profile_hide_password else Res.string.edit_profile_show_password
                    ),
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Four bars that fill with the password's strength, and what that strength means. */
@Composable
private fun StrengthMeter(password: String, strength: Int) {
    val scheme = MaterialTheme.colorScheme
    val empty = password.isEmpty()
    val color = when (strength) {
        0, 1 -> scheme.error
        2 -> scheme.secondary
        else -> scheme.tertiary
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!empty) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                repeat(4) { index ->
                    Box(
                        Modifier.weight(1f).height(4.dp).clip(CircleShape)
                            .background(if (index < strength) color else scheme.outlineVariant)
                    )
                }
            }
        }
        val label = when {
            empty -> Res.string.edit_profile_strength_hint
            password.length < EditProfileState.MIN_PASSWORD_LENGTH -> Res.string.edit_profile_strength_too_short
            strength <= 1 -> Res.string.edit_profile_strength_weak
            strength == 2 -> Res.string.edit_profile_strength_fair
            strength == 3 -> Res.string.edit_profile_strength_strong
            else -> Res.string.edit_profile_strength_very_strong
        }
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodySmall,
            color = if (empty) scheme.onSurfaceVariant else color,
        )
    }
}

@Composable
private fun ErrorLine(text: String) = StatusLine(Icons.Rounded.Error, text, MaterialTheme.colorScheme.error)

@Composable
private fun SuccessLine(text: String) = StatusLine(Icons.Rounded.CheckCircle, text, MaterialTheme.colorScheme.tertiary)

@Composable
private fun StatusLine(icon: ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, Modifier.size(16.dp), tint = color)
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@Composable
private fun PreferencesSection(state: EditProfileState, onEvent: (EditProfileIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(Res.string.edit_profile_preferences))
        SettingsCard {
            SwitchRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(Res.string.edit_profile_advanced),
                subtitle = stringResource(Res.string.edit_profile_advanced_sub),
                checked = state.advanced,
                enabled = state.canEdit,
                onCheckedChange = { onEvent(EditProfileIntent.AdvancedToggled(it)) },
            )
        }
        Footnote(stringResource(Res.string.edit_profile_preferences_note))
    }
}

@Composable
private fun TokensSection(state: EditProfileState, onEvent: (EditProfileIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(Res.string.edit_profile_tokens))
        SettingsCard {
            if (state.tokens.isEmpty()) {
                Text(
                    stringResource(Res.string.edit_profile_tokens_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            state.tokens.forEachIndexed { index, token ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                TokenRow(token, enabled = state.canEdit, onDelete = { onEvent(EditProfileIntent.DeleteTokenClicked(token)) })
            }
        }
        if (state.deleteFailed) ErrorLine(stringResource(Res.string.edit_profile_delete_failed))
        OutlinedButton(
            onClick = { onEvent(EditProfileIntent.CreateTokenClicked) },
            enabled = state.canEdit,
            contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
        ) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.edit_profile_create_token))
        }
        Footnote(stringResource(Res.string.edit_profile_tokens_note))
    }
}

@Composable
private fun TokenRow(token: ApiToken, enabled: Boolean, onDelete: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(Icons.Rounded.Key, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(
                token.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            token.createdAt?.let {
                Text(
                    stringResource(Res.string.edit_profile_token_created_on, formatShortDate(it)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onDelete, enabled = enabled) {
            Icon(
                Icons.Rounded.Delete,
                contentDescription = stringResource(Res.string.edit_profile_delete_token, token.name),
                tint = if (enabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionsSection(permissions: List<AccountPermission>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(Res.string.edit_profile_permissions))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            permissions.forEach { PermissionChip(it) }
        }
        Footnote(stringResource(Res.string.edit_profile_permissions_note))
    }
}

/** A read-only chip; the design draws these like selected filter chips, but they don't toggle. */
@Composable
private fun PermissionChip(permission: AccountPermission) {
    val (icon, label) = when (permission) {
        AccountPermission.Admin -> Icons.Rounded.AdminPanelSettings to Res.string.edit_profile_permission_admin
        AccountPermission.Invite -> Icons.Rounded.PersonAdd to Res.string.edit_profile_permission_invite
        AccountPermission.ManageHousehold -> Icons.Rounded.Home to Res.string.edit_profile_permission_household
        AccountPermission.ManageGroup -> Icons.Rounded.Groups to Res.string.edit_profile_permission_group
        AccountPermission.Organize -> Icons.Rounded.Category to Res.string.edit_profile_permission_organize
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.height(32.dp).padding(start = 8.dp, end = 12.dp),
        ) {
            Icon(icon, null, Modifier.size(18.dp))
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A banner card: neutral (offline, SSO note) or error (save failed), with an optional text action. */
@Composable
private fun Notice(
    icon: ImageVector,
    body: String,
    title: String? = null,
    isError: Boolean = false,
    action: Pair<String, () -> Unit>? = null,
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedSurface(
        color = if (isError) scheme.errorContainer.copy(alpha = 0.5f) else scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = if (action != null) 8.dp else 16.dp),
        ) {
            Icon(icon, null, Modifier.padding(top = 2.dp).size(20.dp), tint = if (isError) scheme.error else scheme.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (title != null) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (title != null) scheme.onSurfaceVariant else scheme.onSurface,
                )
            }
            action?.let { (label, onClick) ->
                TextButton(onClick = onClick) { Text(label, color = if (isError) scheme.error else scheme.primary) }
            }
        }
    }
}

// endregion

// region Dialogs

@Composable
private fun EditProfileDialogs(state: EditProfileState, onEvent: (EditProfileIntent) -> Unit, tokenAsSheet: Boolean) {
    state.tokenDialog?.let { dialog ->
        if (tokenAsSheet) TokenSheet(dialog, onEvent) else TokenDialogWindow(dialog, onEvent)
    }
    state.confirmDelete?.let { token ->
        AlertDialog(
            onDismissRequest = { onEvent(EditProfileIntent.DeleteTokenDismissed) },
            icon = { Icon(Icons.Rounded.KeyOff, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(Res.string.edit_profile_delete_token_title, token.name)) },
            text = { Text(stringResource(Res.string.edit_profile_delete_token_body)) },
            confirmButton = {
                TextButton(onClick = { onEvent(EditProfileIntent.DeleteTokenConfirmed) }) {
                    Text(stringResource(Res.string.edit_profile_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(EditProfileIntent.DeleteTokenDismissed) }) {
                    Text(stringResource(Res.string.profile_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TokenSheet(dialog: TokenDialog, onEvent: (EditProfileIntent) -> Unit) {
    // While Mealie makes the token the sheet stays put: closing it would lose the only showing.
    val creating by rememberUpdatedState((dialog as? TokenDialog.Naming)?.creating == true)
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { it != SheetValue.Hidden || !creating },
    )
    ModalBottomSheet(
        onDismissRequest = { onEvent(EditProfileIntent.TokenDialogDismissed) },
        sheetState = sheetState,
    ) {
        CreateTokenContent(
            dialog = dialog,
            onEvent = onEvent,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp).navigationBarsPadding(),
        )
    }
}

@Composable
private fun TokenDialogWindow(dialog: TokenDialog, onEvent: (EditProfileIntent) -> Unit) {
    Dialog(onDismissRequest = { onEvent(EditProfileIntent.TokenDialogDismissed) }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
        ) {
            CreateTokenContent(dialog, onEvent, Modifier.padding(horizontal = 16.dp, vertical = 24.dp))
        }
    }
}

@Composable
private fun CreateTokenContent(dialog: TokenDialog, onEvent: (EditProfileIntent) -> Unit, modifier: Modifier = Modifier) {
    when (dialog) {
        is TokenDialog.Naming -> NameToken(dialog, onEvent, modifier)
        is TokenDialog.Created -> RevealToken(dialog, onDone = { onEvent(EditProfileIntent.TokenDialogDismissed) }, modifier)
    }
}

@Composable
private fun NameToken(dialog: TokenDialog.Naming, onEvent: (EditProfileIntent) -> Unit, modifier: Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(stringResource(Res.string.edit_profile_new_token_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(Res.string.edit_profile_new_token_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(
            value = dialog.name,
            onValueChange = { onEvent(EditProfileIntent.TokenNameChanged(it)) },
            label = { Text(stringResource(Res.string.edit_profile_token_name)) },
            placeholder = { Text(stringResource(Res.string.edit_profile_token_name_placeholder)) },
            singleLine = true,
            enabled = !dialog.creating,
            isError = dialog.failed,
            supportingText = {
                Text(
                    stringResource(
                        if (dialog.failed) Res.string.edit_profile_token_create_failed
                        else Res.string.edit_profile_token_name_help
                    )
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = { onEvent(EditProfileIntent.TokenDialogDismissed) }, enabled = !dialog.creating) {
                Text(stringResource(Res.string.profile_cancel))
            }
            Button(
                onClick = { onEvent(EditProfileIntent.CreateTokenConfirmed) },
                enabled = dialog.name.isNotBlank() && !dialog.creating,
            ) {
                if (dialog.creating) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(stringResource(Res.string.edit_profile_create_token))
            }
        }
    }
}

@Suppress("DEPRECATION") // LocalClipboard needs a platform ClipEntry; plain text is all this copies.
@Composable
private fun RevealToken(dialog: TokenDialog.Created, onDone: () -> Unit, modifier: Modifier) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000)
            copied = false
        }
    }
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(CircleShape).background(scheme.tertiaryContainer),
            ) {
                Icon(Icons.Rounded.Key, null, Modifier.size(22.dp), tint = scheme.onTertiaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.edit_profile_token_created_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    dialog.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        OutlinedSurface(color = scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
                SelectionContainer {
                    Text(
                        dialog.token,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(4.dp),
                    )
                }
                FilledTonalButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(dialog.token))
                        copied = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (copied) Res.string.edit_profile_copied else Res.string.edit_profile_copy_token))
                }
            }
        }
        Surface(shape = RoundedCornerShape(12.dp), color = scheme.errorContainer.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Icon(Icons.Rounded.Warning, null, Modifier.size(20.dp), tint = scheme.onErrorContainer)
                Text(
                    stringResource(Res.string.edit_profile_token_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onErrorContainer,
                )
            }
        }
        Button(onClick = onDone, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(Res.string.edit_profile_done))
        }
    }
}

// endregion

private fun EditProfileState.toAccount() = ProfileAccount(
    name = fullName,
    handle = username,
    initials = initials,
    image = image,
    isAdmin = false,
    householdName = "",
)

@Composable
private fun SignInMethod.label(): String = when (this) {
    SignInMethod.Mealie -> ""
    is SignInMethod.Oidc -> if (provider.isBlank()) stringResource(Res.string.edit_profile_provider_oidc_unnamed)
    else stringResource(Res.string.edit_profile_provider_oidc, provider)
    SignInMethod.Ldap -> stringResource(Res.string.edit_profile_provider_ldap)
    SignInMethod.ReverseProxy -> stringResource(Res.string.edit_profile_provider_proxy)
}
