package dev.juanrincon.opensimmer.recipes.data.local.recipe.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(
    tableName = "ingredients",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipe_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unit_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["food_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ]
)
internal data class IngredientEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "recipe_id", index = true) val recipeId: String,
    val quantity: Double?,
    @ColumnInfo(name = "unit_id", index = true) val unitId: String?,
    @ColumnInfo(name = "food_id", index = true) val foodId: String?,
    val note: String?,
    val display: String,
    val title: String?,
    @ColumnInfo(name = "original_text") val originalText: String?,
    /** Null until the recipe is fetched by a version of the app that reads them. */
    val substitutions: List<StoredSubstitution>? = null,
    @ColumnInfo(name = "linked_recipe") val linkedRecipe: String? = null,
)

/** One substitution as kept, in JSON, on its ingredient's row. */
@Serializable
internal data class StoredSubstitution(
    val foodId: String? = null,
    val foodName: String? = null,
    val note: String = "",
)
