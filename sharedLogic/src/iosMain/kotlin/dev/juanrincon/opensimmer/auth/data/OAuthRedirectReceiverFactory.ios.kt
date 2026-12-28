package dev.juanrincon.opensimmer.auth.data

import dev.juanrincon.opensimmer.auth.domain.OAuthRedirectReceiver

internal actual fun createOAuthRedirectReceiver(): OAuthRedirectReceiver = AppSchemeRedirectReceiver()
