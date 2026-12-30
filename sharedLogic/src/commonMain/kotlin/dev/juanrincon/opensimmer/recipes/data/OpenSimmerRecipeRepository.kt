package dev.juanrincon.opensimmer.recipes.data

import androidx.paging.ExperimentalPagingApi
import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.CacheTtl
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.optimistic
import dev.juanrincon.opensimmer.core.data.remote.recipeImageUrl
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.initialload.domain.UserRepository
import dev.juanrincon.opensimmer.recipes.data.local.recent.RecentSearchQueryEntity
import dev.juanrincon.opensimmer.recipes.data.local.recent.RecentlyViewedEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.UserRecipePreferenceEntity
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.InstructionIngredientCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeCategoryCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeTagCrossRef
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.junction.RecipeToolCrossRef
import dev.juanrincon.opensimmer.recipes.data.mappers.toDomain
import dev.juanrincon.opensimmer.recipes.data.mappers.toDto
import dev.juanrincon.opensimmer.recipes.data.mappers.toEntity
import dev.juanrincon.opensimmer.recipes.data.mappers.toEntityWithRelations
import dev.juanrincon.opensimmer.recipes.data.query.RecipeQueryParams
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeDetailDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeSummaryDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.outgoing.RecipePatchDto
import dev.juanrincon.opensimmer.recipes.domain.LoadingResult
import dev.juanrincon.opensimmer.recipes.domain.RecipeRepository
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.domain.model.Comment
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeDetail
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeMade
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.model.Settings
import dev.juanrincon.opensimmer.recipes.imports.data.ImportedRecipeStore
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportedRecipe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.time.Instant

internal class OpenSimmerRecipeRepository(
    private val networkClient: RecipeNetworkClient,
    private val database: OpenSimmerDatabase,
    private val sessionDataStore: SessionDataStore,
    private val userRepository: UserRepository,
    private val freshness: Freshness,
) : RecipeRepository, ResettableCache, ImportedRecipeStore {
    private val recipeDao = database.recipeDao()
    private val ingredientDao = database.ingredientDao()
    private val instructionsDao = database.instructionDao()
    private val toolsDao = database.toolDao()
    private val recipeToolDao = database.recipeToolDao()
    private val instructionIngredientDao = database.instructionIngredientDao()
    private val noteDao = database.noteDao()
    private val commentDao = database.commentDao()
    private val userDao = database.userDao()
    private val recentlyViewedDao = database.recentlyViewedDao()
    private val recentSearchQueryDao = database.recentSearchQueryDao()
    private val recipeListSyncer = RecipeListSyncer(networkClient, database, freshness)

    /** Outlives any screen: the paged list is cached here so that leaving the Recipes tab (which
     * clears its ViewModel) doesn't throw away the loaded pages or rerun the remote refresh. */
    private inner class PagingCache {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val list: Flow<PagingData<RecipeSummary>> by lazy { createRecipePager().cachedIn(scope) }
    }

    @Volatile
    private var activePagingSource: RecipePagingSource? = null

    @Volatile
    private var pagingCache = PagingCache()

    private val cachedRecipeList: Flow<PagingData<RecipeSummary>>
        get() = pagingCache.list

    /** Drops the cached pages (e.g. on logout) so the next [recipeList] starts from a fresh pager. */
    override suspend fun reset() {
        val old = pagingCache
        pagingCache = PagingCache()
        activePagingSource = null
        old.scope.cancel()
    }

    /** The paged list with the user's own favorite flag and rating applied to every item. */
    override fun recipeList(): Flow<PagingData<RecipeSummary>> =
        cachedRecipeList.withPreferences(database.userRecipePreferenceDao().observeAll())

    @OptIn(ExperimentalPagingApi::class)
    private fun createRecipePager(): Flow<PagingData<RecipeSummary>> = Pager(
        config = PagingConfig(pageSize = RecipePagingSource.PAGE_SIZE, enablePlaceholders = false),
        remoteMediator = RecipeRemoteMediator(
            syncer = recipeListSyncer,
            freshness = freshness,
            // The paging source reads the table once per load and isn't Room-backed, so it has to
            // be told when the mediator has written new rows.
            onPageWritten = { activePagingSource?.invalidate() },
        ),
        pagingSourceFactory = {
            RecipePagingSource(
                recipeDao = recipeDao,
                preferenceDao = database.userRecipePreferenceDao(),
                sessionDataStore = sessionDataStore,
            ).also { activePagingSource = it }
        }
    ).flow

    override fun observeAllRecipes(): Flow<List<RecipeSummary>> {
        val preferenceDao = database.userRecipePreferenceDao()
        return combine(
            sessionDataStore.observeServerAddress(),
            recipeDao.observeRecipeList(),
            preferenceDao.observeAll(),
        ) { address, recipes, preferences ->
            val preferenceMap = preferences.associateBy { it.recipeId }
            recipes.map {
                it.toDomain(
                    address,
                    isFavorite = preferenceMap[it.recipe.id]?.isFavorite ?: false
                )
            }
        }.distinctUntilChanged()
    }

    override suspend fun loadNextRecipePage(): Either<RecipesError, Boolean> = when {
        !recipeListSyncer.hasSynced() -> recipeListSyncer.sync(cursor = null)
        else -> recipeListSyncer.nextCursor()?.let { recipeListSyncer.sync(it) } ?: false.right()
    }

    override suspend fun refreshRecipeList(): Either<RecipesError, Boolean> =
        recipeListSyncer.sync(cursor = null)

    override suspend fun searchRecipes(query: String): Either<RecipesError, List<String>> = either {
        val params = RecipeQueryParams(
            orderBy = null, orderDirection = null, paginationSeed = null, queryFilter = null, cookbook = null,
            search = query,
        )
        val found = networkClient.getRecipePage(params, page = 1, perPage = SEARCH_RESULTS)
            .mapLeft { RecipesError.FetchError }.bind().items
        database.useWriterConnection { transactor ->
            transactor.immediateTransaction { database.writeRecipeSummaries(found) }
        }
        found.map { it.id }
    }

    override fun comments(recipeId: String): Flow<List<Comment>> =
        sessionDataStore.observeServerAddress()
            .combine(commentDao.observeComments(recipeId)) { address, comments ->
                comments.map { it.toDomain(address) }
            }

    override fun recipeDetails(id: String): Flow<Either<RecipesError, LoadingResult<RecipeDetail>>> =
        channelFlow {
            val hasCached = recipeDao.existsById(id) > 0

            if (!hasCached) {
                send(Either.Right(LoadingResult.Loading))
                val fetchResult = fetchRecipeDetails(id)
                if (fetchResult.isLeft()) {
                    send(Either.Left((fetchResult as Either.Left).value))
                    return@channelFlow
                }
            } else if (freshness.isStale(CacheKeys.recipeDetail(id), CacheTtl.RECIPE_DETAIL)) {
                // Only a stale copy is refetched; within the TTL the cached details are shown as is.
                launch {
                    send(Either.Right(LoadingResult.Refreshing))
                    fetchRecipeDetails(id).onLeft { error ->
                        send(Either.Left(error))
                    }
                    send(Either.Right(LoadingResult.RefreshComplete))
                }
            }

            val preferenceDao = database.userRecipePreferenceDao()
            combine(
                sessionDataStore.observeServerAddress(),
                recipeDao.observeRecipeDetail(id),
                preferenceDao.observe(id),
            ) { address, entity, preference ->
                // The row can vanish while observed (e.g. the recipes table is cleared by a list
                // refresh); there is nothing to show until it is fetched again.
                entity?.toDomain(
                    address,
                    isFavorite = preference?.isFavorite ?: false,
                    userRating = preference?.rating
                )
            }
                .filterNotNull()
                .map { Either.Right(LoadingResult.Loaded(it)) }
                .distinctUntilChanged()
                .collect { send(it) }
        }

    override suspend fun refreshRecipe(id: String): Either<RecipesError, Unit> = fetchRecipeDetails(id)

    /**
     * Downloads [id] for offline use. It is the same as a refresh, and also returns the size of
     * the details as served, which the Offline recipes screen reports as the recipe's text size.
     */
    suspend fun saveForOffline(id: String): Either<RecipesError, Long> = either {
        val dto = networkClient.getRecipe(id).mapLeft { RecipesError.FetchError }.bind()
        persistRecipeData(dto)
        freshness.markSynced(CacheKeys.recipeDetail(id))
        sizeJson.encodeToString(RecipeDetailDto.serializer(), dto).encodeToByteArray().size.toLong()
    }

    override suspend fun addBySlug(slug: String): Either<RecipesError, ImportedRecipe> = either {
        val dto = networkClient.getRecipe(slug).mapLeft { RecipesError.FetchError }.bind()
        addNewRecipe(dto)
        ImportedRecipe(dto.id, dto.name, recipeImageUrl(sessionDataStore.getServerAddress(), dto.id, dto.image))
    }

    override suspend fun duplicateRecipe(recipeId: String, name: String): Either<RecipesError, String> = either {
        val slug = recipeDao.getSlug(recipeId) ?: raise(RecipesError.UpdateError)
        val copy = networkClient.duplicateRecipe(slug, name).mapLeft { RecipesError.UpdateError }.bind()
        addNewRecipe(copy)
        copy.id
    }

    /** Saves a recipe the server just made, so both its page and the list have it right away. */
    private suspend fun addNewRecipe(dto: RecipeDetailDto) {
        persistRecipeData(dto)
        // The list shows tags, which a details refresh leaves to the list's own sync.
        database.tagDao().upsertAll(dto.tags.map { it.toEntity() })
        database.recipeTagDao().insertAll(dto.tags.map { RecipeTagCrossRef(recipeId = dto.id, tagId = it.id) })
        database.categoryDao().upsertAll(dto.recipeCategory.map { it.toEntity() })
        database.categoryDao().insertCrossRefs(
            dto.recipeCategory.map { RecipeCategoryCrossRef(recipeId = dto.id, categoryId = it.id) }
        )
        freshness.markSynced(CacheKeys.recipeDetail(dto.id))
        activePagingSource?.invalidate()
    }

    override suspend fun addSummaries(recipes: List<RecipeSummaryDto>) {
        database.useWriterConnection { transactor ->
            transactor.immediateTransaction { database.writeRecipeSummaries(recipes) }
        }
        activePagingSource?.invalidate()
    }

    /** Fetches a recipe's details into Room and records the sync for [Freshness]. */
    private suspend fun fetchRecipeDetails(id: String): Either<RecipesError, Unit> = either {
        val dto = networkClient.getRecipe(id).mapLeft { RecipesError.FetchError }.bind()
        persistRecipeData(dto)
        freshness.markSynced(CacheKeys.recipeDetail(id))
    }

    private suspend fun persistRecipeData(dto: RecipeDetailDto) {
        val data = dto.toEntityWithRelations()
        val recipeId = data.recipe.id

        recipeDao.upsert(data.recipe)

        val units = data.ingredients.mapNotNull { it.unit }
        if (units.isNotEmpty()) database.unitDao().upsertAll(units)

        val foods = data.ingredients.mapNotNull { it.food }
        if (foods.isNotEmpty()) database.foodDao().upsertAll(foods)

        ingredientDao.deleteByRecipeId(recipeId)
        instructionsDao.deleteByRecipeId(recipeId)
        ingredientDao.upsertAll(data.ingredients.map { it.ingredient })
        instructionsDao.upsertAll(data.instructions.map { it.instruction })

        val instructionIngredientRefs = data.instructions.flatMap { instruction ->
            instruction.ingredients.map { ingredient ->
                InstructionIngredientCrossRef(
                    instructionId = instruction.instruction.id,
                    ingredientId = ingredient.ingredient.id
                )
            }
        }
        instructionIngredientDao.clearForRecipe(recipeId)
        instructionIngredientDao.insertAll(instructionIngredientRefs)

        noteDao.deleteByRecipeId(recipeId)
        noteDao.upsertAll(data.notes)

        toolsDao.upsertAll(data.tools)

        userDao.upsertSummaries(data.comments.map { it.user })
        commentDao.deleteByRecipeId(recipeId)
        commentDao.upsertAll(data.comments.map { it.comment })

        val refs = data.tools.map { tool ->
            RecipeToolCrossRef(recipeId = recipeId, toolId = tool.id)
        }
        recipeToolDao.clearForRecipe(recipeId)
        recipeToolDao.insertAll(refs)
    }

    override suspend fun addComment(
        recipeId: String,
        text: String
    ): Either<RecipesError, Unit> = either {
        val comment =
            networkClient.addComment(recipeId, text).mapLeft { RecipesError.UpdateError }.bind()
        commentDao.upsert(comment.toEntity())
    }

    override suspend fun updateSettings(
        recipeId: String,
        settings: Settings
    ): Either<RecipesError, Unit> = either {
        val updatedSettings =
            networkClient.patchRecipe(recipeId, RecipePatchDto(settings = settings.toDto()))
                .mapLeft { RecipesError.UpdateError }.bind()
        recipeDao.upsert(updatedSettings.toEntity())
    }

    override suspend fun setRating(
        recipeId: String,
        rating: Double?
    ): Either<RecipesError, Unit> = either {
        val slug = recipeDao.getSlug(recipeId) ?: raise(RecipesError.UpdateError)
        // Unlike the timeline event's userId, this one is a required URL path segment — the
        // request literally cannot be built without it, so an unresolved id fails the whole write.
        val userId = userRepository.currentUserId().mapLeft { RecipesError.UpdateError }.bind()

        // Applied locally first so the list and details update at once, and rolled back if the
        // server rejects it.
        val preferenceDao = database.userRecipePreferenceDao()
        val previous = preferenceDao.get(recipeId)
        optimistic(
            apply = {
                preferenceDao.upsert(
                    UserRecipePreferenceEntity(
                        recipeId = recipeId,
                        rating = rating,
                        isFavorite = previous?.isFavorite ?: false
                    )
                )
            },
            remote = { networkClient.setRating(userId, slug, rating) },
            rollback = { preferenceDao.upsert(previous ?: noPreference(recipeId)) },
            mapError = { RecipesError.UpdateError },
        ).bind()
    }

    override suspend fun setFavorite(
        recipeId: String,
        favorite: Boolean
    ): Either<RecipesError, Unit> = either {
        val slug = recipeDao.getSlug(recipeId) ?: raise(RecipesError.UpdateError)
        val userId = userRepository.currentUserId().mapLeft { RecipesError.UpdateError }.bind()

        val preferenceDao = database.userRecipePreferenceDao()
        val previous = preferenceDao.get(recipeId)
        optimistic(
            apply = {
                preferenceDao.upsert(
                    UserRecipePreferenceEntity(
                        recipeId = recipeId,
                        rating = previous?.rating,
                        isFavorite = favorite
                    )
                )
            },
            remote = {
                if (favorite) networkClient.addFavorite(userId, slug)
                else networkClient.removeFavorite(userId, slug)
            },
            rollback = { preferenceDao.upsert(previous ?: noPreference(recipeId)) },
            mapError = { RecipesError.UpdateError },
        ).bind()
    }

    override suspend fun deleteRecipe(recipeId: String): Either<RecipesError, Unit> = either {
        val slug = recipeDao.getSlug(recipeId) ?: raise(RecipesError.DeleteError)
        networkClient.deleteRecipe(slug).mapLeft { RecipesError.DeleteError }.bind()

        // Ingredients and the tag/category/tool cross refs cascade; the rest have no FK to
        // recipes, so they're removed explicitly in the same transaction.
        database.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                instructionsDao.deleteByRecipeId(recipeId)
                noteDao.deleteByRecipeId(recipeId)
                commentDao.deleteByRecipeId(recipeId)
                database.userRecipePreferenceDao().deleteByRecipeId(recipeId)
                recentlyViewedDao.deleteByRecipeId(recipeId)
                recipeDao.deleteById(recipeId)
            }
        }
        freshness.invalidate(CacheKeys.recipeDetail(recipeId))
        // The paged list isn't Room-backed, so it only drops the row when told to reload.
        activePagingSource?.invalidate()
    }

    /** What a recipe with no stored preference looks like: unrated and not a favorite. */
    private fun noPreference(recipeId: String) =
        UserRecipePreferenceEntity(recipeId, rating = null, isFavorite = false)

    override suspend fun recordRecipeMade(
        recipeId: String,
        timestamp: Instant,
        note: String?
    ): Either<RecipesError, RecipeMade> = either {
        val slug = recipeDao.getSlug(recipeId) ?: raise(RecipesError.UpdateError)
        val previousLastMade = recipeDao.getLastMade(recipeId)

        // First, and the entry only once it's saved: setting it again is harmless, but a retry after
        // the entry alone was saved would add a second one.
        networkClient.updateLastMade(slug, timestamp)
            .onRight { recipeDao.upsert(it.toEntity()) }
            .mapLeft { RecipesError.UpdateError }.bind()

        // The user is resolved only for the subject line's display name ("Jane Doe made this",
        // matching Mealie's own wording) — the event itself is attributed server-side from the
        // auth token. Falls back to a name-free subject if either the id or its cached user
        // record is missing.
        val userId = userRepository.currentUserId().getOrNull()
        val subject = userId?.let { userDao.getById(it)?.fullName }?.let { "$it made this" }
            ?: "Cooked"
        // Same instant as the last-made write above, so the timeline entry and the recipe's
        // lastMade agree — Mealie's own UI pairs them this way.
        val timelineResult = networkClient.createTimelineEvent(
            recipeId = recipeId,
            subject = subject,
            eventMessage = note,
            timestamp = timestamp
        )

        freshness.invalidate(CacheKeys.recipeTimeline(recipeId))
        val event = timelineResult.mapLeft { RecipesError.UpdateError }.bind()
        RecipeMade(eventId = event.id, previousLastMade = previousLastMade)
    }

    override suspend fun undoRecipeMade(recipeId: String, made: RecipeMade): Either<RecipesError, Unit> = either {
        val slug = recipeDao.getSlug(recipeId) ?: raise(RecipesError.UpdateError)
        // As when recording: both are tried, and either failing is a failure.
        val eventResult = networkClient.deleteTimelineEvent(made.eventId)
            .onRight { database.timelineEventDao().deleteById(made.eventId) }
        val lastMadeResult = networkClient.updateLastMade(slug, made.previousLastMade)
            .onRight { recipeDao.upsert(it.toEntity()) }
        freshness.invalidate(CacheKeys.recipeTimeline(recipeId))
        ensure(eventResult.isRight() && lastMadeResult.isRight()) { RecipesError.UpdateError }
    }

    override fun observeRecentlyViewed(): Flow<List<RecipeSummary>> =
        sessionDataStore.observeServerAddress()
            .combine(recentlyViewedDao.observeWithRecipes()) { address, recipes ->
                recipes.map { it.toDomain(address) }
            }

    override suspend fun recordRecipeView(recipeId: String) {
        // Opening a recipe removed from the offline list by hand lets syncs keep it again.
        database.offlineRecipeDao().include(recipeId)
        recentlyViewedDao.upsert(
            RecentlyViewedEntity(
                recipeId,
                Clock.System.now().toEpochMilliseconds()
            )
        )
    }

    override fun observeRecentSearchQueries(): Flow<List<String>> =
        recentSearchQueryDao.observe().map { list -> list.map { it.query } }

    override suspend fun recordSearchQuery(query: String) {
        recentSearchQueryDao.upsert(
            RecentSearchQueryEntity(
                query,
                Clock.System.now().toEpochMilliseconds()
            )
        )
    }
}

/** How many recipes a search asks for; more than anyone scrolls through while typing. */
private const val SEARCH_RESULTS = 50

/** Encodes recipe details only to measure them, compactly, as the server sends them. */
private val sizeJson = kotlinx.serialization.json.Json { encodeDefaults = false }
