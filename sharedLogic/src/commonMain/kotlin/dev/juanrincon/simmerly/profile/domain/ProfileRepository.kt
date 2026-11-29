package dev.juanrincon.simmerly.profile.domain

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.simmerly.recipes.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

interface ProfileRepository {
    fun observeUser(): Flow<User?>

    /** Household stats and server info as last synced, or null before the first successful sync. */
    fun observeSnapshot(): Flow<ProfileSnapshot?>

    /** Pulls the user, household stats and server version from the server and caches them. */
    suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit>
}

data class ProfileStats(val recipes: Int, val categories: Int, val tags: Int, val tools: Int)

data class ProfileSnapshot(
    val stats: ProfileStats,
    /** The address as signed in with, e.g. `https://mealie.home.lan`. */
    val serverAddress: String,
    /** Host only, e.g. `mealie.home.lan`. */
    val serverHost: String,
    val serverVersion: String,
    /** Only known for admins (the endpoint is admin-only); null otherwise. */
    val latestVersion: String?,
    val lastSyncedAt: Instant?,
) {
    val updateAvailable: Boolean
        get() = latestVersion != null && latestVersion.trimStart('v') != serverVersion.trimStart('v')
}
