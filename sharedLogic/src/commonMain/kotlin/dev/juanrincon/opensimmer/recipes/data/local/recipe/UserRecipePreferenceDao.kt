package dev.juanrincon.opensimmer.recipes.data.local.recipe

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserRecipePreferenceEntity
import kotlinx.coroutines.flow.Flow

@Dao
internal interface UserRecipePreferenceDao {
    @Upsert
    suspend fun upsertAll(preferences: List<UserRecipePreferenceEntity>)

    @Upsert
    suspend fun upsert(preference: UserRecipePreferenceEntity)

    @Query("SELECT * FROM user_recipe_preferences WHERE recipeId = :recipeId")
    suspend fun get(recipeId: String): UserRecipePreferenceEntity?

    @Query("SELECT * FROM user_recipe_preferences WHERE recipeId = :recipeId")
    fun observe(recipeId: String): Flow<UserRecipePreferenceEntity?>

    @Query("SELECT * FROM user_recipe_preferences")
    fun observeAll(): Flow<List<UserRecipePreferenceEntity>>

    @Query("DELETE FROM user_recipe_preferences WHERE recipeId NOT IN (:recipeIds)")
    suspend fun deleteAllExcept(recipeIds: List<String>)

    @Query("DELETE FROM user_recipe_preferences")
    suspend fun deleteAll()

    @Query("DELETE FROM user_recipe_preferences WHERE recipeId = :recipeId")
    suspend fun deleteByRecipeId(recipeId: String)

    @Query("SELECT * FROM user_recipe_preferences")
    suspend fun getAll(): List<UserRecipePreferenceEntity>
}
