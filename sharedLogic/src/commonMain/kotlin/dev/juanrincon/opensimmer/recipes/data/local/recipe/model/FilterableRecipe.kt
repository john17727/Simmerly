package dev.juanrincon.opensimmer.recipes.data.local.recipe.model

import androidx.room3.Embedded
import androidx.room3.Junction
import androidx.room3.Relation
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.CategoryEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.RecipeEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.TagEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.ToolEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeCategoryCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeTagCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeToolCrossRef

/**
 * A list recipe with everything the Filters sheet can test on this device: tags, categories and
 * tools. Ingredients aren't here: summaries don't carry them.
 */
internal data class FilterableRecipe(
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
    val categories: List<CategoryEntity>,

    @Relation(
        parentColumns = ["id"],
        entityColumns = ["id"],
        associateBy = Junction(
            RecipeToolCrossRef::class,
            parentColumns = ["recipe_id"],
            entityColumns = ["tool_id"]
        )
    )
    val tools: List<ToolEntity>,
)
