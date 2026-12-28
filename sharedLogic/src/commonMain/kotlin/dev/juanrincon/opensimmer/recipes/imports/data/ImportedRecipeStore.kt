package dev.juanrincon.opensimmer.recipes.imports.data

import arrow.core.Either
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeSummaryDto
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportedRecipe

/** Puts new recipes in the cache, where the recipe list picks them up. */
internal interface ImportedRecipeStore {
    /** Downloads the recipe the server just made. */
    suspend fun addBySlug(slug: String): Either<RecipesError, ImportedRecipe>

    suspend fun addSummaries(recipes: List<RecipeSummaryDto>)
}
