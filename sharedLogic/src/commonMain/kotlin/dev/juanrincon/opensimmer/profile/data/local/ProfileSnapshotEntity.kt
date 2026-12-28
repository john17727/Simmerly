package dev.juanrincon.opensimmer.profile.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * The household stats and server version last seen by the Profile screen, kept so the screen can
 * be shown offline. A single row (id 0); wiped with the rest of the database on sign-out.
 */
@Entity(tableName = "profile_snapshot")
internal data class ProfileSnapshotEntity(
    @PrimaryKey val id: Int = 0,
    val recipes: Int,
    val categories: Int,
    val tags: Int,
    val tools: Int,
    @ColumnInfo(name = "server_version") val serverVersion: String,
    // Only admins can read the latest version; null for everyone else.
    @ColumnInfo(name = "latest_version") val latestVersion: String?,
)

@Dao
internal interface ProfileSnapshotDao {
    @Upsert
    suspend fun upsert(snapshot: ProfileSnapshotEntity)

    @Query("SELECT * FROM profile_snapshot WHERE id = 0")
    fun observe(): Flow<ProfileSnapshotEntity?>
}
