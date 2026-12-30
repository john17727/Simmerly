package dev.juanrincon.opensimmer.recipes.domain

import androidx.paging.PagingData
import arrow.core.Either
import dev.juanrincon.opensimmer.recipes.domain.model.Comment
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeDetail
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeMade
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.model.Settings
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

interface RecipeRepository {

    fun recipeList(): Flow<PagingData<RecipeSummary>>

    fun observeAllRecipes(): Flow<List<RecipeSummary>>

    /**
     * Loads the next cursor page of recipes into local storage, or the first page if none has
     * been loaded yet. Returns whether more pages remain after this load.
     */
    suspend fun loadNextRecipePage(): Either<RecipesError, Boolean>

    /** Clears cached recipes and reloads the first page. Returns whether more pages remain. */
    suspend fun refreshRecipeList(): Either<RecipesError, Boolean>

    /**
     * Asks the server for recipes matching [query] and returns their ids, best match first. The
     * recipes are saved, so [observeAllRecipes] has them too. The server also looks at
     * descriptions and ingredients, and forgives typos.
     */
    suspend fun searchRecipes(query: String): Either<RecipesError, List<String>>

    fun comments(recipeId: String): Flow<List<Comment>>

    fun recipeDetails(id: String): Flow<Either<RecipesError, LoadingResult<RecipeDetail>>>

    /**
     * Refetches a recipe's details now, whatever their age — the explicit refresh behind
     * pull-to-refresh. [recipeDetails] only refetches once the cached copy is stale. The new
     * details reach observers of [recipeDetails] through the database.
     */
    suspend fun refreshRecipe(id: String): Either<RecipesError, Unit>

    suspend fun addComment(recipeId: String, text: String): Either<RecipesError, Unit>

    suspend fun updateSettings(recipeId: String, settings: Settings): Either<RecipesError, Unit>

    /** Sets the logged-in user's personal rating for a recipe (`null` clears it). Applied locally
     * first and rolled back if the server call fails. Reflected back through [recipeList] and
     * [recipeDetails] via `user_recipe_preferences`, same as a favorite toggle. Kept
     * separate from [recordRecipeMade] — unlike last-made and the timeline entry, a rating is
     * conditional (a cook may finish without rating), so it isn't part of "the recipe was made". */
    suspend fun setRating(recipeId: String, rating: Double?): Either<RecipesError, Unit>

    /**
     * Marks or unmarks the recipe as a favorite of the logged-in user. Applied locally first so
     * the UI flips immediately, and rolled back if the server call fails. Reflected through
     * [recipeList], [observeAllRecipes] and [recipeDetails] via `user_recipe_preferences`.
     */
    suspend fun setFavorite(recipeId: String, favorite: Boolean): Either<RecipesError, Unit>

    /**
     * Deletes the recipe on the server and, only once that succeeds, from the local cache. Not
     * optimistic: a deleted recipe's relations can't be cheaply restored on rollback, so the
     * recipe stays visible until the server confirms.
     */
    suspend fun deleteRecipe(recipeId: String): Either<RecipesError, Unit>

    /**
     * Records that the recipe was just cooked: updates its last-made timestamp and adds a
     * matching entry to its Mealie timeline, with [note] (if any) as the entry's message. These
     * are two Mealie API calls, but always fire together for the same reason — there is no case
     * in this app where you'd want one without the other — so they're one repository operation.
     * The entry is added last, so trying again after a failure never adds a second one. The
     * success value is what [undoRecipeMade] needs.
     */
    suspend fun recordRecipeMade(recipeId: String, timestamp: Instant, note: String?): Either<RecipesError, RecipeMade>

    /** Takes back [recordRecipeMade]: removes its timeline entry and restores the earlier last-made date. */
    suspend fun undoRecipeMade(recipeId: String, made: RecipeMade): Either<RecipesError, Unit>

    /**
     * Makes a copy of the recipe called [name] and saves it locally. Returns the copy's id. Mealie
     * leaves out comments, the timeline and the last-made date, and numbers the name if it's taken.
     */
    suspend fun duplicateRecipe(recipeId: String, name: String): Either<RecipesError, String>

    /** The recipes last opened, newest first. */
    fun observeRecentlyViewed(): Flow<List<RecipeSummary>>

    suspend fun recordRecipeView(recipeId: String)

    fun observeRecentSearchQueries(): Flow<List<String>>

    suspend fun recordSearchQuery(query: String)
}
