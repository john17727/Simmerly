package dev.juanrincon.opensimmer.auth.domain

sealed interface SsoError {
    /** The callback doesn't belong to a sign-in this app is waiting for; nothing changed. */
    data object Ignored : SsoError

    /** The provider or Mealie refused the sign-in, or the server couldn't be reached. */
    data object Failed : SsoError
}
