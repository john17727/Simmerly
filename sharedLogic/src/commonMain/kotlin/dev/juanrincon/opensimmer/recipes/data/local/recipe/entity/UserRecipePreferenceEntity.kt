package dev.juanrincon.opensimmer.recipes.data.local.recipe.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "user_recipe_preferences")
internal data class UserRecipePreferenceEntity(
    @PrimaryKey val recipeId: String,
    val rating: Double?,
    val isFavorite: Boolean,
)
