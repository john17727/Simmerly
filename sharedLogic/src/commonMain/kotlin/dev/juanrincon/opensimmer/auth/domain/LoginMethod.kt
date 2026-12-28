package dev.juanrincon.opensimmer.auth.domain

/** How the current session was started. Sessions from before this was recorded have none. */
enum class LoginMethod {
    Password,
    Sso,

    /** A long-lived API token pasted at sign-in. It stays valid on the server after sign-out. */
    ApiToken,
}
