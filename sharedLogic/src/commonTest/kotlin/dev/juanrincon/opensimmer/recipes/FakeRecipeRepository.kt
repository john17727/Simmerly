package dev.juanrincon.opensimmer.recipes

import kotlinx.coroutines.CompletableDeferred
import androidx.paging.PagingData
import arrow.core.Either
import arrow.core.right
import dev.juanrincon.opensimmer.recipes.domain.LoadingResult
import dev.juanrincon.opensimmer.recipes.domain.RecipeRepository
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.domain.model.Comment
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeDetail
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeMade
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.model.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Instant

class FakeRecipeRepository : RecipeRepository {

    // --- recipeList ---
    var recipeListPagingData: PagingData<RecipeSummary> = PagingData.empty()

    override fun recipeList(): Flow<PagingData<RecipeSummary>> = flowOf(recipeListPagingData)

    // --- observeAllRecipes ---
    val allRecipesFlow = MutableSharedFlow<List<RecipeSummary>>(replay = 1)

    override fun observeAllRecipes(): Flow<List<RecipeSummary>> = allRecipesFlow

    // --- loadNextRecipePage / refreshRecipeList ---
    var loadNextRecipePageResult: Either<RecipesError, Boolean> = false.right()
    var refreshRecipeListResult: Either<RecipesError, Boolean> = false.right()
    var loadNextRecipePageCallCount = 0
    var refreshRecipeListCallCount = 0

    override suspend fun loadNextRecipePage(): Either<RecipesError, Boolean> {
        loadNextRecipePageCallCount++
        return loadNextRecipePageResult
    }

    override suspend fun refreshRecipeList(): Either<RecipesError, Boolean> {
        refreshRecipeListCallCount++
        return refreshRecipeListResult
    }

    // --- recipeDetails ---
    private val recipeDetailsFlows = mutableListOf(
        MutableSharedFlow<Either<RecipesError, LoadingResult<RecipeDetail>>>(replay = 1)
    )
    private var recipeDetailsCallCount = 0

    override fun recipeDetails(id: String): Flow<Either<RecipesError, LoadingResult<RecipeDetail>>> {
        val flow = if (recipeDetailsCallCount < recipeDetailsFlows.size) {
            recipeDetailsFlows[recipeDetailsCallCount]
        } else {
            MutableSharedFlow<Either<RecipesError, LoadingResult<RecipeDetail>>>(replay = 1)
                .also { recipeDetailsFlows.add(it) }
        }
        recipeDetailsCallCount++
        return flow
    }

    var refreshRecipeResult: Either<RecipesError, Unit> = Either.Right(Unit)
    val refreshedRecipeIds = mutableListOf<String>()

    /** When set, [refreshRecipe] waits for it, so a test can observe the refresh while it runs. */
    var refreshRecipeGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    override suspend fun refreshRecipe(id: String): Either<RecipesError, Unit> {
        refreshedRecipeIds += id
        refreshRecipeGate?.await()
        return refreshRecipeResult
    }

    fun recipeDetailsFlow(index: Int = 0) = recipeDetailsFlows[index]

    // --- comments ---
    val commentsFlow = MutableSharedFlow<List<Comment>>(replay = 0)

    override fun comments(recipeId: String): Flow<List<Comment>> = commentsFlow

    // --- addComment ---
    var addCommentResult: Either<RecipesError, Unit> = Unit.right()
    var lastAddCommentCall: Pair<String, String>? = null
    var addCommentCallCount = 0
    /** Holds [addComment] until completed. */
    var addCommentGate: CompletableDeferred<Unit>? = null

    override suspend fun addComment(recipeId: String, text: String): Either<RecipesError, Unit> {
        lastAddCommentCall = recipeId to text
        addCommentCallCount++
        addCommentGate?.await()
        return addCommentResult
    }

    // --- updateSettings ---
    var updateSettingsResult: Either<RecipesError, Unit> = Unit.right()
    var lastUpdateSettingsCall: Pair<String, Settings>? = null

    override suspend fun updateSettings(
        recipeId: String,
        settings: Settings
    ): Either<RecipesError, Unit> {
        lastUpdateSettingsCall = recipeId to settings
        return updateSettingsResult
    }

    // --- setRating ---
    var setRatingResult: Either<RecipesError, Unit> = Unit.right()
    var lastSetRatingCall: Pair<String, Double?>? = null

    override suspend fun setRating(recipeId: String, rating: Double?): Either<RecipesError, Unit> {
        lastSetRatingCall = recipeId to rating
        return setRatingResult
    }

    // --- setFavorite ---
    var setFavoriteResult: Either<RecipesError, Unit> = Unit.right()
    var lastSetFavoriteCall: Pair<String, Boolean>? = null

    override suspend fun setFavorite(recipeId: String, favorite: Boolean): Either<RecipesError, Unit> {
        lastSetFavoriteCall = recipeId to favorite
        return setFavoriteResult
    }

    // --- deleteRecipe ---
    var deleteRecipeResult: Either<RecipesError, Unit> = Unit.right()
    val deletedRecipeIds = mutableListOf<String>()

    override suspend fun deleteRecipe(recipeId: String): Either<RecipesError, Unit> {
        deletedRecipeIds += recipeId
        return deleteRecipeResult
    }

    // --- recordRecipeMade ---
    var recordRecipeMadeResult: Either<RecipesError, RecipeMade> = RecipeMade("event-1", null).right()

    /** When set, [recordRecipeMade] waits for it, so a test can act while it runs. */
    var recordRecipeMadeGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    var recordRecipeMadeCallCount = 0
    var lastRecordRecipeMadeCall: Triple<String, Instant, String?>? = null

    override suspend fun recordRecipeMade(
        recipeId: String,
        timestamp: Instant,
        note: String?
    ): Either<RecipesError, RecipeMade> {
        recordRecipeMadeCallCount++
        lastRecordRecipeMadeCall = Triple(recipeId, timestamp, note)
        recordRecipeMadeGate?.await()
        return recordRecipeMadeResult
    }

    // --- undoRecipeMade ---
    var undoRecipeMadeResult: Either<RecipesError, Unit> = Unit.right()
    var lastUndoRecipeMadeCall: Pair<String, RecipeMade>? = null

    override suspend fun undoRecipeMade(recipeId: String, made: RecipeMade): Either<RecipesError, Unit> {
        lastUndoRecipeMadeCall = recipeId to made
        return undoRecipeMadeResult
    }

    // --- duplicateRecipe ---
    var duplicateRecipeResult: Either<RecipesError, String> = "copy-1".right()
    val duplicateRecipeCalls = mutableListOf<Pair<String, String>>()

    override suspend fun duplicateRecipe(recipeId: String, name: String): Either<RecipesError, String> {
        duplicateRecipeCalls += recipeId to name
        return duplicateRecipeResult
    }

    // --- searchRecipes ---
    /** What the server finds for a query. */
    var searchResult: (String) -> Either<RecipesError, List<String>> = { Either.Right(emptyList()) }
    val searches = mutableListOf<String>()

    override suspend fun searchRecipes(query: String): Either<RecipesError, List<String>> {
        searches += query
        return searchResult(query)
    }

    // --- observe flows ---
    val recentlyViewedFlow = MutableSharedFlow<List<RecipeSummary>>(replay = 0)
    val recentQueriesFlow = MutableSharedFlow<List<String>>(replay = 0)

    override fun observeRecentlyViewed(): Flow<List<RecipeSummary>> = recentlyViewedFlow
    override fun observeRecentSearchQueries(): Flow<List<String>> = recentQueriesFlow

    // --- fire-and-forget tracking ---
    val recordedRecipeViews = mutableListOf<String>()
    val recordedSearchQueries = mutableListOf<String>()

    override suspend fun recordRecipeView(recipeId: String) {
        recordedRecipeViews.add(recipeId)
    }

    override suspend fun recordSearchQuery(query: String) {
        recordedSearchQueries.add(query)
    }
}
