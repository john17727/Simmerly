package dev.juanrincon.opensimmer.recipes.data.local.recipe

import androidx.room3.Dao
import androidx.room3.Upsert
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.FoodEntity

@Dao
internal interface FoodDao {

    @Upsert
    suspend fun upsertAll(foods: List<FoodEntity>)

    @Upsert
    suspend fun upsert(food: FoodEntity)

}