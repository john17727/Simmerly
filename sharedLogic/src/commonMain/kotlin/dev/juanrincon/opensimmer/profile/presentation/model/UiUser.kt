package dev.juanrincon.opensimmer.profile.presentation.model

data class UiUser(
    val name: String,
    val image: String,
    /** An admin has a Mealie update waiting that they haven't dismissed; drives the nav badge. */
    val hasUpdate: Boolean = false,
)
