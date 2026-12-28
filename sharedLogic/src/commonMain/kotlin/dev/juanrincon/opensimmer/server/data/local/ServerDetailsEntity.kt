package dev.juanrincon.opensimmer.server.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * The server's details as last fetched, so Server details opens offline. A single row (id 0),
 * wiped with the rest of the database on sign-out. Only ever shown, never queried, so it's one
 * JSON column rather than a column per field.
 */
@Entity(tableName = "server_details")
internal data class ServerDetailsEntity(
    @PrimaryKey val id: Int = 0,
    /** [dev.juanrincon.opensimmer.server.domain.ServerDetails] as JSON. */
    @ColumnInfo(name = "details_json") val detailsJson: String,
    @ColumnInfo(name = "synced_at") val syncedAt: Long,
)

@Dao
internal interface ServerDetailsDao {
    @Upsert
    suspend fun upsert(details: ServerDetailsEntity)

    @Query("SELECT * FROM server_details WHERE id = 0")
    fun observe(): Flow<ServerDetailsEntity?>

    @Query("SELECT * FROM server_details WHERE id = 0")
    suspend fun get(): ServerDetailsEntity?
}
