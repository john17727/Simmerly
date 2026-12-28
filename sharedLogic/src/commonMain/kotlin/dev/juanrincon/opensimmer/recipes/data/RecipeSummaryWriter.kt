package dev.juanrincon.opensimmer.recipes.data

import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeCategoryCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeTagCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeToolCrossRef
import dev.juanrincon.opensimmer.recipes.data.mappers.toEntity
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeSummaryDto

/**
 * Writes a page of list recipes with their tags, categories and tools. A recipe's organizers may
 * have changed since it was cached, so its old links are dropped before the current ones are
 * written. Call it inside the caller's write transaction.
 */
internal suspend fun OpenSimmerDatabase.writeRecipeSummaries(items: List<RecipeSummaryDto>) {
    if (items.isEmpty()) return
    val recipeIds = items.map { it.id }
    recipeDao().upsertAll(items.map { it.toEntity() })
    tagDao().upsertAll(items.flatMap { recipe -> recipe.tags.map { it.toEntity() } })
    categoryDao().upsertAll(items.flatMap { recipe -> recipe.recipeCategory.map { it.toEntity() } })
    toolDao().upsertAll(items.flatMap { recipe -> recipe.tools.map { it.toEntity() } })

    recipeTagDao().clearForRecipes(recipeIds)
    categoryDao().clearCrossRefsForRecipes(recipeIds)
    recipeToolDao().clearForRecipes(recipeIds)
    recipeTagDao().insertAll(items.flatMap { recipe ->
        recipe.tags.map { RecipeTagCrossRef(recipeId = recipe.id, tagId = it.id) }
    })
    categoryDao().insertCrossRefs(items.flatMap { recipe ->
        recipe.recipeCategory.map { RecipeCategoryCrossRef(recipeId = recipe.id, categoryId = it.id) }
    })
    recipeToolDao().insertAll(items.flatMap { recipe ->
        recipe.tools.map { RecipeToolCrossRef(recipeId = recipe.id, toolId = it.id) }
    })
}
