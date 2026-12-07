package dev.juanrincon.simmerly.auth.data

import dev.juanrincon.simmerly.auth.domain.OAuthRedirectReceiver

actual fun createOAuthRedirectReceiver(): OAuthRedirectReceiver = AppSchemeRedirectReceiver()
