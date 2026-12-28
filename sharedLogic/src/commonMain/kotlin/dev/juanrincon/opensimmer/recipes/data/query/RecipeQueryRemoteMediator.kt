package dev.juanrincon.opensimmer.recipes.data.query

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.CacheTtl
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery

@OptIn(ExperimentalPagingApi::class)
internal class RecipeQueryRemoteMediator(
    private val query: RecipeQuery,
    private val syncer: RecipeQuerySyncer,
    private val freshness: Freshness,
    private val onPageWritten: () -> Unit,
) : RemoteMediator<Int, RecipeSummary>() {

    /** A query shown within its TTL opens from the cache without asking the server. */
    override suspend fun initialize(): InitializeAction {
        // Shown again: it moves to the front of the least-recently-used queue.
        syncer.touch(query)
        // No stored results (never synced, or evicted) means the server must be asked, fresh or not.
        val stale = !syncer.hasResults(query) ||
            freshness.isStale(CacheKeys.recipeQuery(query.key()), CacheTtl.RECIPE_QUERY)
        return if (stale) {
            InitializeAction.LAUNCH_INITIAL_REFRESH
        } else {
            InitializeAction.SKIP_INITIAL_REFRESH
        }
    }

    override suspend fun load(loadType: LoadType, state: PagingState<Int, RecipeSummary>): MediatorResult {
        val page = when (loadType) {
            LoadType.REFRESH -> 1
            LoadType.PREPEND -> return MediatorResult.Success(endOfPaginationReached = true)
            LoadType.APPEND -> syncer.nextPage(query)
                ?: return MediatorResult.Success(endOfPaginationReached = true)
        }
        return try {
            syncer.sync(query, page).fold(
                ifLeft = { MediatorResult.Error(Exception("Network error")) },
                ifRight = { hasMore ->
                    onPageWritten()
                    MediatorResult.Success(endOfPaginationReached = !hasMore)
                },
            )
        } catch (e: Exception) {
            MediatorResult.Error(e)
        }
    }
}
