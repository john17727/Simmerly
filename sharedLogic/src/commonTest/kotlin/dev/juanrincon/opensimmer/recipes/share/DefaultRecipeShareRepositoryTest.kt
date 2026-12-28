package dev.juanrincon.opensimmer.recipes.share

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.share.data.DefaultRecipeShareRepository
import dev.juanrincon.opensimmer.recipes.share.data.remote.RecipeShareNetworkClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Instant

class DefaultRecipeShareRepositoryTest {

    private val requests = mutableListOf<String>()
    private var tokens = "[]"
    private var groupStatus = HttpStatusCode.OK

    private val repository = DefaultRecipeShareRepository(
        networkClient = RecipeShareNetworkClient(HttpClient(MockEngine { request ->
            val path = request.url.encodedPath
            requests += "${request.method.value} ${request.url.encodedPathAndQuery} ${request.body.toByteArray().decodeToString()}".trim()
            val [content, status] = when {
                path == "/api/groups/self" -> """{"slug":"home","name":"Home"}""" to groupStatus
                request.method.value == "POST" ->
                    """{"id":"new","recipeId":"r","groupId":"g","expiresAt":"2027-01-23T04:59:59Z","createdAt":"2026-12-23T12:00:00Z"}""" to HttpStatusCode.Created
                request.method.value == "DELETE" -> "null" to HttpStatusCode.OK
                else -> tokens to HttpStatusCode.OK
            }
            respond(content, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            defaultRequest { contentType(ContentType.Application.Json) }
        }),
        sessionDataStore = FakeSessionDataStore().apply { serverAddress = "https://mealie.example.com/" },
        clock = object : Clock {
            override fun now() = Instant.parse("2026-12-23T12:00:00Z")
        },
        zone = { TimeZoneContext.System.get("UTC-5") },
    )

    @Test
    fun listsWorkingLinksNewestFirst() = runTest {
        tokens = """[
            {"id":"old","expiresAt":"2026-12-23T11:59:59Z","createdAt":"2026-12-20T00:00:00Z"},
            {"id":"a","expiresAt":"2027-01-01T00:00:00","createdAt":"2026-12-01T00:00:00"},
            {"id":"b","expiresAt":"2027-01-01T00:00:00+00:00","createdAt":"2026-12-02T00:00:00+00:00"}
        ]"""

        val links = repository.links("recipe-1").getOrNull().orEmpty()

        assertThat(links.map { it.url }).containsExactly(
            "https://mealie.example.com/g/home/shared/r/b",
            "https://mealie.example.com/g/home/shared/r/a",
        )
        assertThat(requests.first()).isEqualTo("GET /api/shared/recipes?recipe_id=recipe-1")
    }

    @Test
    fun aLinkWorksThroughTheEndOfTheChosenDayHere() = runTest {
        val link = repository.create("recipe-1", LocalDate(2027, 1, 22)).getOrNull()

        assertThat(link?.url).isEqualTo("https://mealie.example.com/g/home/shared/r/new")
        assertThat(requests.last())
            .isEqualTo("""POST /api/shared/recipes {"recipeId":"recipe-1","expiresAt":"2027-01-23T04:59:59Z"}""")
    }

    @Test
    fun noLinkIsMadeWhenItsAddressCantBeWorkedOut() = runTest {
        groupStatus = HttpStatusCode.InternalServerError

        assertThat(repository.create("recipe-1", LocalDate(2027, 1, 22)).leftOrNull()).isEqualTo(RecipesError.FetchError)
        assertThat(requests).containsExactly("GET /api/groups/self")
    }

    @Test
    fun turnsALinkOff() = runTest {
        assertThat(repository.turnOff("a").isRight()).isTrue()
        assertThat(requests).containsExactly("DELETE /api/shared/recipes/a")
    }
}
