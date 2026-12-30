package dev.juanrincon.opensimmer.recipes.data.query

import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/** The `GET /api/recipes` parameters for one [RecipeQuery]. */
internal data class RecipeQueryParams(
    /** Null leaves the order to the server: best match first for a search. */
    val orderBy: String?,
    val orderDirection: String?,
    val paginationSeed: String?,
    val queryFilter: String?,
    val cookbook: String?,
    val search: String?,
) {
    companion object {
        fun from(query: RecipeQuery, userId: String?, clock: Clock = Clock.System): RecipeQueryParams {
            val cutoff = (clock.now() - 30.days).toString()
            return RecipeQueryParams(
                orderBy = query.sort.key.orderBy,
                orderDirection = if (query.sort.ascending) "asc" else "desc",
                paginationSeed = query.sort.seed.takeIf { query.sort.key == RecipeSortKey.Random },
                queryFilter = RecipeQueryFilter.build(query.filters, userId, cutoff),
                cookbook = query.cookbookId,
                search = query.search.trim().takeIf { it.isNotEmpty() },
            )
        }

        private val RecipeSortKey.orderBy: String
            get() = when (this) {
                RecipeSortKey.DateAdded -> "created_at"
                RecipeSortKey.Name -> "name"
                RecipeSortKey.Rating -> "rating"
                RecipeSortKey.TotalTime -> "total_time_seconds"
                RecipeSortKey.LastMade -> "last_made"
                RecipeSortKey.LastEdited -> "updated_at"
                RecipeSortKey.Random -> "random"
            }
    }
}
