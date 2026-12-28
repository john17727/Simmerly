package dev.juanrincon.opensimmer.recipes.data.query

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import dev.juanrincon.opensimmer.core.data.remote.dto.ItemListDto
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

internal class DefaultOrganizerRepository(
    private val database: OpenSimmerDatabase,
    private val client: HttpClient,
) : OrganizerRepository {

    override fun observeCategories(): Flow<List<Organizer>> =
        database.categoryDao().observeAll().map { list -> list.map { Organizer(it.id, it.name) } }

    override fun observeTags(): Flow<List<Organizer>> =
        database.tagDao().observeAll().map { list -> list.map { Organizer(it.id, it.name) } }

    override fun observeTools(): Flow<List<Organizer>> =
        database.toolDao().observeAll().map { list -> list.map { Organizer(it.id, it.name) } }

    override suspend fun searchFoods(query: String): Either<Unit, List<Organizer>> {
        val result: Either<DataError.NetworkError<Unit>, ItemListDto<FoodNameDto>> = arrowNetworkHandler {
            client.get("/api/foods") {
                parameter("search", query)
                parameter("orderBy", "name")
                parameter("orderDirection", "asc")
                parameter("page", 1)
                parameter("perPage", FOOD_RESULTS)
            }
        }
        return result.map { page -> page.items.map { Organizer(it.id, it.name) } }.mapLeft { }
    }

    @Serializable
    private data class FoodNameDto(val id: String, val name: String)

    private companion object {
        const val FOOD_RESULTS = 50
    }
}
