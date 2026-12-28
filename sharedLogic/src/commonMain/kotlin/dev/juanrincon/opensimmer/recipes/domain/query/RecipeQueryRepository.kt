package dev.juanrincon.opensimmer.recipes.domain.query

import androidx.paging.PagingData
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import kotlinx.coroutines.flow.Flow

/** How a query's results were found. */
data class RecipeQueryStatus(
    /** The server's match count, once its answer is stored. */
    val total: Int?,
    /** False while the list comes from filtering this device's recipes (loading, or offline). */
    val fromServer: Boolean,
)

/** "Show N recipes": [onDevice] when the server couldn't be asked and this device counted. */
data class MatchCount(val count: Int, val onDevice: Boolean)

/** Filtered, sorted and cookbook-scoped recipe lists, cached in Room like the plain list. */
interface RecipeQueryRepository {
    fun filteredRecipes(query: RecipeQuery): Flow<PagingData<RecipeSummary>>

    fun observeStatus(query: RecipeQuery): Flow<RecipeQueryStatus>

    /** How many recipes [query] would show; for live counts on the Filters sheet. */
    suspend fun matchCount(query: RecipeQuery): MatchCount
}
