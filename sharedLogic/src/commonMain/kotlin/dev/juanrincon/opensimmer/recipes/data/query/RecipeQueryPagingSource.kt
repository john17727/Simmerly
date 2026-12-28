package dev.juanrincon.opensimmer.recipes.data.query

import androidx.paging.PagingSource
import androidx.paging.PagingState
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.FilterableRecipe
import dev.juanrincon.opensimmer.recipes.data.mappers.toDomain
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery

/**
 * Pages of one query. Once the server's answer is stored it reads that, in the server's order.
 * Until then (still loading, or offline and never cached) it reads [localResults], the query run
 * over the recipes on this device, so the screen has something right away and works offline.
 */
internal class RecipeQueryPagingSource(
    private val query: RecipeQuery,
    private val database: OpenSimmerDatabase,
    private val host: suspend () -> String?,
    private val localResults: suspend () -> List<FilterableRecipe>,
) : PagingSource<Int, RecipeSummary>() {

    private val queryDao = database.recipeQueryDao()

    override fun getRefreshKey(state: PagingState<Int, RecipeSummary>): Int? =
        state.anchorPosition?.let { anchor ->
            (anchor - state.config.initialLoadSize / 2).coerceAtLeast(0) / PAGE * PAGE
        }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, RecipeSummary> = try {
        val offset = params.key ?: 0
        val key = query.key()
        val rows = if (queryDao.getMeta(key) != null) {
            queryDao.getPage(key, offset, params.loadSize)
        } else {
            localResults().drop(offset).take(params.loadSize)
        }
        val favorites = database.userRecipePreferenceDao().getAll()
            .filter { it.isFavorite }.mapTo(HashSet()) { it.recipeId }
        val address = host()
        LoadResult.Page(
            data = rows.map { it.toDomain(address, isFavorite = it.recipe.id in favorites) },
            prevKey = if (offset == 0) null else (offset - PAGE).coerceAtLeast(0),
            nextKey = if (rows.size < params.loadSize) null else offset + params.loadSize,
        )
    } catch (e: Exception) {
        LoadResult.Error(e)
    }

    private companion object {
        const val PAGE = RecipeQuerySyncer.PAGE_SIZE
    }
}
