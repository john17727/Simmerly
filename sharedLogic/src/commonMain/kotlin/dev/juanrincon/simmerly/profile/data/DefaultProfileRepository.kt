package dev.juanrincon.simmerly.profile.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.raise.either
import dev.juanrincon.simmerly.auth.domain.SessionDataStore
import dev.juanrincon.simmerly.core.data.CacheKeys
import dev.juanrincon.simmerly.core.data.Freshness
import dev.juanrincon.simmerly.core.data.local.CacheMetadataDao
import dev.juanrincon.simmerly.profile.data.local.ProfileSnapshotDao
import dev.juanrincon.simmerly.profile.data.local.ProfileSnapshotEntity
import dev.juanrincon.simmerly.profile.data.remote.ProfileNetworkClient
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.profile.domain.ProfileSnapshot
import dev.juanrincon.simmerly.profile.domain.ProfileStats
import dev.juanrincon.simmerly.initialload.data.remote.UserNetworkClient
import dev.juanrincon.simmerly.recipes.data.local.recipe.UserDao
import dev.juanrincon.simmerly.recipes.data.mappers.toDomain
import dev.juanrincon.simmerly.recipes.data.mappers.toEntity
import dev.juanrincon.simmerly.recipes.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class DefaultProfileRepository(
    private val userDao: UserDao,
    private val snapshotDao: ProfileSnapshotDao,
    private val cacheMetadataDao: CacheMetadataDao,
    private val sessionDataStore: SessionDataStore,
    private val userClient: UserNetworkClient,
    private val profileClient: ProfileNetworkClient,
    private val freshness: Freshness,
) : ProfileRepository {

    override fun observeUser(): Flow<User?> =
        sessionDataStore.observeServerAddress()
            .combine(userDao.observeSelf()) { host, entity ->
                entity?.toDomain(host)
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
        userDao.upsert(user.toEntity())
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
}

private fun String?.toHost(): String =
    this.orEmpty().substringAfter("://").substringBefore('/').trimEnd('/')
