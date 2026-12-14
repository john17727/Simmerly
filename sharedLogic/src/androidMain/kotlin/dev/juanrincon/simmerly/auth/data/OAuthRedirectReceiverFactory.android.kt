package dev.juanrincon.simmerly.auth.data

import dev.juanrincon.simmerly.auth.domain.OAuthRedirectReceiver

internal actual fun createOAuthRedirectReceiver(): OAuthRedirectReceiver = AppSchemeRedirectReceiver()
