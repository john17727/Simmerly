package dev.juanrincon.opensimmer.welcome.presentation.orbit

import dev.juanrincon.opensimmer.auth.domain.ServerInfo
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.welcome.presentation.model.CredentialType

/** Sign-in starts with the server's address; what follows depends on what the server answers. */
data class WelcomeState(
    val serverAddress: String = "",
    val server: ServerStatus = ServerStatus.Unchecked,
    val sso: SsoStatus = SsoStatus.Idle,
    /** On a server with single sign-on, whether password and token sign-in are open. */
    val otherWaysExpanded: Boolean = false,
    val credentialType: CredentialType = CredentialType.CREDENTIALS,
    val username: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    /**
     * Opened by Switch server over the signed-in app: the server is already chosen and checked, and
     * the screen can be closed to stay where you are.
     */
    val switching: Boolean = false,
) {
    val serverInfo: ServerInfo? get() = (server as? ServerStatus.Found)?.info

    val ssoProviderName: UiText?
        get() = serverInfo?.sso?.let { sso ->
            // A server may leave its provider unnamed.
            sso.name.takeIf { it.isNotBlank() }?.asUiText() ?: uiText(StringKey.SingleSignOn)
        }

    val isSigningIn: Boolean get() = sso != SsoStatus.Idle

    val passwordLoginAllowed: Boolean get() = serverInfo?.passwordLoginAllowed ?: true

    /** The chosen way of signing in, or the token when the server has passwords turned off. */
    val effectiveCredentialType: CredentialType
        get() = if (passwordLoginAllowed) credentialType else CredentialType.API_TOKEN

    val isContinueEnabled: Boolean
        get() = serverAddress.isNotBlank() && server != ServerStatus.Checking

    /** The address can't be edited while switching: Switch server already checked it. */
    val isAddressEditable: Boolean get() = !switching

    val showCredentialForm: Boolean
        get() = serverInfo != null && (ssoProviderName == null || (otherWaysExpanded && !isSigningIn))

    val isLoginButtonEnabled: Boolean
        get() = serverInfo != null && password.isNotBlank() &&
            (effectiveCredentialType == CredentialType.API_TOKEN || username.isNotBlank())
}

sealed interface ServerStatus {
    data object Unchecked : ServerStatus
    data object Checking : ServerStatus
    data object Unreachable : ServerStatus
    data class Found(val info: ServerInfo) : ServerStatus
}

enum class SsoStatus {
    Idle,

    /** The browser has the user. */
    AwaitingBrowser,

    /** The provider sent them back and Mealie is being asked for a session. */
    Exchanging,
}
