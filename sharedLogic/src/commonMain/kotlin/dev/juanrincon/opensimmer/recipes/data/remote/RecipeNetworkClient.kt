package dev.juanrincon.opensimmer.recipes.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandlerNoContent
import dev.juanrincon.opensimmer.core.data.remote.dto.ItemListDto
import dev.juanrincon.opensimmer.recipes.data.query.RecipeQueryParams
import dev.juanrincon.opensimmer.recipes.data.remote.dto.CommentDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeDetailDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeSummaryDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeTimelineEventOutDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.UserRatingsDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.outgoing.NewCommentDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.outgoing.RecipeDuplicateDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.outgoing.RecipeLastMadeDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.outgoing.RecipePatchDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.outgoing.RecipeTimelineEventInDto
import dev.juanrincon.opensimmer.recipes.data.remote.dto.outgoing.UserRatingUpdateDto
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlin.time.Instant

internal class RecipeNetworkClient(private val client: HttpClient) {
    suspend fun getRecipes(
        next: String?,
        requireTags: Boolean = false
    ): Either<DataError.NetworkError<Unit>, ItemListDto<RecipeSummaryDto>> = arrowNetworkHandler {
        if (next != null) {
           client.get("api/$next") {
               parameter("requireAllTags", requireTags)
           }
        } else {
            client.get("/api/recipes") {
                parameter("page", 1)
                parameter("perPage", 50)
                parameter("requireAllTags", requireTags)
            }
        }
    }

    /**
     * One page of a filtered, sorted or cookbook-scoped list. Unrated and never-made recipes sort
     * last whichever way the list runs (`orderByNullPosition=last`).
     */
    suspend fun getRecipePage(
        params: RecipeQueryParams,
        page: Int,
        perPage: Int,
    ): Either<DataError.NetworkError<Unit>, ItemListDto<RecipeSummaryDto>> = arrowNetworkHandler {
        client.get("/api/recipes") {
            parameter("page", page)
            parameter("perPage", perPage)
            parameter("orderBy", params.orderBy)
            parameter("orderDirection", params.orderDirection)
            parameter("orderByNullPosition", "last")
            params.paginationSeed?.let { parameter("paginationSeed", it) }
            params.queryFilter?.let { parameter("queryFilter", it) }
            params.cookbook?.let { parameter("cookbook", it) }
            params.search?.let { parameter("search", it) }
        }
    }

    suspend fun getRecipe(
        slug: String
    ): Either<DataError.NetworkError<Unit>, RecipeDetailDto> = arrowNetworkHandler {
        client.get("/api/recipes/$slug")
    }

    suspend fun patchRecipe(
        slug: String,
        recipe: RecipePatchDto
    ): Either<DataError.NetworkError<Unit>, RecipeDetailDto> = arrowNetworkHandler {
        client.patch("/api/recipes/$slug") {
            setBody(recipe)
        }
    }

    suspend fun addComment(
        recipeId: String,
        comment: String
    ): Either<DataError.NetworkError<Unit>, CommentDto> = arrowNetworkHandler {
        client.post("/api/comments") {
            setBody(NewCommentDto(recipeId, comment))
        }
    }

    /** The spec declares this endpoint's success response as an empty body — unverified against a
     * live instance (see the Cook Mode ratings plan's Known Risks). If that turns out wrong,
     * swap [arrowNetworkHandlerNoContent] for [arrowNetworkHandler] with the real response DTO. */
    suspend fun setRating(
        userId: String,
        slug: String,
        rating: Double?
    ): Either<DataError.NetworkError<Unit>, Unit> = arrowNetworkHandlerNoContent {
        client.post("/api/users/$userId/ratings/$slug") {
            setBody(UserRatingUpdateDto(rating))
        }
    }

    /** `GET /api/users/self/ratings`: every recipe the user has rated or favorited. */
    suspend fun getSelfRatings(): Either<DataError.NetworkError<Unit>, UserRatingsDto> =
        arrowNetworkHandler { client.get("/api/users/self/ratings") }

    /** `POST /api/users/{id}/favorites/{slug}`. The response body is unused, so it goes through the
     * no-content path like [setRating]. */
    suspend fun addFavorite(
        userId: String,
        slug: String
    ): Either<DataError.NetworkError<Unit>, Unit> = arrowNetworkHandlerNoContent {
        client.post("/api/users/$userId/favorites/$slug")
    }

    /** `DELETE /api/users/{id}/favorites/{slug}`. */
    suspend fun removeFavorite(
        userId: String,
        slug: String
    ): Either<DataError.NetworkError<Unit>, Unit> = arrowNetworkHandlerNoContent {
        client.delete("/api/users/$userId/favorites/$slug")
    }

    /** `DELETE /api/recipes/{slug}`. The body, if any, is ignored. */
    suspend fun deleteRecipe(slug: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent { client.delete("/api/recipes/$slug") }

    /** `POST /api/recipes/{slug}/duplicate`. Returns the copy; Mealie numbers its name if it's taken. */
    suspend fun duplicateRecipe(
        slug: String,
        name: String
    ): Either<DataError.NetworkError<Unit>, RecipeDetailDto> = arrowNetworkHandler {
        client.post("/api/recipes/$slug/duplicate") {
            setBody(RecipeDuplicateDto(name))
        }
    }

    /** `DELETE /api/recipes/timeline/events/{id}`. */
    suspend fun deleteTimelineEvent(id: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent { client.delete("/api/recipes/timeline/events/$id") }

    /** Despite the spec declaring an empty response, this endpoint actually returns the full
     * recipe object — confirmed against a live instance — so it's decoded exactly like
     * [patchRecipe]/[getRecipe] rather than through the no-content path. A null [timestamp] puts
     * the recipe back to never made. */
    suspend fun updateLastMade(
        slug: String,
        timestamp: Instant?
    ): Either<DataError.NetworkError<Unit>, RecipeDetailDto> = arrowNetworkHandler {
        client.patch("/api/recipes/$slug/last-made") {
            setBody(RecipeLastMadeDto(timestamp?.toString()))
        }
    }

    /**
     * Confirmed against a live instance to return the full [RecipeTimelineEventOutDto], matching
     * its declared `201` schema.
     *
     * Mirrors the exact body Mealie's own UI sends — `recipeId`, `subject`, `eventType`,
     * `eventMessage`, `timestamp` — deliberately omitting `userId` (the server attributes the
     * event from the auth token) and `image` (the server defaults it).
     */
    suspend fun createTimelineEvent(
        recipeId: String,
        subject: String,
        eventMessage: String?,
        timestamp: Instant
    ): Either<DataError.NetworkError<Unit>, RecipeTimelineEventOutDto> = arrowNetworkHandler {
        client.post("/api/recipes/timeline/events") {
            setBody(
                RecipeTimelineEventInDto(
                    recipeId = recipeId,
                    subject = subject,
                    eventType = "comment",
                    eventMessage = eventMessage,
                    timestamp = timestamp.toString()
                )
            )
        }
    }
}