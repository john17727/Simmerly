package dev.juanrincon.opensimmer.auth.data

import kotlin.time.Clock

/**
 * When to trade a session token for a fresh one: half-way through its life, because Mealie only
 * refreshes a token that still works. Null for tokens with no known lifetime, such as API tokens.
 */
internal fun refreshAtFor(expiresInSeconds: Long?, now: Long = Clock.System.now().epochSeconds): Long? =
    expiresInSeconds?.takeIf { it > 0 }?.let { now + it / 2 }
