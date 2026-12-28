package dev.juanrincon.opensimmer.profile.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * The household's members as last synced, for Members offline. Kept apart from `users`, which
 * also holds the signed-in user's own row and comment authors.
 */
@Entity(tableName = "household_members")
internal data class HouseholdMemberEntity(
    @PrimaryKey val id: String,
    val position: Int,
    @ColumnInfo(name = "full_name") val fullName: String,
    val username: String,
    val email: String,
    val admin: Boolean,
    @ColumnInfo(name = "can_invite") val canInvite: Boolean,
    @ColumnInfo(name = "can_manage") val canManage: Boolean,
    @ColumnInfo(name = "can_manage_household") val canManageHousehold: Boolean,
    @ColumnInfo(name = "can_organize") val canOrganize: Boolean,
    /** False when only the name is known (the viewer can't manage the group). */
    val detailed: Boolean,
)

@Dao
internal interface HouseholdMemberDao {
    @Query("SELECT * FROM household_members ORDER BY position")
    fun observe(): Flow<List<HouseholdMemberEntity>>

    @Query("SELECT * FROM household_members WHERE id = :id")
    suspend fun get(id: String): HouseholdMemberEntity?

    @Upsert
    suspend fun upsert(member: HouseholdMemberEntity)

    @Query("DELETE FROM household_members WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM household_members")
    suspend fun clear()

    @Upsert
    suspend fun upsertAll(members: List<HouseholdMemberEntity>)

    @Transaction
    suspend fun replaceAll(members: List<HouseholdMemberEntity>) {
        clear()
        upsertAll(members)
    }
}
