package dev.juanrincon.opensimmer.recipes.data.local.recent

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.ListRecipeWithTags
import kotlinx.coroutines.flow.Flow

@Dao
internal interface RecentlyViewedDao {
    @Upsert
    suspend fun upsert(entity: RecentlyViewedEntity)

    @Query("DELETE FROM recently_viewed WHERE recipeId = :recipeId")
    suspend fun deleteByRecipeId(recipeId: String)

    @Transaction
    @Query(
        """
        SELECT recipes.* FROM recipes
        INNER JOIN recently_viewed ON recipes.id = recently_viewed.recipeId
        ORDER BY recently_viewed.viewedAt DESC LIMIT 10
    """
    )
    fun observeWithRecipes(): Flow<List<ListRecipeWithTags>>
}
