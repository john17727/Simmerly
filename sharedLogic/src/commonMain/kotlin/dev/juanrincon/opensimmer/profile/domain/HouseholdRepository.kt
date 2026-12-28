package dev.juanrincon.opensimmer.profile.domain

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.DayOfWeek
import kotlin.time.Instant

/** The signed-in user's household and the preferences everyone in it shares. */
interface HouseholdRepository {
    /** As last synced, or null before the first successful sync. */
    fun observe(): Flow<HouseholdDetails?>

    suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit>

    /**
     * Shows [change] at once and saves it; on failure the cached preferences go back to what they
     * were. Needs "Manage household".
     */
    suspend fun updatePreferences(
        change: (HouseholdPreferences) -> HouseholdPreferences,
    ): Either<DataError.NetworkError<Unit>, Unit>

    /** Admins only. */
    suspend fun rename(name: String): Either<DataError.NetworkError<Unit>, Unit>
}

data class HouseholdDetails(
    val id: String,
    val name: String,
    val groupName: String,
    val memberCount: Int,
    val preferences: HouseholdPreferences,
    val lastSyncedAt: Instant?,
)

data class HouseholdPreferences(
    val privateHousehold: Boolean = true,
    val lockRecipeEdits: Boolean = true,
    val firstDayOfWeek: DayOfWeek = DayOfWeek.SUNDAY,
    val recipePublic: Boolean = true,
    val recipeShowNutrition: Boolean = false,
    val recipeShowAssets: Boolean = false,
    val recipeLandscapeView: Boolean = false,
    val recipeDisableComments: Boolean = false,
)
