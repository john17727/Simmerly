package dev.juanrincon.opensimmer.recipes.data.local.recipe.model

import androidx.room3.Embedded
import androidx.room3.Junction
import androidx.room3.Relation
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.CategoryEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.RecipeEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.TagEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeCategoryCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeTagCrossRef

internal data class ListRecipeWithTags(
    @Embedded
    val recipe: RecipeEntity,

    @Relation(
        parentColumns = ["id"],
        entityColumns = ["id"],
        associateBy = Junction(
            RecipeTagCrossRef::class,
            parentColumns = ["recipe_id"],
            entityColumns = ["tag_id"]
        )
    )
    val tags: List<TagEntity>,

    @Relation(
        parentColumns = ["id"],
        entityColumns = ["id"],
        associateBy = Junction(
            RecipeCategoryCrossRef::class,
            parentColumns = ["recipe_id"],
            entityColumns = ["category_id"]
        )
    )
    val categories: List<CategoryEntity> = emptyList(),
)
