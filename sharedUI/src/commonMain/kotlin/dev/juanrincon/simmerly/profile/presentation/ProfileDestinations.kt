package dev.juanrincon.simmerly.profile.presentation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface ProfileDestinations : NavKey {
    @Serializable
    data object Home : ProfileDestinations

    /** A screen opened from a row; [row] is a [dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRow] name. */
    @Serializable
    data class Sub(val row: String) : ProfileDestinations
}
