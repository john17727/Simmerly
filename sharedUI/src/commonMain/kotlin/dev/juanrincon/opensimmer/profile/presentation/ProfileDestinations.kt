package dev.juanrincon.opensimmer.profile.presentation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface ProfileDestinations : NavKey {
    @Serializable
    data object Home : ProfileDestinations

    /**
     * A section open beside the list in the two-pane layout; [name] is a
     * [dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileSection] name. Never on a phone's
     * back stack, where the sections are one scrolling column. With none open the first section shows.
     */
    @Serializable
    data class Section(val name: String) : ProfileDestinations

    /**
     * A screen opened from a row; [row] is a [dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileRow]
     * name. [page] is a screen deeper inside that setting on a phone (e.g. Offline recipes' saved list);
     * the two-pane layout shows those inside the row's pane instead.
     */
    @Serializable
    data class Sub(val row: String, val page: String? = null) : ProfileDestinations
}
