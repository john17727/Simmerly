package dev.juanrincon.opensimmer.cookbooks.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * A cookbook as last synced: every cookbook in the group, the user's own household's and others'.
 * [queryFilterJson] is Mealie's parsed filter, kept so it can be read back into the Filters sheet.
 */
@Entity(tableName = "cookbooks")
internal data class CookbookEntity(
    @PrimaryKey val id: String,
    val slug: String,
    val name: String,
    val description: String,
    @ColumnInfo(name = "query_filter_string") val queryFilterString: String,
    @ColumnInfo(name = "query_filter_json") val queryFilterJson: String,
    val public: Boolean,
    val position: Int,
    @ColumnInfo(name = "group_id") val groupId: String,
    @ColumnInfo(name = "household_id") val householdId: String,
    @ColumnInfo(name = "household_name") val householdName: String,
    /** Whether it belongs to the signed-in user's household, the only ones they can change. */
    @ColumnInfo(name = "is_mine") val isMine: Boolean,
    /** How many recipes it holds, from its cover request; null until that has loaded. */
    val total: Int?,
    /** Up to four recipe ids for the cover mosaic, comma separated. */
    @ColumnInfo(name = "cover_recipe_ids") val coverRecipeIds: String,
    /** Saved from this device and not opened yet: shows a New tag. */
    @ColumnInfo(name = "is_new") val isNew: Boolean,
    /** Deleted, waiting out the Undo snackbar before the server is told. Hidden everywhere. */
    @ColumnInfo(name = "pending_delete") val pendingDelete: Boolean,
)

@Dao
internal interface CookbookDao {
    /** The user's household first, in its order; other households after, by name. */
    @Query(
        "SELECT * FROM cookbooks WHERE pending_delete = 0 " +
            "ORDER BY is_mine DESC, CASE WHEN is_mine = 1 THEN position END, household_name, name"
    )
    fun observeAll(): Flow<List<CookbookEntity>>

    @Query("SELECT * FROM cookbooks WHERE id = :id AND pending_delete = 0")
    fun observe(id: String): Flow<CookbookEntity?>

    @Query("SELECT * FROM cookbooks WHERE id = :id")
    suspend fun get(id: String): CookbookEntity?

    @Query("SELECT * FROM cookbooks")
    suspend fun getAll(): List<CookbookEntity>

    @Upsert
    suspend fun upsertAll(cookbooks: List<CookbookEntity>)

    @Upsert
    suspend fun upsert(cookbook: CookbookEntity)

    @Query("DELETE FROM cookbooks WHERE id NOT IN (:keepIds)")
    suspend fun deleteAllExcept(keepIds: List<String>)

    @Query("DELETE FROM cookbooks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE cookbooks SET pending_delete = :pending WHERE id = :id")
    suspend fun setPendingDelete(id: String, pending: Boolean)

    @Query("UPDATE cookbooks SET is_new = 0 WHERE id = :id")
    suspend fun markSeen(id: String)

    @Query("UPDATE cookbooks SET position = :position WHERE id = :id")
    suspend fun setPosition(id: String, position: Int)

    @Query("UPDATE cookbooks SET total = :total, cover_recipe_ids = :coverIds WHERE id = :id")
    suspend fun setCover(id: String, total: Int, coverIds: String)
}
