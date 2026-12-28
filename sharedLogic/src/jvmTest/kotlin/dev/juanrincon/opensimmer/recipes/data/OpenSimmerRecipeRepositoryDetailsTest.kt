package dev.juanrincon.opensimmer.recipes.data

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.CacheTtl
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.initialload.FakeUserRepository
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClientTest
import dev.juanrincon.opensimmer.recipes.domain.LoadingResult
import dev.juanrincon.opensimmer.recipes.domain.model.IngredientSubstitution
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeDetail
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Instant

class OpenSimmerRecipeRepositoryDetailsTest {

    private class FakeClock(var now: Instant) : Clock {
        override fun now(): Instant = now
    }

    private val start = Instant.fromEpochSeconds(1_000_000)
    private lateinit var db: OpenSimmerDatabase
    private lateinit var clock: FakeClock
    private lateinit var repository: OpenSimmerRecipeRepository
    private var detailRequests = 0
    private var detailJson = RecipeNetworkClientTest.RECIPE_DETAIL_JSON

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
        clock = FakeClock(start)
        val engine = MockEngine { request ->
            if (request.url.encodedPath.startsWith("/api/recipes/")) detailRequests++
            respond(
                content = detailJson,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }
        val client = RecipeNetworkClient(HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            defaultRequest { contentType(ContentType.Application.Json) }
        })
        repository = OpenSimmerRecipeRepository(
            networkClient = client,
            database = db,
            sessionDataStore = FakeSessionDataStore(),
            userRepository = FakeUserRepository(),
            freshness = Freshness(db.cacheMetadataDao(), clock),
        )
    }

    @AfterTest
    fun tearDown() {
        runBlocking { repository.reset() }
        db.close()
    }

    /** Collects until the first loaded emission and returns every result seen before it. */
    private suspend fun results(id: String = "recipe-1"): List<LoadingResult<*>> {
        val seen = mutableListOf<LoadingResult<*>>()
        repository.recipeDetails(id).test {
            while (true) {
                val result = awaitItem().getOrNull() ?: continue
                seen += result
                if (result is LoadingResult.Loaded) break
            }
            cancelAndIgnoreRemainingEvents()
        }
        return seen
    }

    @Test
    fun uncachedRecipeIsFetchedWithALoadingState() = runTest {
        val seen = results()
        assertThat(seen.first()).isEqualTo(LoadingResult.Loading)
        assertThat(detailRequests).isEqualTo(1)
    }

    @Test
    fun cachedRecipeWithinTheTtlIsNotRefetched() = runTest {
        results()
        val seen = results()
        assertThat(seen.single()).isInstanceOf<LoadingResult.Loaded<*>>()
        assertThat(detailRequests).isEqualTo(1)
    }

    @Test
    fun staleCachedRecipeShowsCachedDataAndRefetches() = runTest {
        results()
        clock.now = start + CacheTtl.RECIPE_DETAIL

        repository.recipeDetails("recipe-1").test {
            val seen = mutableListOf<LoadingResult<*>>()
            while (!(seen.any { it == LoadingResult.RefreshComplete } && seen.any { it is LoadingResult.Loaded<*> })) {
                awaitItem().getOrNull()?.let { seen += it }
            }
            assertThat(seen.any { it == LoadingResult.Refreshing }).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(detailRequests).isEqualTo(2)
    }

    @Test
    fun anImportedRecipeIsStoredUnderItsIdAndCountsAsFresh() = runTest {
        val imported = repository.addBySlug("test-recipe").getOrNull()

        assertThat(imported?.id).isEqualTo("recipe-1")
        assertThat(imported?.name).isEqualTo("Test Recipe")
        // Opening it right after the import shows the stored copy without asking again.
        assertThat(results().single()).isInstanceOf<LoadingResult.Loaded<*>>()
        assertThat(detailRequests).isEqualTo(1)
    }

    @Test
    fun substitutionsAndLinkedRecipesAreKeptOnTheDevice() = runTest {
        detailJson = detailJson.replace(
            "\"recipeIngredient\": []",
            """"recipeIngredient": [
                {"quantity": 2.0, "unit": null, "food": null, "note": "cilantro", "display": "2 cilantro", "title": null,
                 "originalText": null, "referenceId": "ref-1", "substitutions": [
                    {"substituteFoodId": "food-2", "note": null, "substituteFood": {"id": "food-2", "name": "Parsley", "pluralName": null}},
                    {"substituteFoodId": null, "note": "any soft herb", "substituteFood": null}]},
                {"quantity": 0.0, "unit": null, "food": null, "note": "", "display": "", "title": null,
                 "originalText": null, "referenceId": "ref-2", "referencedRecipe": {"id": "recipe-2", "name": "Pizza Dough"}}
            ]""",
        )

        val ingredients = ((results().last() as LoadingResult.Loaded<*>).data as RecipeDetail).ingredients.associateBy { it.referenceId }

        assertThat(ingredients["ref-1"]?.substitutions).isEqualTo(
            listOf(IngredientSubstitution("food-2", "Parsley", ""), IngredientSubstitution(null, null, "any soft herb"))
        )
        // A server too old to send the field leaves it unknown rather than empty.
        assertThat(ingredients["ref-2"]?.substitutions).isNull()
        assertThat(ingredients["ref-2"]?.linkedRecipe).isEqualTo("Pizza Dough")
    }

    @Test
    fun explicitRefreshRefetchesEvenWhileTheCachedCopyIsFresh() = runTest {
        results()
        assertThat(detailRequests).isEqualTo(1)

        val result = repository.refreshRecipe("recipe-1")

        assertThat(result.isRight()).isTrue()
        assertThat(detailRequests).isEqualTo(2)
    }

    @Test
    fun explicitRefreshMakesTheCopyFreshForTheNextOpen() = runTest {
        // Stale first, so opening would refetch...
        results()
        clock.now = start + CacheTtl.RECIPE_DETAIL
        repository.refreshRecipe("recipe-1")
        val requestsAfterRefresh = detailRequests

        // ...but the explicit refresh just synced it, so opening does not.
        results()

        assertThat(detailRequests).isEqualTo(requestsAfterRefresh)
    }
}
