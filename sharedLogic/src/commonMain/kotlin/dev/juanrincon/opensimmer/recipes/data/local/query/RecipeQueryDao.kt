package dev.juanrincon.opensimmer.recipes.data.local.query

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.FilterableRecipe
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

@Dao
internal interface RecipeQueryDao {

    @Transaction
    @Query(
        "SELECT recipes.* FROM recipe_query_results " +
            "JOIN recipes ON recipes.id = recipe_query_results.recipe_id " +
            "WHERE recipe_query_results.query_key = :key " +
            "ORDER BY recipe_query_results.position LIMIT :limit OFFSET :offset"
    )
    suspend fun getPage(key: String, offset: Int, limit: Int): List<FilterableRecipe>

    @Query("SELECT COUNT(*) FROM recipe_query_results WHERE query_key = :key")
    suspend fun countResults(key: String): Int

    @Query("SELECT * FROM recipe_query_meta WHERE query_key = :key")
    suspend fun getMeta(key: String): RecipeQueryMetaEntity?

    @Query("SELECT * FROM recipe_query_meta WHERE query_key = :key")
    fun observeMeta(key: String): Flow<RecipeQueryMetaEntity?>

    @Upsert
    suspend fun upsertMeta(meta: RecipeQueryMetaEntity)

    @Query("UPDATE recipe_query_meta SET last_used_at = :at WHERE query_key = :key")
    suspend fun touch(key: String, at: Instant)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResults(results: List<RecipeQueryResultEntity>)

    @Query("DELETE FROM recipe_query_results WHERE query_key = :key")
    suspend fun clearResults(key: String)

    /** Every recipe a cached query still lists, so the plain list's refresh keeps them. */
    @Query("SELECT DISTINCT recipe_id FROM recipe_query_results")
    suspend fun referencedRecipeIds(): List<String>

    /** Keys beyond the [keep] most recently used, oldest first. */
    @Query("SELECT query_key FROM recipe_query_meta ORDER BY last_used_at DESC LIMIT -1 OFFSET :keep")
    suspend fun keysBeyond(keep: Int): List<String>

    @Query("DELETE FROM recipe_query_meta WHERE query_key IN (:keys)")
    suspend fun deleteMeta(keys: List<String>)

    @Query("DELETE FROM recipe_query_results WHERE query_key IN (:keys)")
    suspend fun deleteResults(keys: List<String>)
}
