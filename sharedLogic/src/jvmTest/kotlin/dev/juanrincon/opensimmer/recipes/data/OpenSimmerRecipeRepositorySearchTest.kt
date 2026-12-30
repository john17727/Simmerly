package dev.juanrincon.opensimmer.recipes.data

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.initialload.FakeUserRepository
import dev.juanrincon.opensimmer.recipes.data.query.RecipeQuerySyncerTest
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

/** Looking recipes up on the server. */
class OpenSimmerRecipeRepositorySearchTest {

    private lateinit var db: OpenSimmerDatabase
    private lateinit var repository: OpenSimmerRecipeRepository
    private lateinit var request: Url
    private var status = HttpStatusCode.OK

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
        val client = RecipeNetworkClient(HttpClient(MockEngine {
            request = it.url
            val body = RecipeQuerySyncerTest.page(RecipeQuerySyncerTest.recipe("b"), RecipeQuerySyncerTest.recipe("a"))
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        })
        repository = OpenSimmerRecipeRepository(
            client, db, FakeSessionDataStore(), FakeUserRepository(), Freshness(db.cacheMetadataDao()),
        )
    }

    @AfterTest
    fun tearDown() {
        runBlocking { repository.reset() }
        db.close()
    }

    @Test
    fun whatTheServerFindsIsSavedAndComesBackInItsOrder() = runTest {
        assertThat(repository.searchRecipes("lemon").getOrNull()!!).containsExactly("b", "a")
        assertThat(repository.observeAllRecipes().first().map { it.id }.sorted()).containsExactly("a", "b")
        assertThat(request.parameters["search"]).isEqualTo("lemon")
        // Any order asked for would replace the best matches first.
        assertThat(request.parameters["orderBy"]).isNull()
    }

    @Test
    fun aFailedRequestIsAFailure() = runTest {
        status = HttpStatusCode.InternalServerError
        assertThat(repository.searchRecipes("lemon").isLeft()).isTrue()
    }
}
