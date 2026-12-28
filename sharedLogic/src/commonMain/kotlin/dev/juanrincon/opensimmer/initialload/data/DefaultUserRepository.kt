package dev.juanrincon.opensimmer.initialload.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.right
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.initialload.data.remote.UserNetworkClient
import dev.juanrincon.opensimmer.initialload.data.remote.dto.UserRatingSummaryDto
import dev.juanrincon.opensimmer.initialload.domain.UserRepository
import dev.juanrincon.opensimmer.profile.data.local.AccountDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.UserDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.UserRecipePreferenceDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserRecipePreferenceEntity
import dev.juanrincon.opensimmer.recipes.data.mappers.toEntity

internal class DefaultUserRepository(
    private val networkClient: UserNetworkClient,
    private val userDao: UserDao,
    private val preferenceDao: UserRecipePreferenceDao,
    private val accountDao: AccountDao,
    private val sessionDataStore: SessionDataStore,
) : UserRepository {

    override suspend fun loadSelf(): Either<DataError.NetworkError<Unit>, Unit> =
        networkClient.getSelf().map { dto ->
            userDao.upsert(dto.toEntity())
            // Marks this row as the signed-in user's; `users` also holds other people.
            accountDao.upsertKeepingProvider(dto.id, dto.advanced, dto.cacheKey)
            sessionDataStore.setUserId(dto.id)
        }

    override suspend fun currentUserId(): Either<DataError.NetworkError<Unit>, String> =
        sessionDataStore.getUserId()?.right()
            ?: networkClient.getSelf().map { dto ->
                sessionDataStore.setUserId(dto.id)
                dto.id
            }

    override suspend fun loadSelfRatings(): Either<DataError.NetworkError<Unit>, Unit> =
        networkClient.getSelfRatings().map { dto ->
            preferenceDao.upsertAll(dto.ratings.map { it.toPreferenceEntity() })
        }

    override suspend fun loadSelfFavorites(): Either<DataError.NetworkError<Unit>, Unit> =
        networkClient.getSelfFavorites().map { dto ->
            preferenceDao.upsertAll(dto.ratings.map { it.toPreferenceEntity() })
        }

    private fun UserRatingSummaryDto.toPreferenceEntity() = UserRecipePreferenceEntity(
        recipeId = recipeId,
        rating = rating,
        isFavorite = isFavorite,
    )
}
