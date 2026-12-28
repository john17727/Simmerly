package dev.juanrincon.opensimmer.recipes.data.query

import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.FilterableRecipe
import dev.juanrincon.opensimmer.recipes.domain.query.LastMadeFilter
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerFilter
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import kotlin.random.Random
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Runs a query over the recipes stored on this device, for when the server can't be reached and
 * the query was never cached. It mirrors [RecipeQueryFilter] field for field, except ingredients:
 * summaries don't carry them, so that filter is skipped (the screen says so).
 */
internal object LocalRecipeFilter {

    /** [cookbookFilters] is the scoping cookbook's own filter, which must match as well. */
    fun apply(
        recipes: List<FilterableRecipe>,
        query: RecipeQuery,
        favoriteIds: Set<String>,
        now: Instant,
        cookbookFilters: RecipeFilters? = null,
    ): List<FilterableRecipe> {
        val search = query.search.trim().lowercase()
        return recipes
            .filter { matches(it, query.filters, favoriteIds, now) }
            .filter { cookbookFilters == null || matches(it, cookbookFilters, favoriteIds, now) }
            .filter { search.isEmpty() || it.matchesSearch(search) }
            .let { sort(it, query) }
    }

    fun matches(
        recipe: FilterableRecipe,
        filters: RecipeFilters,
        favoriteIds: Set<String>,
        now: Instant,
    ): Boolean {
        val entity = recipe.recipe
        if (filters.favoritesOnly && entity.id !in favoriteIds) return false
        val seconds = entity.totalTimeSeconds
        when (val readyIn = filters.readyIn) {
            ReadyIn.Any -> Unit
            ReadyIn.OverAnHour -> if (seconds == null || seconds <= 3600) return false
            else -> if (seconds == null || seconds > readyIn.maxMinutes!! * 60) return false
        }
        filters.minRating.stars?.let { stars ->
            val rating = entity.rating ?: return false
            if (rating < stars) return false
        }
        when (filters.lastMade) {
            LastMadeFilter.Any -> Unit
            LastMadeFilter.Never -> if (entity.lastMade != null) return false
            LastMadeFilter.NotInTheLastMonth -> {
                val made = entity.lastMade
                if (made != null && made > now - 30.days) return false
            }
        }
        if (!filters.categories.matches(recipe.categories.map { it.id })) return false
        if (!filters.tags.matches(recipe.tags.map { it.id })) return false
        if (!filters.tools.matches(recipe.tools.map { it.id })) return false
        if (filters.addedBy.isNotEmpty() && entity.userId !in filters.addedBy) return false
        return true
    }

    private fun OrganizerFilter.matches(have: List<String>): Boolean = when {
        !isActive -> true
        matchAll -> have.containsAll(ids)
        else -> ids.any { it in have }
    }

    private fun FilterableRecipe.matchesSearch(search: String): Boolean =
        recipe.name.lowercase().contains(search) || recipe.description.lowercase().contains(search)

    /** Same order as the server, nulls last whichever way it runs. */
    private fun sort(recipes: List<FilterableRecipe>, query: RecipeQuery): List<FilterableRecipe> {
        val sort = query.sort
        if (sort.key == RecipeSortKey.Random) {
            return recipes.shuffled(Random(sort.seed.hashCode()))
        }
        val [present, missing] = recipes.partition { it.sortValue(sort.key) != null }
        val ordered = present.sortedWith { a, b ->
            val result = compareValues(a.sortValue(sort.key), b.sortValue(sort.key))
            if (sort.ascending) result else -result
        }
        return ordered + missing
    }

    private fun FilterableRecipe.sortValue(key: RecipeSortKey): Comparable<*>? = when (key) {
        RecipeSortKey.DateAdded -> recipe.createdAt
        RecipeSortKey.Name -> recipe.name.lowercase()
        RecipeSortKey.Rating -> recipe.rating
        RecipeSortKey.TotalTime -> recipe.totalTimeSeconds
        RecipeSortKey.LastMade -> recipe.lastMade
        RecipeSortKey.LastEdited -> recipe.updatedAt
        RecipeSortKey.Random -> null
    }
}
