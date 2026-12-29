package dev.juanrincon.opensimmer.core.data.remote

/**
 * Whether the HTTP clients write their traffic to the device's log. Each platform module turns it on
 * for debug builds only: the log would otherwise hold people's tokens, passwords and recipes.
 */
internal class HttpLogging(val enabled: Boolean)
