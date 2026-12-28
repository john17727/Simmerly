package dev.juanrincon.opensimmer.welcome.presentation.orbit

import dev.juanrincon.opensimmer.core.presentation.UiText

sealed interface WelcomeSideEffect {
    data class LoginFailed(val message: UiText) : WelcomeSideEffect

    /** Open [url] in the system browser. */
    data class OpenAuthorization(val url: String) : WelcomeSideEffect

    /** Single sign-on didn't go through; offered with a retry. */
    data class SsoFailed(val message: UiText) : WelcomeSideEffect
}
