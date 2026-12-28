package dev.juanrincon.opensimmer.recipes.data

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.core.aRecipeEntity
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.CacheTtl
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.initialload.FakeUserRepository
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClientTest
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeMade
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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Instant

/** Marking a recipe as made, taking that back, and duplicating a recipe. */
class OpenSimmerRecipeRepositoryMadeAndDuplicateTest {

    private val now = Instant.parse("2026-12-23T18:00:00Z")
    private val earlier = Instant.parse("2026-11-01T18:00:00Z")
    private lateinit var db: OpenSimmerDatabase
    private lateinit var repository: OpenSimmerRecipeRepository
    private lateinit var freshness: Freshness

    /** "METHOD path body", in order. */
    private val requests = mutableListOf<String>()

    /** Requests whose path ends with one of these fail. */
    private val failing = mutableSetOf<String>()

    private fun recipeJson(vararg changes: Pair<String, String?>): String {
        val recipe = Json.parseToJsonElement(RecipeNetworkClientTest.RECIPE_DETAIL_JSON).jsonObject
        return JsonObject(recipe + changes.associate { it.first to JsonPrimitive(it.second) }).toString()
    }

    private val eventJson = """{"id":"event-7","recipeId":"recipe-1","userId":"user-1","subject":"Cooked",
        "eventType":"comment","timestamp":"2026-12-23T18:00:00Z","groupId":"g","householdId":"h",
        "createdAt":"2026-12-23T18:00:00Z","updatedAt":"2026-12-23T18:00:00Z"}"""

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
        freshness = Freshness(db.cacheMetadataDao())
        val client = RecipeNetworkClient(HttpClient(MockEngine { req ->
            val path = req.url.encodedPath
            val body = req.body.toByteArray().decodeToString()
            requests += "${req.method.value} $path $body".trim()
            val content = when {
                path.endsWith("/last-made") -> recipeJson(
                    "id" to "recipe-1",
                    "slug" to "tacos",
                    "lastMade" to Json.parseToJsonElement(body).jsonObject["timestamp"]!!.jsonPrimitive.let {
                        if (it.isString) it.content else null
                    },
                )
                path.endsWith("/duplicate") -> recipeJson("id" to "copy-1", "slug" to "tacos-copy", "name" to "Tacos (copy)")
                path.endsWith("/events") -> eventJson
                else -> "{}"
            }
            val status = if (failing.any { path.endsWith(it) }) HttpStatusCode.InternalServerError else HttpStatusCode.OK
            respond(content, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            defaultRequest { contentType(ContentType.Application.Json) }
        })
        repository = OpenSimmerRecipeRepository(
            networkClient = client,
            database = db,
            sessionDataStore = FakeSessionDataStore(),
            userRepository = FakeUserRepository(),
            freshness = freshness,
        )
    }

    @AfterTest
    fun tearDown() {
        runBlocking { repository.reset() }
        db.close()
    }

    private suspend fun seedRecipe(lastMade: Instant? = null) =
        db.recipeDao().upsert(aRecipeEntity(id = "recipe-1", slug = "tacos").copy(lastMade = lastMade))

    @Test
    fun markingMadeReturnsTheEventAndTheEarlierDate() = runTest {
        seedRecipe(lastMade = earlier)
        freshness.markSynced(CacheKeys.recipeTimeline("recipe-1"))

        val result = repository.recordRecipeMade("recipe-1", now, note = null)

        assertThat(result.getOrNull()).isEqualTo(RecipeMade("event-7", earlier))
        assertThat(db.recipeDao().getLastMade("recipe-1")).isEqualTo(now)
        assertThat(freshness.isStale(CacheKeys.recipeTimeline("recipe-1"), CacheTtl.RECIPE_TIMELINE)).isTrue()
    }

    @Test
    fun eitherRequestFailingIsAFailure() = runTest {
        for (path in listOf("/last-made", "/events")) {
            seedRecipe()
            failing.clear()
            failing += path
            assertThat(repository.recordRecipeMade("recipe-1", now, null).leftOrNull()).isEqualTo(RecipesError.UpdateError)
        }
    }

    @Test
    fun noTimelineEntryIsAddedWhenLastMadeFailsSoARetryAddsJustOne() = runTest {
        seedRecipe()
        failing += "/last-made"
        repository.recordRecipeMade("recipe-1", now, null)
        assertThat(requests.none { "/events" in it }).isTrue()

        failing.clear()
        assertThat(repository.recordRecipeMade("recipe-1", now, null).isRight()).isTrue()
        assertThat(requests.count { "/events" in it }).isEqualTo(1)
    }

    @Test
    fun undoingTheFirstTimeSendsAnExplicitNull() = runTest {
        seedRecipe(lastMade = now)

        val result = repository.undoRecipeMade("recipe-1", RecipeMade("event-7", previousLastMade = null))

        assertThat(result.isRight()).isTrue()
        assertThat(requests).containsExactly(
            "DELETE /api/recipes/timeline/events/event-7",
            """PATCH /api/recipes/tacos/last-made {"timestamp":null}""",
        )
        assertThat(db.recipeDao().getLastMade("recipe-1")).isNull()
    }

    @Test
    fun undoRestoresTheEarlierDateEvenWhenTheEventCantBeDeleted() = runTest {
        seedRecipe(lastMade = now)
        failing += "/event-7"

        val result = repository.undoRecipeMade("recipe-1", RecipeMade("event-7", earlier))

        assertThat(result.leftOrNull()).isEqualTo(RecipesError.UpdateError)
        assertThat(db.recipeDao().getLastMade("recipe-1")).isEqualTo(earlier)
    }

    @Test
    fun duplicatingSavesTheCopyBesideTheOriginal() = runTest {
        seedRecipe()

        val result = repository.duplicateRecipe("recipe-1", "Tacos (copy)")

        assertThat(result.getOrNull()).isEqualTo("copy-1")
        assertThat(requests).containsExactly("""POST /api/recipes/tacos/duplicate {"name":"Tacos (copy)"}""")
        assertThat(db.recipeDao().getSlug("copy-1")).isEqualTo("tacos-copy")
        assertThat(db.recipeDao().existsById("recipe-1")).isEqualTo(1)
    }

    @Test
    fun aFailedDuplicateSavesNothing() = runTest {
        seedRecipe()
        failing += "/duplicate"

        assertThat(repository.duplicateRecipe("recipe-1", "Mine").leftOrNull()).isEqualTo(RecipesError.UpdateError)
        assertThat(db.recipeDao().existsById("copy-1")).isEqualTo(0)
    }
}
