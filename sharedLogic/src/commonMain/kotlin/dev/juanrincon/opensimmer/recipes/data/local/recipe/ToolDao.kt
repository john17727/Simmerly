package dev.juanrincon.opensimmer.recipes.data.local.recipe

import androidx.room3.Dao
import kotlinx.coroutines.flow.Flow
import androidx.room3.Query
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.ToolEntity

@Dao
internal interface ToolDao {
    @Upsert
    suspend fun upsertAll(tools: List<ToolEntity>)

    @Upsert
    suspend fun upsert(tool: ToolEntity)

    @Query("SELECT * FROM tools ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ToolEntity>>
}