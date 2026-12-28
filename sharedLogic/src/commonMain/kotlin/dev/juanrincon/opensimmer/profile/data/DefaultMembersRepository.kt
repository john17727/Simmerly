package dev.juanrincon.opensimmer.profile.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.CacheMetadataDao
import dev.juanrincon.opensimmer.profile.data.local.HouseholdMemberDao
import dev.juanrincon.opensimmer.profile.data.local.HouseholdMemberEntity
import dev.juanrincon.opensimmer.profile.data.remote.HouseholdNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.InviteNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.dto.SetPermissionsDto
import dev.juanrincon.opensimmer.profile.domain.Household
import dev.juanrincon.opensimmer.profile.domain.HouseholdMember
import dev.juanrincon.opensimmer.profile.domain.HouseholdMembers
import dev.juanrincon.opensimmer.profile.domain.MembersRepository
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal class DefaultMembersRepository(
    private val dao: HouseholdMemberDao,
    private val cacheMetadataDao: CacheMetadataDao,
    private val client: HouseholdNetworkClient,
    private val inviteClient: InviteNetworkClient,
    private val freshness: Freshness,
) : MembersRepository {

    override fun observe(): Flow<HouseholdMembers> =
        combine(dao.observe(), cacheMetadataDao.observe(CacheKeys.HOUSEHOLD_MEMBERS)) { rows, metadata ->
            HouseholdMembers(rows.map { it.toDomain() }, metadata?.lastSyncedAt)
        }

    override suspend fun refresh(detailed: Boolean): Either<DataError.NetworkError<Unit>, Unit> = either {
        val rows = if (detailed) {
            client.getMembers().bind().items.mapIndexed { index, member ->
                HouseholdMemberEntity(
                    id = member.id,
                    position = index,
                    fullName = member.fullName?.takeIf { it.isNotBlank() } ?: member.username.orEmpty(),
                    username = member.username.orEmpty(),
                    email = member.email,
                    admin = member.admin,
                    canInvite = member.canInvite,
                    canManage = member.canManage,
                    canManageHousehold = member.canManageHousehold,
                    canOrganize = member.canOrganize,
                    detailed = true,
                )
            }
        } else {
            client.getSelf().bind().users.orEmpty().mapIndexed { index, user ->
                HouseholdMemberEntity(
                    id = user.id,
                    position = index,
                    fullName = user.fullName,
                    username = "",
                    email = "",
                    admin = false,
                    canInvite = false,
                    canManage = false,
                    canManageHousehold = false,
                    canOrganize = false,
                    detailed = false,
                )
            }
        }
        dao.replaceAll(rows)
        freshness.markSynced(CacheKeys.HOUSEHOLD_MEMBERS)
    }

    override suspend fun setPermissions(
        memberId: String,
        permissions: UserPermissions,
    ): Either<DataError.NetworkError<Unit>, Unit> {
        val saved = dao.get(memberId) ?: return DataError.NetworkError.Unknown.left()
        dao.upsert(
            saved.copy(
                canInvite = permissions.canInvite,
                canManage = permissions.canManage,
                canManageHousehold = permissions.canManageHousehold,
                canOrganize = permissions.canOrganize,
            )
        )
        return client.setPermissions(
            SetPermissionsDto(
                userId = memberId,
                canManageHousehold = permissions.canManageHousehold,
                canManage = permissions.canManage,
                canInvite = permissions.canInvite,
                canOrganize = permissions.canOrganize,
            )
        ).onLeft { dao.upsert(saved) }
    }

    override suspend fun households(): Either<DataError.NetworkError<Unit>, List<Household>> =
        inviteClient.getHouseholds().map { page -> page.items.map { Household(it.id, it.name) } }

    override suspend fun move(memberId: String, household: Household): Either<DataError.NetworkError<Unit>, Unit> =
        either {
            val user = client.getUserRaw(memberId).bind()
            // Mealie looks the household up by name; householdId is required by the body, so it
            // is set to match. The old slug stays (it's required too, and ignored).
            val moved = JsonObject(
                user + mapOf("household" to JsonPrimitive(household.name), "householdId" to JsonPrimitive(household.id))
            )
            client.updateUserRaw(memberId, moved).bind()
            dao.delete(memberId)
        }

    override suspend fun delete(memberId: String): Either<DataError.NetworkError<Unit>, Unit> =
        client.deleteUser(memberId).map { dao.delete(memberId) }
}

private fun HouseholdMemberEntity.toDomain() = HouseholdMember(
    id = id,
    fullName = fullName,
    username = username,
    email = email,
    admin = admin,
    permissions = UserPermissions(
        canInvite = canInvite,
        canManage = canManage,
        canManageHousehold = canManageHousehold,
        canOrganize = canOrganize,
    ),
    detailed = detailed,
)
