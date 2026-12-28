package dev.juanrincon.opensimmer.profile.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.CacheMetadataDao
import dev.juanrincon.opensimmer.mealplan.data.HouseholdPreferencesStore
import dev.juanrincon.opensimmer.mealplan.data.toDayOfWeek
import dev.juanrincon.opensimmer.profile.data.local.HouseholdDao
import dev.juanrincon.opensimmer.profile.data.local.HouseholdEntity
import dev.juanrincon.opensimmer.profile.data.remote.HouseholdNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.dto.HouseholdPreferencesFullDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.HouseholdSelfDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.RenameHouseholdDto
import dev.juanrincon.opensimmer.profile.domain.HouseholdDetails
import dev.juanrincon.opensimmer.profile.domain.HouseholdPreferences
import dev.juanrincon.opensimmer.profile.domain.HouseholdRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber

internal class DefaultHouseholdRepository(
    private val dao: HouseholdDao,
    private val cacheMetadataDao: CacheMetadataDao,
    private val client: HouseholdNetworkClient,
    private val weekStart: HouseholdPreferencesStore,
    private val freshness: Freshness,
) : HouseholdRepository {

    // One save at a time, so a failed one rolls back to what the server last accepted.
    private val saving = Mutex()

    override fun observe(): Flow<HouseholdDetails?> =
        combine(dao.observe(), cacheMetadataDao.observe(CacheKeys.HOUSEHOLD)) { entity, metadata ->
            entity?.toDomain(metadata?.lastSyncedAt)
        }

    override suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit> = either {
        val household = client.getSelf().bind()
        val entity = household.toEntity()
        dao.upsert(entity)
        weekStart.setFirstDayOfWeek(entity.firstDayOfWeek)
        freshness.markSynced(CacheKeys.HOUSEHOLD)
    }

    override suspend fun updatePreferences(
        change: (HouseholdPreferences) -> HouseholdPreferences,
    ): Either<DataError.NetworkError<Unit>, Unit> = saving.withLock {
        val saved = dao.get() ?: return DataError.NetworkError.Unknown.left()
        val next = saved.withPreferences(change(saved.toDomain(null).preferences))
        dao.upsert(next)
        client.updatePreferences(next.toPreferencesDto())
            .map { accepted ->
                val stored = next.withPreferencesDto(accepted)
                dao.upsert(stored)
                weekStart.setFirstDayOfWeek(stored.firstDayOfWeek)
            }
            .onLeft { dao.upsert(saved) }
    }

    override suspend fun rename(name: String): Either<DataError.NetworkError<Unit>, Unit> = saving.withLock {
        val saved = dao.get() ?: return DataError.NetworkError.Unknown.left()
        val trimmed = name.trim()
        client.rename(RenameHouseholdDto(id = saved.householdId, groupId = saved.groupId, name = trimmed))
            .map { dao.upsert(saved.copy(name = trimmed)) }
    }
}

private fun HouseholdSelfDto.toEntity(): HouseholdEntity {
    val prefs = preferences ?: HouseholdPreferencesFullDto()
    return HouseholdEntity(
        householdId = id,
        groupId = groupId,
        name = name,
        groupName = group,
        memberCount = users?.size ?: 0,
        privateHousehold = prefs.privateHousehold,
        showAnnouncements = prefs.showAnnouncements,
        lockRecipeEdits = prefs.lockRecipeEditsFromOtherHouseholds,
        firstDayOfWeek = prefs.firstDayOfWeek,
        recipePublic = prefs.recipePublic,
        recipeShowNutrition = prefs.recipeShowNutrition,
        recipeShowAssets = prefs.recipeShowAssets,
        recipeLandscapeView = prefs.recipeLandscapeView,
        recipeDisableComments = prefs.recipeDisableComments,
    )
}

private fun HouseholdEntity.toDomain(lastSyncedAt: kotlin.time.Instant?) = HouseholdDetails(
    id = householdId,
    name = name,
    groupName = groupName,
    memberCount = memberCount,
    preferences = HouseholdPreferences(
        privateHousehold = privateHousehold,
        lockRecipeEdits = lockRecipeEdits,
        firstDayOfWeek = firstDayOfWeek.toDayOfWeek(),
        recipePublic = recipePublic,
        recipeShowNutrition = recipeShowNutrition,
        recipeShowAssets = recipeShowAssets,
        recipeLandscapeView = recipeLandscapeView,
        recipeDisableComments = recipeDisableComments,
    ),
    lastSyncedAt = lastSyncedAt,
)

private fun HouseholdEntity.withPreferences(prefs: HouseholdPreferences) = copy(
    privateHousehold = prefs.privateHousehold,
    lockRecipeEdits = prefs.lockRecipeEdits,
    firstDayOfWeek = prefs.firstDayOfWeek.toMealieDay(),
    recipePublic = prefs.recipePublic,
    recipeShowNutrition = prefs.recipeShowNutrition,
    recipeShowAssets = prefs.recipeShowAssets,
    recipeLandscapeView = prefs.recipeLandscapeView,
    recipeDisableComments = prefs.recipeDisableComments,
)

private fun HouseholdEntity.withPreferencesDto(prefs: HouseholdPreferencesFullDto) = copy(
    privateHousehold = prefs.privateHousehold,
    showAnnouncements = prefs.showAnnouncements,
    lockRecipeEdits = prefs.lockRecipeEditsFromOtherHouseholds,
    firstDayOfWeek = prefs.firstDayOfWeek,
    recipePublic = prefs.recipePublic,
    recipeShowNutrition = prefs.recipeShowNutrition,
    recipeShowAssets = prefs.recipeShowAssets,
    recipeLandscapeView = prefs.recipeLandscapeView,
    recipeDisableComments = prefs.recipeDisableComments,
)

private fun HouseholdEntity.toPreferencesDto() = HouseholdPreferencesFullDto(
    privateHousehold = privateHousehold,
    showAnnouncements = showAnnouncements,
    lockRecipeEditsFromOtherHouseholds = lockRecipeEdits,
    firstDayOfWeek = firstDayOfWeek,
    recipePublic = recipePublic,
    recipeShowNutrition = recipeShowNutrition,
    recipeShowAssets = recipeShowAssets,
    recipeLandscapeView = recipeLandscapeView,
    recipeDisableComments = recipeDisableComments,
)

/** Mealie counts the week from Sunday = 0. */
internal fun DayOfWeek.toMealieDay(): Int = if (this == DayOfWeek.SUNDAY) 0 else isoDayNumber
