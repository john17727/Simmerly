package dev.juanrincon.opensimmer.welcome.presentation.orbit

import dev.juanrincon.opensimmer.welcome.presentation.model.CredentialType

sealed interface WelcomeIntent {
    data class OnCredentialTypeChanged(val credentialType: CredentialType) : WelcomeIntent
    data class OnServerAddressChanged(val value: String) : WelcomeIntent
    data class OnUsernameChanged(val value: String) : WelcomeIntent
    data class OnPasswordChanged(val value: String) : WelcomeIntent
    data object OnContinueClicked : WelcomeIntent
    data object OnToggleOtherWays : WelcomeIntent
    data object OnSsoClicked : WelcomeIntent
    data class OnSsoRedirect(val url: String) : WelcomeIntent
    /** The browser was closed without coming back. */
    data object OnSsoCancelled : WelcomeIntent
    data object OnLoginClicked : WelcomeIntent

    /** Closes the sign-in opened by Switch server, staying on the current server. */
    data object OnSwitchClosed : WelcomeIntent
}
