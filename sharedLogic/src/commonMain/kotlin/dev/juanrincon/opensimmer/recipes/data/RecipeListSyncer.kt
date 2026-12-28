package dev.juanrincon.opensimmer.recipes.data

import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection
import arrow.core.Either
import arrow.core.raise.either
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.recipes.data.local.metadata.RecipeRemoteKey
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserRecipePreferenceEntity
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.offline.domain.OPENED_RECIPES_KEPT_FOR
import kotlin.time.Clock

/**
 * The one place a page of the recipe list is fetched and written to Room. Both the Paging
 * `RemoteMediator` (Android/desktop) and the repository's manual paging (iOS) go through it, so
 * the two can't drift apart.
 */
internal class RecipeListSyncer(
    private val networkClient: RecipeNetworkClient,
    private val database: OpenSimmerDatabase,
    private val freshness: Freshness,
    private val clock: Clock = Clock.System,
) {
    private val recipeDao = database.recipeDao()
    private val remoteKeyDao = database.recipeRemoteKeyDao()
    private val preferenceDao = database.userRecipePreferenceDao()

    /** The cursor for the next page, or `null` when nothing is cached or the end was reached. */
    suspend fun nextCursor(): String? = remoteKeyDao.getKey()?.nextKey

    /** Whether any page has been synced since the cache was last emptied. */
    suspend fun hasSynced(): Boolean = remoteKeyDao.getKey() != null

    /**
     * Fetches the page at [cursor] and writes it in one transaction. A refresh (`cursor == null`)
     * replaces the cached list with the first page: rows not on it are deleted in the same
     * transaction as the upsert, so readers never see an empty table. Returns whether more pages
     * remain.
     */
    suspend fun sync(cursor: String?): Either<RecipesError, Boolean> = either {
        val isRefresh = cursor == null
        val response = networkClient.getRecipes(next = cursor, requireTags = true)
            .mapLeft { RecipesError.FetchError }.bind()

        // The user's favorites and ratings live in their own table and have to come from their own
        // endpoint, or a favorite set anywhere else (the web UI, another device) never shows up
        // here. It covers every recipe, so it is only fetched on a refresh. A failure leaves the
        // cached preferences alone rather than failing the refresh.
        val preferences = if (isRefresh) {
            networkClient.getSelfRatings().getOrNull()?.ratings
                ?.filter { it.isFavorite || it.rating != null }
                ?.map { UserRecipePreferenceEntity(it.recipeId, it.rating, it.isFavorite) }
        } else null

        val recipeIds = response.items.map { it.id }
        // A refresh keeps only page 1, except recipes saved for offline use and recipes opened
        // recently: "Only what I open" promises those stay for a while.
        val keepIds = if (isRefresh) {
            val offlineDao = database.offlineRecipeDao()
            val openedSince = clock.now().minus(OPENED_RECIPES_KEPT_FOR).toEpochMilliseconds()
            // Recipes a cached filter or cookbook still lists stay too, or those lists would
            // come back with holes.
            (recipeIds + offlineDao.ids() + offlineDao.openedSince(openedSince) +
                database.recipeQueryDao().referencedRecipeIds()).distinct()
        } else recipeIds
        database.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                if (isRefresh) recipeDao.deleteAllExcept(keepIds)

                database.writeRecipeSummaries(response.items)

                if (preferences != null) {
                    if (preferences.isEmpty()) preferenceDao.deleteAll()
                    else {
                        preferenceDao.deleteAllExcept(preferences.map { it.recipeId })
                        preferenceDao.upsertAll(preferences)
                    }
                }

                remoteKeyDao.upsert(
                    RecipeRemoteKey(id = REMOTE_KEY_ID, nextKey = response.next)
                )
            }
        }
        // Only a first-page refresh makes the list as a whole fresh; appending older pages doesn't.
        if (isRefresh) freshness.markSynced(CacheKeys.RECIPE_LIST)

        response.next != null
    }

    private companion object {
        const val REMOTE_KEY_ID = "RECIPE_LIST"
    }
}
