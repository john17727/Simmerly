package dev.juanrincon.opensimmer.recipes.data.local.recipe

import androidx.room3.Dao
import kotlinx.coroutines.flow.Flow
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.CategoryEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeCategoryCrossRef

@Dao
internal interface CategoryDao {
    @Upsert
    suspend fun upsertAll(categories: List<CategoryEntity>)

    @Upsert
    suspend fun upsert(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRefs(crossRefs: List<RecipeCategoryCrossRef>)

    @Query("DELETE FROM recipe_category_cross_ref WHERE recipe_id IN (:recipeIds)")
    suspend fun clearCrossRefsForRecipes(recipeIds: List<String>)

    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<CategoryEntity>>
}
