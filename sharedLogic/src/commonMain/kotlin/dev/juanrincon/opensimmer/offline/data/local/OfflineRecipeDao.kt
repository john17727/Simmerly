package dev.juanrincon.opensimmer.offline.data.local

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface OfflineRecipeDao {
    /** Every offline row, largest first, with the recipe's name when its row is cached. */
    @Query(
        """
        SELECT o.recipe_id, o.status, o.text_bytes, o.photo_bytes, o.failure, r.name, r.image
        FROM offline_recipes o LEFT JOIN recipes r ON r.id = o.recipe_id
        ORDER BY (o.text_bytes + o.photo_bytes) DESC, r.name
        """
    )
    fun observeRows(): Flow<List<OfflineRecipeRow>>

    @Query("SELECT * FROM offline_recipes")
    suspend fun getAll(): List<OfflineRecipeEntity>

    @Query("SELECT recipe_id FROM offline_recipes")
    suspend fun ids(): List<String>

    @Upsert
    suspend fun upsert(entity: OfflineRecipeEntity)

    @Query("DELETE FROM offline_recipes WHERE recipe_id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("DELETE FROM offline_recipes")
    suspend fun deleteAll()

    @Query("SELECT recipe_id FROM offline_exclusions")
    suspend fun exclusions(): List<String>

    @Upsert
    suspend fun exclude(entity: OfflineExclusionEntity)

    @Query("DELETE FROM offline_exclusions WHERE recipe_id = :id")
    suspend fun include(id: String)

    /** Recipes opened since [sinceMillis]; they outlive a list refresh. */
    @Query("SELECT recipeId FROM recently_viewed WHERE viewedAt >= :sinceMillis")
    suspend fun openedSince(sinceMillis: Long): List<String>
}
