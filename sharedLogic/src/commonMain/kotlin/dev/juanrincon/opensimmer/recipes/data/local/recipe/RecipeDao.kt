package dev.juanrincon.opensimmer.recipes.data.local.recipe

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.RecipeEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.FilterableRecipe
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.ListRecipeWithTags
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.RecipeDetailWithRelations
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

@Dao
internal interface RecipeDao {

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY created_at DESC")
    fun observeRecipeList(): Flow<List<ListRecipeWithTags>>

    /** Every cached recipe with what the Filters sheet tests, for filtering on this device. */
    @Transaction
    @Query("SELECT * FROM recipes")
    suspend fun getFilterableRecipes(): List<FilterableRecipe>

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
    suspend fun getRecipePage(offset: Int, limit: Int): List<ListRecipeWithTags>

    /**
     * Observes a single recipe with all its relations (tags, ingredients, etc.).
     * The @Transaction annotation is crucial to ensure atomic reads across multiple tables.
     * Returns a Flow to make the UI reactive to any database changes.
     */
    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    fun observeRecipeDetail(id: String): Flow<RecipeDetailWithRelations?>

    @Query("SELECT COUNT(*) FROM recipes WHERE id = :id")
    suspend fun existsById(id: String): Int

    /** The real Mealie slug for a recipe id — needed because the rating and last-made endpoints
     * are unverified on whether they accept an id in place of a slug (only `GET /api/recipes/{slug}`
     * documents accepting either), so writes resolve the real slug rather than gamble. */
    @Query("SELECT slug FROM recipes WHERE id = :id")
    suspend fun getSlug(id: String): String?

    @Query("SELECT last_made FROM recipes WHERE id = :id")
    suspend fun getLastMade(id: String): Instant?

    @Query("SELECT image FROM recipes WHERE id = :id")
    suspend fun getImageKey(id: String): String?

    /** Cached recipes whose source address contains [hostAndPath], for spotting a repeated import. */
    @Query(
        "SELECT id, name, image, original_url AS originalUrl, created_at AS createdAt FROM recipes " +
            "WHERE instr(lower(original_url), lower(:hostAndPath)) > 0"
    )
    suspend fun getFromAddress(hostAndPath: String): List<RecipeSource>

    @Query("SELECT id, image FROM recipes")
    fun observeImageKeyRows(): Flow<List<RecipeImageKey>>

    @Upsert
    suspend fun upsert(recipe: RecipeEntity)

    /**
     * Inserts or updates a list of recipes.
     * This is the primary function for saving data fetched from the network.
     */
    @Upsert
    suspend fun upsertAll(recipes: List<RecipeEntity>)

    /**
     * Deletes a specific recipe.
     */
    @Delete
    suspend fun delete(recipe: RecipeEntity)

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun deleteById(id: String)

    /**
     * Deletes every recipe whose id is not in [keepIds]. Used by a list refresh, inside the same
     * transaction that upserts the fresh page, so the table never passes through an empty state.
     */
    @Query("DELETE FROM recipes WHERE id NOT IN (:keepIds)")
    suspend fun deleteAllExcept(keepIds: List<String>)
}

/** Where a cached recipe came from. */
internal data class RecipeSource(
    val id: String,
    val name: String,
    val image: String,
    val originalUrl: String,
    val createdAt: Instant,
)

/** A cached recipe's `image` field, which changes with every new photo. */
internal data class RecipeImageKey(val id: String, val image: String)

/**
 * The image key of every cached recipe by id, for features that store only a recipe's id: a photo
 * changed anywhere then shows everywhere.
 */
internal fun RecipeDao.observeImageKeys(): Flow<Map<String, String>> =
    observeImageKeyRows().distinctUntilChanged().map { rows -> rows.associate { it.id to it.image } }
