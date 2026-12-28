package dev.juanrincon.opensimmer.recipes.data.local.recipe

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.NoteEntity

@Dao
internal interface NoteDao {

    @Upsert
    suspend fun upsertAll(notes: List<NoteEntity>)

    @Upsert
    suspend fun upsert(note: NoteEntity)

    @Query("Delete FROM notes WHERE recipe_id = :recipeId")
    suspend fun deleteByRecipeId(recipeId: String)

}