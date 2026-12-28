package dev.juanrincon.opensimmer.recipes.data.local.recipe

import androidx.room3.Dao
import kotlinx.coroutines.flow.Flow
import androidx.room3.Query
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.TagEntity

@Dao
internal interface TagDao {
    @Upsert
    suspend fun upsertAll(tags: List<TagEntity>)

    @Upsert
    suspend fun upsert(tag: TagEntity)

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<TagEntity>>
}