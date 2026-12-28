package dev.juanrincon.opensimmer.profile.presentation.orbit

import dev.juanrincon.opensimmer.profile.domain.ApiToken

/** How the user signs in; anything but [Mealie] manages the username, email and password elsewhere. */
sealed interface SignInMethod {
    data object Mealie : SignInMethod
    /** [provider] is the server's provider name, blank when it doesn't give one. */
    data class Oidc(val provider: String) : SignInMethod
    data object Ldap : SignInMethod
    data object ReverseProxy : SignInMethod
}

/** The permission chips under "What you can do", in display order. */
enum class AccountPermission { Admin, Invite, ManageHousehold, ManageGroup, Organize }

enum class DetailsError { UsernameTaken, EmailTaken, Rejected, NoResponse }

enum class PasswordError { WrongCurrent, NoResponse }

sealed interface TokenDialog {
    data class Naming(val name: String = "", val creating: Boolean = false, val failed: Boolean = false) : TokenDialog
    /** The one time the token's value is shown. */
    data class Created(val name: String, val token: String) : TokenDialog
}

data class EditProfileState(
    /** False until the cached user has loaded, so the form doesn't flash empty fields. */
    val loaded: Boolean = false,
    val userId: String = "",
    val initials: String = "",
    val image: String = "",
    val signIn: SignInMethod = SignInMethod.Mealie,
    /** True when the server couldn't be reached on open: everything shows, nothing saves. */
    val isOffline: Boolean = false,

    // Details: what the server has, and what the user is typing.
    val savedFullName: String = "",
    val savedUsername: String = "",
    val savedEmail: String = "",
    val fullName: String = "",
    val username: String = "",
    val email: String = "",
    val savingDetails: Boolean = false,
    val detailsError: DetailsError? = null,
    val detailsSaved: Boolean = false,

    val uploadingPhoto: Boolean = false,
    val photoFailed: Boolean = false,

    val passwordOpen: Boolean = false,
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val savingPassword: Boolean = false,
    val passwordError: PasswordError? = null,
    val passwordChanged: Boolean = false,

    val advanced: Boolean = false,
    val tokens: List<ApiToken> = emptyList(),
    val tokenDialog: TokenDialog? = null,
    val confirmDelete: ApiToken? = null,
    val deleteFailed: Boolean = false,
    val permissions: List<AccountPermission> = emptyList(),
) {
    /** Username, email and password belong to the SSO or LDAP provider; only the name and photo are ours. */
    val isManagedElsewhere: Boolean get() = signIn != SignInMethod.Mealie

    val canEdit: Boolean get() = loaded && !isOffline

    val detailsChanged: Boolean
        get() = fullName.trim() != savedFullName ||
            (!isManagedElsewhere && (username.trim() != savedUsername || email.trim() != savedEmail))

    val detailsValid: Boolean
        get() = fullName.isNotBlank() &&
            (isManagedElsewhere || (username.isNotBlank() && email.trim().looksLikeEmail()))

    val canSaveDetails: Boolean get() = canEdit && detailsChanged && detailsValid && !savingDetails

    val passwordStrength: Int get() = passwordStrength(newPassword)

    val passwordsMatch: Boolean get() = confirmPassword.isNotEmpty() && confirmPassword == newPassword

    val canUpdatePassword: Boolean
        get() = canEdit && currentPassword.isNotEmpty() && newPassword.length >= MIN_PASSWORD_LENGTH &&
            passwordsMatch && !savingPassword

    companion object {
        /** Mealie's own minimum for a new password. */
        const val MIN_PASSWORD_LENGTH = 8
    }
}

sealed interface EditProfileIntent {
    /** The screen opened: start from the saved values and check the server. Sent once per opening. */
    data object Opened : EditProfileIntent

    data class FullNameChanged(val value: String) : EditProfileIntent
    data class UsernameChanged(val value: String) : EditProfileIntent
    data class EmailChanged(val value: String) : EditProfileIntent
    data object SaveDetails : EditProfileIntent

    data class PhotoPicked(val bytes: ByteArray, val extension: String) : EditProfileIntent {
        override fun equals(other: Any?) = other is PhotoPicked && other.extension == extension &&
            other.bytes.contentEquals(bytes)
        override fun hashCode() = 31 * bytes.contentHashCode() + extension.hashCode()
    }

    data object TogglePassword : EditProfileIntent
    data class CurrentPasswordChanged(val value: String) : EditProfileIntent
    data class NewPasswordChanged(val value: String) : EditProfileIntent
    data class ConfirmPasswordChanged(val value: String) : EditProfileIntent
    data object UpdatePassword : EditProfileIntent

    data class AdvancedToggled(val enabled: Boolean) : EditProfileIntent

    data object CreateTokenClicked : EditProfileIntent
    data class TokenNameChanged(val value: String) : EditProfileIntent
    data object CreateTokenConfirmed : EditProfileIntent
    data object TokenDialogDismissed : EditProfileIntent

    data class DeleteTokenClicked(val token: ApiToken) : EditProfileIntent
    data object DeleteTokenConfirmed : EditProfileIntent
    data object DeleteTokenDismissed : EditProfileIntent
}

/**
 * 0 for nothing typed, 1 for under Mealie's 8-character minimum or only just over it, up to 4.
 * Length counts most; mixing letters, digits and symbols adds a step.
 */
fun passwordStrength(password: String): Int {
    if (password.isEmpty()) return 0
    if (password.length < EditProfileState.MIN_PASSWORD_LENGTH) return 1
    val classes = listOf(
        password.any { it.isLowerCase() },
        password.any { it.isUpperCase() },
        password.any { it.isDigit() },
        password.any { !it.isLetterOrDigit() },
    ).count { it }
    var score = 1
    if (password.length >= 12) score++
    if (classes >= 2) score++
    if (password.length >= 20 || (password.length >= 16 && classes >= 3)) score++
    return score
}

private fun String.looksLikeEmail(): Boolean {
    val at = indexOf('@')
    return at > 0 && at < length - 1 && none { it.isWhitespace() }
}
