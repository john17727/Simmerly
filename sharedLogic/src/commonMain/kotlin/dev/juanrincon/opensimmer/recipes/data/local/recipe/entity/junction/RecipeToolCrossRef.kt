package dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.RecipeEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.ToolEntity

@Entity(
    tableName = "recipe_tool_cross_ref",
    primaryKeys = ["recipe_id", "tool_id"],
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipe_id"],
            onDelete = ForeignKey.CASCADE // If a recipe is deleted, delete its links
        ),
        ForeignKey(
            entity = ToolEntity::class,
            parentColumns = ["id"],
            childColumns = ["tool_id"],
            onDelete = ForeignKey.CASCADE // If a tool is deleted, remove it from all recipes
        )
    ]
)
internal data class RecipeToolCrossRef(
    @ColumnInfo(name = "recipe_id", index = true) val recipeId: String,
    @ColumnInfo(name = "tool_id", index = true) val toolId: String
)
