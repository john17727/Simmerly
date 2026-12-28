package dev.juanrincon.opensimmer.recipes.share.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.cookbooks.data.remote.dto.SelfGroupSlugDto
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandlerNoContent
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.serialization.Serializable

@Serializable
internal data class ShareTokenDto(
    val id: String,
    val expiresAt: String,
    val createdAt: String? = null,
)

/** [expiresAt] is an ISO-8601 instant in UTC. */
@Serializable
internal data class ShareTokenCreateDto(
    val recipeId: String,
    val expiresAt: String,
)

internal class RecipeShareNetworkClient(private val client: HttpClient) {

    /** Every link to the recipe made in this group, expired ones included. */
    suspend fun getTokens(recipeId: String): Either<DataError.NetworkError<Unit>, List<ShareTokenDto>> =
        arrowNetworkHandler {
            client.get("/api/shared/recipes") { parameter("recipe_id", recipeId) }
        }

    suspend fun createToken(body: ShareTokenCreateDto): Either<DataError.NetworkError<Unit>, ShareTokenDto> =
        arrowNetworkHandler { client.post("/api/shared/recipes") { setBody(body) } }

    suspend fun deleteToken(id: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent { client.delete("/api/shared/recipes/$id") }

    suspend fun getSelfGroup(): Either<DataError.NetworkError<Unit>, SelfGroupSlugDto> =
        arrowNetworkHandler { client.get("/api/groups/self") }
}
