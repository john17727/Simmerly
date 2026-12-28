package dev.juanrincon.opensimmer.cookbooks.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.cookbooks.data.remote.dto.CookbookDto
import dev.juanrincon.opensimmer.cookbooks.data.remote.dto.CookbookInDto
import dev.juanrincon.opensimmer.cookbooks.data.remote.dto.CookbookUpdateDto
import dev.juanrincon.opensimmer.cookbooks.data.remote.dto.CoverRecipeDto
import dev.juanrincon.opensimmer.cookbooks.data.remote.dto.SelfGroupSlugDto
import dev.juanrincon.opensimmer.cookbooks.data.remote.dto.SelfHouseholdIdDto
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import dev.juanrincon.opensimmer.core.data.remote.dto.ItemListDto
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody

/** `/api/households/cookbooks` (Mealie v3.33). */
internal class CookbookNetworkClient(private val client: HttpClient) {

    /** Every cookbook in the group, each with its household. */
    suspend fun getAll(): Either<DataError.NetworkError<Unit>, ItemListDto<CookbookDto>> =
        arrowNetworkHandler {
            client.get("/api/households/cookbooks") {
                parameter("page", 1)
                parameter("perPage", -1)
            }
        }

    suspend fun create(body: CookbookInDto): Either<DataError.NetworkError<Unit>, CookbookDto> =
        arrowNetworkHandler { client.post("/api/households/cookbooks") { setBody(body) } }

    suspend fun update(id: String, body: CookbookInDto): Either<DataError.NetworkError<Unit>, CookbookDto> =
        arrowNetworkHandler { client.put("/api/households/cookbooks/$id") { setBody(body) } }

    /** Returns the deleted cookbook, which is ignored. */
    suspend fun delete(id: String): Either<DataError.NetworkError<Unit>, CookbookDto> =
        arrowNetworkHandler { client.delete("/api/households/cookbooks/$id") }

    /** Saves several at once; used for new positions after a reorder. */
    suspend fun updateMany(
        body: List<CookbookUpdateDto>,
    ): Either<DataError.NetworkError<Unit>, List<CookbookDto>> =
        arrowNetworkHandler { client.put("/api/households/cookbooks") { setBody(body) } }

    /** The cookbook's recipe count and first four recipes, for its cover. */
    suspend fun getCover(id: String): Either<DataError.NetworkError<Unit>, ItemListDto<CoverRecipeDto>> =
        arrowNetworkHandler {
            client.get("/api/recipes") {
                parameter("cookbook", id)
                parameter("page", 1)
                parameter("perPage", COVER_SIZE)
            }
        }

    suspend fun getSelfHousehold(): Either<DataError.NetworkError<Unit>, SelfHouseholdIdDto> =
        arrowNetworkHandler { client.get("/api/households/self") }

    suspend fun getSelfGroup(): Either<DataError.NetworkError<Unit>, SelfGroupSlugDto> =
        arrowNetworkHandler { client.get("/api/groups/self") }

    companion object {
        const val COVER_SIZE = 4
    }
}
