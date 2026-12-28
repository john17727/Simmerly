package dev.juanrincon.opensimmer.recipes.data.query

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.cookbooks.data.parsedFilters
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.initialload.domain.UserRepository
import dev.juanrincon.opensimmer.recipes.data.local.recipe.model.FilterableRecipe
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.recipes.data.withPreferences
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.query.MatchCount
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQueryRepository
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQueryStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.concurrent.Volatile
import kotlin.time.Clock

internal class DefaultRecipeQueryRepository(
    networkClient: RecipeNetworkClient,
    private val database: OpenSimmerDatabase,
    private val sessionDataStore: SessionDataStore,
    private val userRepository: UserRepository,
    private val freshness: Freshness,
    private val clock: Clock = Clock.System,
) : RecipeQueryRepository {

    private val syncer = RecipeQuerySyncer(
        networkClient = networkClient,
        database = database,
        freshness = freshness,
        userId = ::currentUserId,
        clock = clock,
    )

    private suspend fun currentUserId(): String? = userRepository.currentUserId().getOrNull()

    @OptIn(ExperimentalPagingApi::class)
    override fun filteredRecipes(query: RecipeQuery): Flow<PagingData<RecipeSummary>> {
        val holder = SourceHolder()
        val pager = Pager(
            config = PagingConfig(pageSize = RecipeQuerySyncer.PAGE_SIZE, enablePlaceholders = false),
            remoteMediator = RecipeQueryRemoteMediator(
                query = query,
                syncer = syncer,
                freshness = freshness,
                // The paging source isn't Room-backed, so it is told when new rows are stored.
                onPageWritten = { holder.source?.invalidate() },
            ),
            pagingSourceFactory = {
                RecipeQueryPagingSource(
                    query = query,
                    database = database,
                    host = sessionDataStore::getServerAddress,
                    localResults = { localResults(query) },
                ).also { holder.source = it }
            },
        )
        return pager.flow.withPreferences(database.userRecipePreferenceDao().observeAll())
    }

    override fun observeStatus(query: RecipeQuery): Flow<RecipeQueryStatus> =
        database.recipeQueryDao().observeMeta(query.key()).map { meta ->
            RecipeQueryStatus(total = meta?.total, fromServer = meta != null)
        }

    override suspend fun matchCount(query: RecipeQuery): MatchCount =
        syncer.count(query)?.let { MatchCount(it, onDevice = false) }
            ?: MatchCount(localResults(query).size, onDevice = true)

    /** [query] run over the recipes stored on this device. */
    private suspend fun localResults(query: RecipeQuery): List<FilterableRecipe> {
        val userId = currentUserId()
        val cookbookFilters = query.cookbookId?.let { id ->
            // A cookbook that isn't stored, or whose filter can't be read, has no local results.
            database.cookbookDao().get(id)?.parsedFilters(userId) ?: return emptyList()
        }
        val favorites = database.userRecipePreferenceDao().getAll()
            .filter { it.isFavorite }.mapTo(HashSet()) { it.recipeId }
        return LocalRecipeFilter.apply(
            recipes = database.recipeDao().getFilterableRecipes(),
            query = query,
            favoriteIds = favorites,
            now = clock.now(),
            cookbookFilters = cookbookFilters,
        )
    }

    private class SourceHolder {
        @Volatile
        var source: RecipeQueryPagingSource? = null
    }
}
