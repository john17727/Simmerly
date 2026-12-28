package dev.juanrincon.opensimmer.navigation.auth

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface AuthDestinations : NavKey {

    @Serializable
    data object Login : AuthDestinations

    @Serializable
    data object App : AuthDestinations

    @Serializable
    data object Splash : AuthDestinations

    @Serializable
    data object InitialLoad : AuthDestinations

    /** Sign-in for Switch server, over the signed-in app. */
    @Serializable
    data object SwitchSignIn : AuthDestinations
}

fun AuthRoute.toDestination(): AuthDestinations = when (this) {
    AuthRoute.Splash -> AuthDestinations.Splash
    AuthRoute.Login -> AuthDestinations.Login
    AuthRoute.InitialLoad -> AuthDestinations.InitialLoad
    AuthRoute.App -> AuthDestinations.App
}