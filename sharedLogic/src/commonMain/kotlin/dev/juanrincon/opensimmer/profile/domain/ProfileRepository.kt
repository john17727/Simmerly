package dev.juanrincon.opensimmer.profile.domain

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.recipes.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

interface ProfileRepository {
    fun observeUser(): Flow<User?>

    /** Household stats and server info as last synced, or null before the first successful sync. */
    fun observeSnapshot(): Flow<ProfileSnapshot?>

    /** Pulls the user, household stats and server version from the server and caches them. */
    suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit>

    /** The signed-in user's own settings and API tokens, as last synced. */
    fun observeAccount(): Flow<AccountExtras?>

    /** Pulls just the signed-in user (details, preferences, tokens), for Edit profile. */
    suspend fun refreshAccount(): Either<DataError.NetworkError<Unit>, Unit>

    /** Saves the fields that aren't null; the rest stay as the server has them. */
    suspend fun saveDetails(fullName: String?, username: String?, email: String?): Either<AccountError, Unit>

    suspend fun setAdvanced(enabled: Boolean): Either<AccountError, Unit>

    suspend fun changePassword(current: String, new: String): Either<AccountError, Unit>

    suspend fun uploadPhoto(bytes: ByteArray, extension: String): Either<AccountError, Unit>

    /** Creates a token named [name] and returns its value, which Mealie never shows again. */
    suspend fun createToken(name: String): Either<AccountError, String>

    suspend fun deleteToken(id: Int): Either<AccountError, Unit>
}

data class ApiToken(val id: Int, val name: String, val createdAt: Instant?)

data class AccountExtras(
    /** Mealie's "Show advanced features" preference. */
    val advanced: Boolean,
    val tokens: List<ApiToken>,
    /** The server's single sign-on provider name; blank when unknown. */
    val ssoProvider: String,
)

sealed interface AccountError {
    /** Mealie answered 400: a username or email already in use, or a wrong current password. */
    data object Rejected : AccountError

    data class Network(val error: DataError.NetworkError<Unit>) : AccountError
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
