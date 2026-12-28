package dev.juanrincon.opensimmer.recipes.data.local.recipe

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UnitEntity

@Dao
internal interface UnitDao {

    @Upsert
    suspend fun upsertAll(units: List<UnitEntity>)

    @Upsert
    suspend fun upsert(unit: UnitEntity)

    @Query("SELECT * FROM units ORDER BY name")
    suspend fun getAll(): List<UnitEntity>
}