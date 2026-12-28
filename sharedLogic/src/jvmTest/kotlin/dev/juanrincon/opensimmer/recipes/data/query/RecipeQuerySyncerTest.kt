package dev.juanrincon.opensimmer.recipes.data.query

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.recipes.data.RecipeListSyncer
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerFilter
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

class RecipeQuerySyncerTest {

    private lateinit var db: OpenSimmerDatabase
    private lateinit var syncer: RecipeQuerySyncer
    private lateinit var client: RecipeNetworkClient
    private val requests = mutableListOf<Url>()

    /** Answers by page number; the list syncer's own requests get [listBody]. */
    private var pages: Map<Int, String> = emptyMap()
    private var listBody = page()
    private var status = HttpStatusCode.OK

    private val query = RecipeQuery(filters = RecipeFilters(tags = OrganizerFilter(setOf("t1"))))

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
        val engine = MockEngine { request ->
            requests += request.url
            val isRatings = request.url.encodedPath.endsWith("/users/self/ratings")
            val isQuery = request.url.parameters["orderBy"] != null
            val body = when {
                isRatings -> """{"ratings": []}"""
                isQuery -> pages[request.url.parameters["page"]?.toInt() ?: 1] ?: page()
                else -> listBody
            }
            respond(
                content = body,
                status = if (isQuery) status else HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        client = RecipeNetworkClient(HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            defaultRequest { contentType(ContentType.Application.Json) }
        })
        syncer = RecipeQuerySyncer(client, db, Freshness(db.cacheMetadataDao()), userId = { "user-1" })
    }

    @AfterTest
    fun tearDown() = db.close()

    private suspend fun storedIds(q: RecipeQuery = query) =
        db.recipeQueryDao().getPage(q.key(), 0, 500).map { it.recipe.id }

    @Test
    fun aRefreshStoresTheRecipesInTheServersOrder() = runTest {
        pages = mapOf(1 to page(recipe("b", tools = listOf("w1")), recipe("a"), next = "p2", total = 3))
        assertThat(syncer.sync(query).getOrNull()).isEqualTo(true)
        assertThat(storedIds()).containsExactly("b", "a")
        val meta = db.recipeQueryDao().getMeta(query.key())
        assertThat(meta?.nextPage).isEqualTo(2)
        assertThat(meta?.total).isEqualTo(3)
        // Tools are written with the summaries, for filtering on the device.
        assertThat(db.recipeQueryDao().getPage(query.key(), 0, 1).single().tools.map { it.id })
            .containsExactly("w1")
    }

    @Test
    fun theRequestCarriesTheQuery() = runTest {
        syncer.sync(query)
        val url = requests.last()
        assertThat(url.parameters["queryFilter"]).isEqualTo("""tags.id IN ["t1"]""")
        assertThat(url.parameters["orderBy"]).isEqualTo("created_at")
        assertThat(url.parameters["orderDirection"]).isEqualTo("desc")
        assertThat(url.parameters["orderByNullPosition"]).isEqualTo("last")
    }

    @Test
    fun aSecondPageAppendsAndTheLastPageEndsIt() = runTest {
        pages = mapOf(
            1 to page(recipe("a"), next = "p2"),
            2 to page(recipe("b"), next = null),
        )
        syncer.sync(query)
        assertThat(syncer.sync(query, page = 2).getOrNull()).isEqualTo(false)
        assertThat(storedIds()).containsExactly("a", "b")
        assertThat(syncer.nextPage(query)).isNull()
    }

    @Test
    fun aRefreshReplacesTheStoredResults() = runTest {
        pages = mapOf(1 to page(recipe("a"), recipe("b")))
        syncer.sync(query)
        pages = mapOf(1 to page(recipe("c")))
        syncer.sync(query)
        assertThat(storedIds()).containsExactly("c")
    }

    @Test
    fun aFailedRequestLeavesTheCacheAlone() = runTest {
        pages = mapOf(1 to page(recipe("a")))
        syncer.sync(query)
        status = HttpStatusCode.InternalServerError
        assertThat(syncer.sync(query).isLeft()).isTrue()
        assertThat(storedIds()).containsExactly("a")
    }

    @Test
    fun theLeastRecentlyUsedQueriesAreDropped() = runTest {
        pages = mapOf(1 to page(recipe("a")))
        val queries = (0..RecipeQuerySyncer.MAX_CACHED_QUERIES).map { RecipeQuery(search = "q$it") }
        queries.forEach { syncer.sync(it) }
        assertThat(db.recipeQueryDao().getMeta(queries.first().key())).isNull()
        assertThat(db.recipeQueryDao().getMeta(queries.last().key())).isNotNull()
        assertThat(syncer.hasResults(queries.first())).isFalse()
    }

    @Test
    fun aDroppedQueryNoLongerLooksFresh() = runTest {
        pages = mapOf(1 to page(recipe("a")))
        val freshness = Freshness(db.cacheMetadataDao())
        val queries = (0..RecipeQuerySyncer.MAX_CACHED_QUERIES).map { RecipeQuery(search = "q$it") }
        queries.forEach { syncer.sync(it) }
        assertThat(freshness.isStale(CacheKeys.recipeQuery(queries.first().key()), 15.minutes)).isTrue()
        assertThat(freshness.isStale(CacheKeys.recipeQuery(queries.last().key()), 15.minutes)).isFalse()
    }

    @Test
    fun thePlainListRefreshKeepsRecipesACachedQueryLists() = runTest {
        pages = mapOf(1 to page(recipe("deep")))
        syncer.sync(query)
        listBody = page(recipe("top"))
        RecipeListSyncer(client, db, Freshness(db.cacheMetadataDao())).sync(cursor = null)
        assertThat(storedIds()).containsExactly("deep")
        assertThat(db.recipeDao().getFilterableRecipes().map { it.recipe.id }).contains("top")
    }

    @Test
    fun countAsksForOneRecipeAndReadsTheTotal() = runTest {
        pages = mapOf(1 to page(recipe("a"), total = 42))
        assertThat(syncer.count(query)).isEqualTo(42)
        assertThat(requests.last().parameters["perPage"]).isEqualTo("1")
        status = HttpStatusCode.InternalServerError
        assertThat(syncer.count(query)).isNull()
    }

    private companion object {
        fun recipe(id: String, tools: List<String> = emptyList()) = """
            {
              "id": "$id", "userId": "u1", "householdId": "h1", "groupId": "g1",
              "name": "Recipe $id", "slug": "$id", "image": "",
              "recipeServings": 4.0, "recipeYieldQuantity": 4.0, "recipeYield": "",
              "totalTime": "30 minutes", "totalTimeSeconds": 1800, "description": "",
              "recipeCategory": [], "tags": [],
              "tools": [${tools.joinToString { """{"id":"$it","groupId":"g1","name":"$it","slug":"$it"}""" }}],
              "orgURL": "", "dateAdded": "2024-01-01",
              "dateUpdated": "2024-01-01T00:00:00Z",
              "createdAt": "2024-01-01T00:00:00Z",
              "updatedAt": "2024-01-01T00:00:00Z"
            }
        """.trimIndent()

        fun page(vararg recipes: String, next: String? = null, total: Int = recipes.size) = """
            {
              "page": 1, "per_page": 50, "total": $total, "total_pages": 1,
              "next": ${next?.let { "\"$it\"" } ?: "null"}, "previous": null,
              "items": [${recipes.joinToString()}]
            }
        """.trimIndent()
    }
}
