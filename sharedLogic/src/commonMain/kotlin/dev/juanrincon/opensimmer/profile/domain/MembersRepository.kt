package dev.juanrincon.opensimmer.profile.domain

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** The people in the signed-in user's household, and what group managers and admins can change. */
interface MembersRepository {
    /** As last synced; empty before the first sync. */
    fun observe(): Flow<HouseholdMembers>

    /**
     * With [detailed] (the viewer can manage the group) each member's username, email and
     * permissions; otherwise only names, which is all Mealie shares with everyone else.
     */
    suspend fun refresh(detailed: Boolean): Either<DataError.NetworkError<Unit>, Unit>

    /** Shows the change at once; on failure the member goes back to what they had. */
    suspend fun setPermissions(memberId: String, permissions: UserPermissions): Either<DataError.NetworkError<Unit>, Unit>

    /** The households in the group, for moving someone (admins). */
    suspend fun households(): Either<DataError.NetworkError<Unit>, List<Household>>

    /** Admins only. Moves [memberId] into [household]; they leave this list. */
    suspend fun move(memberId: String, household: Household): Either<DataError.NetworkError<Unit>, Unit>

    /** Admins only. Deletes the account from Mealie entirely. */
    suspend fun delete(memberId: String): Either<DataError.NetworkError<Unit>, Unit>
}

data class HouseholdMembers(val members: List<HouseholdMember>, val lastSyncedAt: Instant?)

data class HouseholdMember(
    val id: String,
    val fullName: String,
    /** Blank when only the name is known. */
    val username: String,
    val email: String,
    val admin: Boolean,
    val permissions: UserPermissions,
    /** False when the viewer can't manage the group, so only the name is known. */
    val detailed: Boolean,
)
