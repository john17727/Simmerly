package dev.juanrincon.opensimmer.offline.domain

/** Recipes saved on this device for offline use, as sign-out and Switch server describe them. */
data class OfflineFootprint(val count: Int, val bytes: Long)

/** What signing out (or switching servers) would delete from this device. */
fun interface OfflineUsage {
    suspend fun footprint(): OfflineFootprint
}
