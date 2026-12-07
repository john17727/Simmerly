package dev.juanrincon.simmerly.profile.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.simmerly.profile.domain.AccountError
import dev.juanrincon.simmerly.profile.domain.AccountExtras
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.profile.presentation.orbit.AccountPermission
import dev.juanrincon.simmerly.profile.presentation.orbit.DetailsError
import dev.juanrincon.simmerly.profile.presentation.orbit.EditProfileIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.EditProfileState
import dev.juanrincon.simmerly.profile.presentation.orbit.PasswordError
import dev.juanrincon.simmerly.profile.presentation.orbit.SignInMethod
import dev.juanrincon.simmerly.profile.presentation.orbit.TokenDialog
import dev.juanrincon.simmerly.recipes.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

/** Edit profile: details, photo, password, Mealie preferences and API tokens for the signed-in user. */
class EditProfileViewModel(
    private val repository: ProfileRepository,
) : OrbitContainerHost<EditProfileState, EditProfileState, Nothing>, ViewModel() {

    override val container: OrbitContainer<EditProfileState, EditProfileState, Nothing> =
        orbitContainer(initialState = EditProfileState()) { observe() }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<EditProfileState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: EditProfileIntent) {
        when (event) {
            // The two-pane layout keeps this ViewModel between openings, so each one starts clean.
            EditProfileIntent.Opened -> intent {
                reduce {
                    state.copy(
                        fullName = state.savedFullName,
                        username = state.savedUsername,
                        email = state.savedEmail,
                        detailsError = null,
                        detailsSaved = false,
                        photoFailed = false,
                        passwordOpen = false,
                        currentPassword = "",
                        newPassword = "",
                        confirmPassword = "",
                        passwordError = null,
                        passwordChanged = false,
                        tokenDialog = null,
                        confirmDelete = null,
                        deleteFailed = false,
                    )
                }
                refresh()
            }
            is EditProfileIntent.FullNameChanged -> intent {
                reduce { state.copy(fullName = event.value, detailsError = state.detailsError.clearedBy(null), detailsSaved = false) }
            }
            is EditProfileIntent.UsernameChanged -> intent {
                reduce {
                    state.copy(
                        username = event.value,
                        detailsError = state.detailsError.clearedBy(DetailsError.UsernameTaken),
                        detailsSaved = false,
                    )
                }
            }
            is EditProfileIntent.EmailChanged -> intent {
                reduce {
                    state.copy(
                        email = event.value,
                        detailsError = state.detailsError.clearedBy(DetailsError.EmailTaken),
                        detailsSaved = false,
                    )
                }
            }
            EditProfileIntent.SaveDetails -> saveDetails()
            is EditProfileIntent.PhotoPicked -> uploadPhoto(event.bytes, event.extension)

            EditProfileIntent.TogglePassword -> intent {
                reduce { state.copy(passwordOpen = !state.passwordOpen, passwordChanged = false) }
            }
            is EditProfileIntent.CurrentPasswordChanged -> intent {
                reduce { state.copy(currentPassword = event.value, passwordError = null) }
            }
            is EditProfileIntent.NewPasswordChanged -> intent {
                reduce { state.copy(newPassword = event.value, passwordError = state.passwordError.keepWrongCurrent()) }
            }
            is EditProfileIntent.ConfirmPasswordChanged -> intent {
                reduce { state.copy(confirmPassword = event.value, passwordError = state.passwordError.keepWrongCurrent()) }
            }
            EditProfileIntent.UpdatePassword -> updatePassword()

            is EditProfileIntent.AdvancedToggled -> setAdvanced(event.enabled)

            EditProfileIntent.CreateTokenClicked -> intent {
                if (state.canEdit) reduce { state.copy(tokenDialog = TokenDialog.Naming()) }
            }
            is EditProfileIntent.TokenNameChanged -> intent {
                val dialog = state.tokenDialog as? TokenDialog.Naming ?: return@intent
                reduce { state.copy(tokenDialog = dialog.copy(name = event.value, failed = false)) }
            }
            EditProfileIntent.CreateTokenConfirmed -> createToken()
            EditProfileIntent.TokenDialogDismissed -> intent {
                // Mealie is already making the token; closing now would lose its only showing.
                if ((state.tokenDialog as? TokenDialog.Naming)?.creating != true) {
                    reduce { state.copy(tokenDialog = null) }
                }
            }

            is EditProfileIntent.DeleteTokenClicked -> intent {
                if (state.canEdit) reduce { state.copy(confirmDelete = event.token, deleteFailed = false) }
            }
            EditProfileIntent.DeleteTokenConfirmed -> deleteToken()
            EditProfileIntent.DeleteTokenDismissed -> intent { reduce { state.copy(confirmDelete = null) } }
        }
    }

    private fun observe() = intent {
        combine(repository.observeUser(), repository.observeAccount()) { user, account -> user to account }
            .collect { (user, account) ->
                if (user == null) return@collect
                reduce { state.withUser(user, account) }
            }
    }

    private fun refresh() = intent {
        repository.refreshAccount().onLeft { reduce { state.copy(isOffline = true) } }
            .onRight { reduce { state.copy(isOffline = false) } }
    }

    private fun saveDetails() = intent {
        val s = state
        if (!s.canSaveDetails) return@intent
        val nameChanged = s.fullName.trim() != s.savedFullName
        val usernameChanged = !s.isManagedElsewhere && s.username.trim() != s.savedUsername
        val emailChanged = !s.isManagedElsewhere && s.email.trim() != s.savedEmail
        reduce { state.copy(savingDetails = true, detailsError = null, detailsSaved = false) }
        repository.saveDetails(
            fullName = s.fullName.takeIf { nameChanged },
            username = s.username.takeIf { usernameChanged },
            email = s.email.takeIf { emailChanged },
        ).fold(
            ifLeft = { error ->
                // Mealie answers any refused update with the same 400, so the field that changed takes the blame.
                val detailsError = when (error) {
                    AccountError.Rejected -> when {
                        usernameChanged -> DetailsError.UsernameTaken
                        emailChanged -> DetailsError.EmailTaken
                        else -> DetailsError.Rejected
                    }
                    is AccountError.Network -> DetailsError.NoResponse
                }
                reduce { state.copy(savingDetails = false, detailsError = detailsError) }
            },
            ifRight = { reduce { state.copy(savingDetails = false, detailsSaved = true) } },
        )
    }

    private fun uploadPhoto(bytes: ByteArray, extension: String) = intent {
        if (!state.canEdit) return@intent
        reduce { state.copy(uploadingPhoto = true, photoFailed = false) }
        val result = repository.uploadPhoto(bytes, extension)
        reduce { state.copy(uploadingPhoto = false, photoFailed = result.isLeft()) }
    }

    private fun updatePassword() = intent {
        val s = state
        if (!s.canUpdatePassword || s.isManagedElsewhere) return@intent
        reduce { state.copy(savingPassword = true, passwordError = null, passwordChanged = false) }
        repository.changePassword(s.currentPassword, s.newPassword).fold(
            ifLeft = { error ->
                val passwordError = when (error) {
                    AccountError.Rejected -> PasswordError.WrongCurrent
                    is AccountError.Network -> PasswordError.NoResponse
                }
                reduce { state.copy(savingPassword = false, passwordError = passwordError) }
            },
            ifRight = {
                reduce {
                    state.copy(
                        savingPassword = false,
                        passwordOpen = false,
                        passwordChanged = true,
                        currentPassword = "",
                        newPassword = "",
                        confirmPassword = "",
                    )
                }
            },
        )
    }

    private fun setAdvanced(enabled: Boolean) = intent {
        if (!state.canEdit) return@intent
        reduce { state.copy(advanced = enabled) }
        repository.setAdvanced(enabled).onLeft { reduce { state.copy(advanced = !enabled) } }
    }

    private fun createToken() = intent {
        val dialog = state.tokenDialog as? TokenDialog.Naming ?: return@intent
        if (dialog.name.isBlank() || dialog.creating) return@intent
        reduce { state.copy(tokenDialog = dialog.copy(creating = true, failed = false)) }
        repository.createToken(dialog.name).fold(
            ifLeft = { reduce { state.copy(tokenDialog = dialog.copy(creating = false, failed = true)) } },
            ifRight = { token ->
                reduce { state.copy(tokenDialog = TokenDialog.Created(name = dialog.name.trim(), token = token)) }
            },
        )
    }

    private fun deleteToken() = intent {
        val token = state.confirmDelete ?: return@intent
        reduce { state.copy(confirmDelete = null, deleteFailed = false) }
        repository.deleteToken(token.id).onLeft { reduce { state.copy(deleteFailed = true) } }
    }
}

/**
 * Takes the cached user and account. A field the user hasn't touched follows the server's value;
 * one they've edited keeps their text.
 */
private fun EditProfileState.withUser(user: User, account: AccountExtras?): EditProfileState {
    fun follow(draft: String, saved: String, next: String) = if (!loaded || draft.trim() == saved) next else draft
    val name = user.fullName
    return copy(
        loaded = true,
        userId = user.id,
        initials = initialsOf(name.ifBlank { user.username }),
        image = user.image,
        signIn = signInMethodOf(user.authMethod, account?.ssoProvider.orEmpty()),
        savedFullName = name,
        savedUsername = user.username,
        savedEmail = user.email,
        fullName = follow(fullName, savedFullName, name),
        username = follow(username, savedUsername, user.username),
        email = follow(email, savedEmail, user.email),
        advanced = account?.advanced ?: advanced,
        tokens = account?.tokens ?: tokens,
        permissions = buildList {
            if (user.admin) add(AccountPermission.Admin)
            if (user.permissions.canInvite) add(AccountPermission.Invite)
            if (user.permissions.canManageHousehold) add(AccountPermission.ManageHousehold)
            if (user.permissions.canManage) add(AccountPermission.ManageGroup)
            if (user.permissions.canOrganize) add(AccountPermission.Organize)
        },
    )
}

internal fun signInMethodOf(authMethod: String, provider: String): SignInMethod = when (authMethod.lowercase()) {
    "oidc" -> SignInMethod.Oidc(provider)
    "ldap" -> SignInMethod.Ldap
    "reverseproxy" -> SignInMethod.ReverseProxy
    else -> SignInMethod.Mealie
}

/** Editing a field clears the error that field caused, and the general ones. */
private fun DetailsError?.clearedBy(fieldError: DetailsError?): DetailsError? = when (this) {
    null, DetailsError.Rejected, DetailsError.NoResponse -> null
    fieldError -> null
    else -> this
}

private fun PasswordError?.keepWrongCurrent(): PasswordError? = this.takeIf { it == PasswordError.WrongCurrent }
