package dev.juanrincon.opensimmer.recipes.imports.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert

/**
 * A link import that has to outlive the app: waiting for a connection, running on the server, or
 * failed and not seen yet. Photos, text and files aren't kept.
 */
@Entity(tableName = "recipe_imports")
internal data class RecipeImportEntity(
    @PrimaryKey val id: String,
    /** A [StoredImportStatus] name. */
    val status: String,
    /** One per line; more than one only with a [reportId]. */
    val links: String,
    @ColumnInfo(name = "include_tags") val includeTags: Boolean,
    @ColumnInfo(name = "include_categories") val includeCategories: Boolean,
    /** The server's report, for a list of links. */
    @ColumnInfo(name = "report_id") val reportId: String?,
    /** An error code, with the server's text after a colon when there was one. */
    val error: String?,
    /** By this device's clock, for giving up. */
    @ColumnInfo(name = "started_at") val startedAt: Long,
    /** By the server's clock, for telling its recipes from older ones. */
    @ColumnInfo(name = "server_started_at") val serverStartedAt: Long?,
)

internal enum class StoredImportStatus { Waiting, Running, Failed }

@Dao
internal interface RecipeImportDao {
    @Query("SELECT * FROM recipe_imports ORDER BY started_at DESC")
    suspend fun getAll(): List<RecipeImportEntity>

    @Upsert
    suspend fun upsert(entity: RecipeImportEntity)

    @Query("DELETE FROM recipe_imports WHERE id = :id")
    suspend fun delete(id: String)
}
