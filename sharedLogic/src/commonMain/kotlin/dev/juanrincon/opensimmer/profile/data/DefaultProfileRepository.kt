package dev.juanrincon.opensimmer.profile.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.withError
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.CacheMetadataDao
import dev.juanrincon.opensimmer.initialload.data.remote.UserNetworkClient
import dev.juanrincon.opensimmer.profile.data.local.AccountDao
import dev.juanrincon.opensimmer.profile.data.local.AccountEntity
import dev.juanrincon.opensimmer.profile.data.local.ApiTokenEntity
import dev.juanrincon.opensimmer.profile.data.local.ProfileSnapshotDao
import dev.juanrincon.opensimmer.profile.data.local.ProfileSnapshotEntity
import dev.juanrincon.opensimmer.profile.data.remote.AccountNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.ProfileNetworkClient
import dev.juanrincon.opensimmer.profile.domain.AccountError
import dev.juanrincon.opensimmer.profile.domain.AccountExtras
import dev.juanrincon.opensimmer.profile.domain.ApiToken
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.profile.domain.ProfileSnapshot
import dev.juanrincon.opensimmer.profile.domain.ProfileStats
import dev.juanrincon.opensimmer.recipes.data.local.recipe.UserDao
import dev.juanrincon.opensimmer.recipes.data.mappers.toDomain
import dev.juanrincon.opensimmer.recipes.data.mappers.toEntity
import dev.juanrincon.opensimmer.recipes.data.remote.dto.ApiTokenDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.UserDto
import dev.juanrincon.opensimmer.recipes.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Instant

internal class DefaultProfileRepository(
    private val userDao: UserDao,
    private val snapshotDao: ProfileSnapshotDao,
    private val accountDao: AccountDao,
    private val cacheMetadataDao: CacheMetadataDao,
    private val sessionDataStore: SessionDataStore,
    private val userClient: UserNetworkClient,
    private val profileClient: ProfileNetworkClient,
    private val accountClient: AccountNetworkClient,
    private val freshness: Freshness,
) : ProfileRepository {

    override fun observeUser(): Flow<User?> =
        combine(
            sessionDataStore.observeServerAddress(),
            userDao.observeSelf(),
            accountDao.observe(),
        ) { host, entity, account ->
            entity?.toDomain(host, cacheKey = account?.cacheKey?.takeIf { account.userId == entity.id })
        }

    override fun observeSnapshot(): Flow<ProfileSnapshot?> =
        combine(
            snapshotDao.observe(),
            cacheMetadataDao.observe(CacheKeys.PROFILE),
            sessionDataStore.observeServerAddress(),
        ) { snapshot, metadata, address ->
            snapshot?.let {
                ProfileSnapshot(
                    stats = ProfileStats(it.recipes, it.categories, it.tags, it.tools),
                    serverAddress = address.orEmpty().trimEnd('/'),
                    serverHost = address.toHost(),
                    serverVersion = it.serverVersion,
                    latestVersion = it.latestVersion,
                    lastSyncedAt = metadata?.lastSyncedAt,
                )
            }
        }

    override fun observeAccount(): Flow<AccountExtras?> =
        combine(accountDao.observe(), accountDao.observeTokens()) { account, tokens ->
            account?.let {
                AccountExtras(
                    advanced = it.advanced,
                    tokens = tokens.map { token -> ApiToken(token.id, token.name, token.createdAt) },
                    ssoProvider = it.ssoProvider,
                )
            }
        }

    override suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit> = either {
        val user = userClient.getSelf().bind()
        val stats = profileClient.getStatistics().bind()
        val about = profileClient.getAppInfo().bind()
        // Admin-only; a failure just means no "update available" hint.
        val latest = if (user.admin) {
            profileClient.getAdminAbout().getOrNull()?.versionLatest
        } else {
            null
        }
        saveSelf(user, ssoProvider = about.oidcProviderName)
        snapshotDao.upsert(
            ProfileSnapshotEntity(
                recipes = stats.totalRecipes,
                categories = stats.totalCategories,
                tags = stats.totalTags,
                tools = stats.totalTools,
                serverVersion = about.version,
                latestVersion = latest,
            )
        )
        freshness.markSynced(CacheKeys.PROFILE)
    }

    override suspend fun refreshAccount(): Either<DataError.NetworkError<Unit>, Unit> = either {
        val user = userClient.getSelf().bind()
        // The provider name rarely changes; keep the cached one if the about call fails.
        val provider = profileClient.getAppInfo().getOrNull()?.oidcProviderName
            ?: accountDao.observe().first()?.ssoProvider.orEmpty()
        saveSelf(user, ssoProvider = provider)
    }

    override suspend fun saveDetails(fullName: String?, username: String?, email: String?): Either<AccountError, Unit> =
        updateSelf(
            *listOfNotNull(
                fullName?.let { "fullName" to JsonPrimitive(it.trim()) },
                username?.let { "username" to JsonPrimitive(it.trim()) },
                email?.let { "email" to JsonPrimitive(it.trim()) },
            ).toTypedArray()
        )

    override suspend fun setAdvanced(enabled: Boolean): Either<AccountError, Unit> {
        // Shown at once; put back by the re-sync below if the server says no.
        accountDao.setAdvanced(enabled)
        return updateSelf("advanced" to JsonPrimitive(enabled)).onLeft { syncSelf() }
    }

    override suspend fun changePassword(current: String, new: String): Either<AccountError, Unit> =
        accountClient.changePassword(current, new).mapLeft { it.toAccountError() }

    override suspend fun uploadPhoto(bytes: ByteArray, extension: String): Either<AccountError, Unit> = either {
        val id = selfId()
        withError({ it.toAccountError() }) {
            accountClient.uploadPhoto(id, bytes, extension).bind()
        }
        // Picks up the new cache key, which changes the photo URL everywhere it's shown.
        syncSelf()
    }

    override suspend fun createToken(name: String): Either<AccountError, String> = either {
        val created = withError({ it.toAccountError() }) {
            accountClient.createToken(name.trim()).bind()
        }
        syncSelf()
        created.token
    }

    override suspend fun deleteToken(id: Int): Either<AccountError, Unit> = either {
        withError({ it.toAccountError() }) { accountClient.deleteToken(id).bind() }
        accountDao.deleteToken(id)
    }

    /**
     * Mealie's user update replaces every field, permissions included, so the current user is
     * fetched as-is and sent back with only [changes] applied.
     */
    private suspend fun updateSelf(vararg changes: Pair<String, JsonPrimitive>): Either<AccountError, Unit> = either {
        withError({ it.toAccountError() }) {
            val current = accountClient.getSelfRaw().bind()
            val id = (current["id"] as? JsonPrimitive)?.content.orEmpty()
            accountClient.updateUser(id, JsonObject(current + changes)).bind()
        }
        syncSelf()
    }

    /** Refreshes the cached user after a change; the change itself already succeeded. */
    private suspend fun syncSelf() {
        userClient.getSelf().onRight { user ->
            saveSelf(user, ssoProvider = accountDao.observe().first()?.ssoProvider.orEmpty())
        }
    }

    private suspend fun selfId(): String =
        accountDao.observe().first()?.userId ?: userDao.observeSelf().first()?.id.orEmpty()

    private suspend fun saveSelf(user: UserDto, ssoProvider: String) {
        userDao.upsert(user.toEntity())
        accountDao.upsert(
            AccountEntity(
                userId = user.id,
                advanced = user.advanced,
                cacheKey = user.cacheKey,
                ssoProvider = ssoProvider,
            )
        )
        user.tokens?.let { tokens -> accountDao.replaceTokens(tokens.map { it.toEntity() }) }
    }
}

private fun DataError.NetworkError<Unit>.toAccountError(): AccountError = when (this) {
    is DataError.NetworkError.BadRequest -> AccountError.Rejected
    else -> AccountError.Network(this)
}

private fun ApiTokenDto.toEntity() = ApiTokenEntity(id = id, name = name, createdAt = createdAt?.toInstantOrNull())

/** Mealie writes token dates without a zone ("2026-10-03T12:00:00.123456"); those are UTC. */
internal fun String.toInstantOrNull(): Instant? =
    runCatching { Instant.parse(this) }.getOrNull()
        ?: runCatching { LocalDateTime.parse(this).toInstant(TimeZone.UTC) }.getOrNull()

private fun String?.toHost(): String =
    this.orEmpty().substringAfter("://").substringBefore('/').trimEnd('/')
