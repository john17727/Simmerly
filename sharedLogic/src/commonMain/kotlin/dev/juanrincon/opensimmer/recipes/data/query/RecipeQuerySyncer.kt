package dev.juanrincon.opensimmer.recipes.data.query

import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection
import arrow.core.Either
import arrow.core.raise.either
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.recipes.data.local.query.RecipeQueryMetaEntity
import dev.juanrincon.opensimmer.recipes.data.local.query.RecipeQueryResultEntity
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.recipes.data.writeRecipeSummaries
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import kotlin.time.Clock

/**
 * Fetches pages of one [RecipeQuery] and stores them: the recipes go to `recipes` like the plain
 * list's, and their order to `recipe_query_results` under the query's key.
 */
internal class RecipeQuerySyncer(
    private val networkClient: RecipeNetworkClient,
    private val database: OpenSimmerDatabase,
    private val freshness: Freshness,
    private val userId: suspend () -> String?,
    private val clock: Clock = Clock.System,
) {
    private val dao = database.recipeQueryDao()

    suspend fun nextPage(query: RecipeQuery): Int? = dao.getMeta(query.key())?.nextPage

    /** Whether the server's results for [query] are stored; false once it was never synced or evicted. */
    suspend fun hasResults(query: RecipeQuery): Boolean = dao.getMeta(query.key()) != null

    suspend fun touch(query: RecipeQuery) = dao.touch(query.key(), clock.now())

    /**
     * Fetches [page] (1 replaces what is stored for the query) and returns whether more remain.
     * Also drops the least recently used queries beyond [MAX_CACHED_QUERIES].
     */
    suspend fun sync(query: RecipeQuery, page: Int = 1): Either<RecipesError, Boolean> = either {
        val key = query.key()
        val params = RecipeQueryParams.from(query, userId(), clock)
        val response = networkClient.getRecipePage(params, page, PAGE_SIZE)
            .mapLeft { RecipesError.FetchError }.bind()
        val hasMore = response.next != null && response.items.isNotEmpty()
        val start = (page - 1) * PAGE_SIZE
        val evicted = database.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                if (page == 1) dao.clearResults(key)
                database.writeRecipeSummaries(response.items)
                dao.insertResults(response.items.mapIndexed { index, recipe ->
                    RecipeQueryResultEntity(key, start + index, recipe.id)
                })
                dao.upsertMeta(
                    RecipeQueryMetaEntity(
                        queryKey = key,
                        nextPage = if (hasMore) page + 1 else null,
                        total = response.total,
                        lastUsedAt = clock.now(),
                    )
                )
                val stale = dao.keysBeyond(MAX_CACHED_QUERIES).filter { it != key }
                if (stale.isNotEmpty()) {
                    dao.deleteResults(stale)
                    dao.deleteMeta(stale)
                }
                stale
            }
        }
        // An evicted query must not look fresh, or reopening it would skip the server.
        evicted.forEach { freshness.invalidate(CacheKeys.recipeQuery(it)) }
        if (page == 1) freshness.markSynced(CacheKeys.recipeQuery(key))
        hasMore
    }

    /**
     * How many recipes match, asking for a single one. Null when the server can't be reached;
     * the caller then counts on this device.
     */
    suspend fun count(query: RecipeQuery): Int? {
        val params = RecipeQueryParams.from(query, userId(), clock)
        return networkClient.getRecipePage(params, page = 1, perPage = 1).getOrNull()?.total
    }

    companion object {
        const val PAGE_SIZE = 50
        const val MAX_CACHED_QUERIES = 20
    }
}
