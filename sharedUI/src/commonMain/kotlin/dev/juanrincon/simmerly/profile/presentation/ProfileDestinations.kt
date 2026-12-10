package dev.juanrincon.simmerly.profile.presentation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface ProfileDestinations : NavKey {
    @Serializable
    data object Home : ProfileDestinations

    /**
     * A screen opened from a row; [row] is a [dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRow]
     * name. [page] is a screen deeper inside that setting on a phone (e.g. Offline recipes' saved list);
     * the two-pane layout shows those inside the row's pane instead.
     */
    @Serializable
    data class Sub(val row: String, val page: String? = null) : ProfileDestinations
}
