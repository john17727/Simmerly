package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.runtime.Composable

@Composable
actual fun rememberLocalNetworkAccess(): LocalNetworkAccess = AlwaysAllowed

private object AlwaysAllowed : LocalNetworkAccess {
    override suspend fun isBlockedFor(address: String) = false
    override suspend fun request() = true
    override suspend fun requestOrOpenSettings() = Unit
}
