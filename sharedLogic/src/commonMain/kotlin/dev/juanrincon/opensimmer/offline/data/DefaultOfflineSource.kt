package dev.juanrincon.opensimmer.offline.data

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.auth.domain.isSignedIn
import dev.juanrincon.opensimmer.core.data.remote.RecipeImageSize
import dev.juanrincon.opensimmer.core.data.remote.cleanImageKey
import dev.juanrincon.opensimmer.core.data.remote.recipeImageUrl
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanRepository
import dev.juanrincon.opensimmer.offline.domain.OfflineSource
import dev.juanrincon.opensimmer.offline.domain.OfflineTargets
import dev.juanrincon.opensimmer.offline.domain.ServerRecipe
import dev.juanrincon.opensimmer.recipes.data.OpenSimmerRecipeRepository
import dev.juanrincon.opensimmer.recipes.data.local.recipe.RecipeDao
import dev.juanrincon.opensimmer.recipes.data.local.recipe.UserRecipePreferenceDao
import dev.juanrincon.opensimmer.recipes.data.mappers.toEntity
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

internal class DefaultOfflineSource(
    private val networkClient: RecipeNetworkClient,
    private val recipes: OpenSimmerRecipeRepository,
    private val mealPlan: MealPlanRepository,
    private val preferences: UserRecipePreferenceDao,
    private val session: SessionDataStore,
    private val httpClient: HttpClient,
    private val recipeDao: RecipeDao,
    private val clock: Clock = Clock.System,
) : OfflineSource {

    override suspend fun signedIn(): Boolean = session.isSignedIn()

    override suspend fun serverRecipes(): Either<Unit, List<ServerRecipe>> {
        val all = mutableListOf<ServerRecipe>()
        var cursor: String? = null
        do {
            val page = networkClient.getRecipes(next = cursor).getOrNull() ?: return Unit.left()
            page.items.mapTo(all) { ServerRecipe(it.id, it.toEntity().dateUpdated) }
            cursor = page.next
        } while (cursor != null)
        return all.right()
    }

    override suspend fun serverRecipeCount(): Either<Unit, Int> =
        networkClient.getRecipes(next = null).map { it.total }.mapLeft { }

    override suspend fun plannedAndFavorites(refresh: Boolean): Set<String> {
        val today = clock.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date
        if (refresh) mealPlan.refreshFirstDayOfWeek()
        val window = OfflineTargets.planWindow(today, mealPlan.observeFirstDayOfWeek().first())
        if (refresh) mealPlan.refresh(window.start, window.endInclusive)
        val planned = mealPlan.observeCached(window.start, window.endInclusive).first()
        val favorites = preferences.getAll().filter { it.isFavorite }.map { it.recipeId }
        return OfflineTargets.plannedAndFavorites(planned, favorites, excluded = emptyList())
    }

    override suspend fun downloadDetails(recipeId: String): Either<Unit, Long> =
        recipes.saveForOffline(recipeId).mapLeft { }

    override suspend fun photoKey(recipeId: String): String? = cleanImageKey(recipeDao.getImageKey(recipeId))

    override suspend fun downloadPhoto(recipeId: String, size: OfflinePhotos): Either<Unit, ByteArray?> {
        val host = session.getServerAddress() ?: return Unit.left()
        val imageSize = if (size == OfflinePhotos.Smaller) RecipeImageSize.Thumbnail else RecipeImageSize.Original
        return try {
            val response = httpClient.get(recipeImageUrl(host, recipeId, photoKey(recipeId), imageSize))
            when {
                response.status == HttpStatusCode.NotFound -> null.right()
                response.status.isSuccess() -> response.readRawBytes().right()
                else -> Unit.left()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Unit.left()
        }
    }
}
