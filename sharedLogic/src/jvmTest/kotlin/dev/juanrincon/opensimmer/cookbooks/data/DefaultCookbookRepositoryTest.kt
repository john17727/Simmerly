package dev.juanrincon.opensimmer.cookbooks.data

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.cookbooks.data.remote.CookbookNetworkClient
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookError
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.initialload.FakeUserRepository
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class DefaultCookbookRepositoryTest {

    private lateinit var db: OpenSimmerDatabase
    private lateinit var repository: DefaultCookbookRepository
    /** Another repository over the same database, as after the app restarts. */
    private lateinit var newRepository: () -> DefaultCookbookRepository
    private val requests = mutableListOf<Pair<HttpRequestData, String?>>()

    private var listBody = cookbooks(
        cookbook("mine", household = "h1", position = 1, filter = TAGS_FILTER),
        cookbook("other", household = "h2", position = 1),
    )
    private var writeStatus = HttpStatusCode.OK
    private var readStatus = HttpStatusCode.OK

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
        val engine = MockEngine { request ->
            val body = (request.body as? TextContent)?.text
            requests += request to body
            val path = request.url.encodedPath
            val [status, content] = when {
                path.endsWith("/households/self") -> HttpStatusCode.OK to """{"id": "h1"}"""
                path.endsWith("/api/recipes") -> HttpStatusCode.OK to
                    """{"page":1,"per_page":4,"total":7,"total_pages":2,"next":null,"previous":null,
                       "items":[{"id":"r1"},{"id":"r2"}]}"""
                request.method == HttpMethod.Get -> readStatus to listBody
                request.method == HttpMethod.Put && path.endsWith("/cookbooks") -> writeStatus to "[]"
                else -> writeStatus to cookbook("new", household = "h1", position = 2)
            }
            respond(content, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
        val client = CookbookNetworkClient(HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            defaultRequest { contentType(ContentType.Application.Json) }
        })
        val session = FakeSessionDataStore().apply { serverAddress = "https://mealie.test" }
        newRepository = {
            DefaultCookbookRepository(client, db, session, FakeUserRepository(), Freshness(db.cacheMetadataDao()))
        }
        repository = newRepository()
    }

    private fun deletes() = requests.count { it.first.method == HttpMethod.Delete }

    @AfterTest
    fun tearDown() = db.close()

    @Test
    fun refreshStoresEveryCookbookWithItsHouseholdAndCover() = runTest {
        repository.refresh(force = true)
        val stored = repository.observeCookbooks().first()
        assertThat(stored.map { it.id }).containsExactly("mine", "other")
        val mine = stored.first()
        assertThat(mine.isMine).isTrue()
        assertThat(stored.last().isMine).isFalse()
        assertThat(mine.total).isEqualTo(7)
        assertThat(mine.coverImages.size).isEqualTo(2)
        assertThat(mine.filters?.tags?.ids).isEqualTo(setOf("t1"))
    }

    @Test
    fun aCookbookWithAnOrAcrossFiltersIsAdvanced() = runTest {
        listBody = cookbooks(cookbook("adv", household = "h1", position = 1, filter = OR_FILTER))
        repository.refresh(force = true)
        assertThat(repository.observeCookbooks().first().single().isAdvanced).isTrue()
    }

    @Test
    fun aFreshListIsNotFetchedAgain() = runTest {
        repository.refresh(force = true)
        val count = requests.size
        repository.refresh()
        assertThat(requests.size).isEqualTo(count)
    }

    @Test
    fun createSavesTheFilterLastOnTheShelfAndMarksItNew() = runTest {
        repository.refresh(force = true)
        val created = repository.create("Quick", "", RecipeFilters(readyIn = ReadyIn.Within30), public = false)
        assertThat(created.getOrNull()?.isNew).isEqualTo(true)
        val post = requests.first { it.first.method == HttpMethod.Post }.second!!
        assertThat(post.contains(""""queryFilterString":"total_time_seconds <= 1800"""")).isTrue()
        assertThat(post.contains(""""position":2""")).isTrue()
    }

    @Test
    fun aFailedEditRollsBack() = runTest {
        repository.refresh(force = true)
        writeStatus = HttpStatusCode.InternalServerError
        val result = repository.update("mine", "Renamed", "", public = false)
        assertThat(result.leftOrNull()).isEqualTo(CookbookError.Network)
        assertThat(repository.observeCookbook("mine").first()?.name).isEqualTo("Book mine")
    }

    @Test
    fun anotherHouseholdsCookbookCannotBeEdited() = runTest {
        repository.refresh(force = true)
        assertThat(repository.update("other", "x", "", false).leftOrNull()).isEqualTo(CookbookError.NotEditable)
    }

    @Test
    fun deleteHidesAtOnceAndUndoBringsItBack() = runTest {
        repository.refresh(force = true)
        repository.markDeleted("mine")
        assertThat(repository.observeCookbook("mine").first()).isNull()
        repository.undoDelete("mine")
        assertThat(repository.observeCookbook("mine").first()).isNotNull()
    }

    @Test
    fun aFailedDeleteBringsItBack() = runTest {
        repository.refresh(force = true)
        repository.markDeleted("mine")
        writeStatus = HttpStatusCode.InternalServerError
        assertThat(repository.commitDelete("mine").isLeft()).isTrue()
        assertThat(repository.observeCookbook("mine").first()).isNotNull()
    }

    @Test
    fun aDeleteCutShortByARestartIsSentOnTheNextRefresh() = runTest {
        repository.refresh(force = true)
        repository.markDeleted("mine")
        repository = newRepository()
        // Not forced, and the list is still fresh: the delete goes out anyway.
        repository.refresh()
        assertThat(deletes()).isEqualTo(1)
        // The server's list was read before the delete took hold: it stays gone.
        assertThat(repository.observeCookbooks().first().map { it.id }).containsExactly("other")
    }

    @Test
    fun aDeleteWhoseCommitNeverRanIsSentOnTheNextRefresh() = runTest {
        repository.refresh(force = true)
        repository.markDeleted("mine")
        repository.endUndo("mine")
        repository.refresh()
        assertThat(deletes()).isEqualTo(1)
    }

    @Test
    fun aRefreshLeavesADeleteThatCanStillBeUndone() = runTest {
        repository.refresh(force = true)
        repository.markDeleted("mine")
        repository.refresh(force = true)
        assertThat(deletes()).isEqualTo(0)
        assertThat(repository.observeCookbook("mine").first()).isNull()
        repository.undoDelete("mine")
        assertThat(repository.observeCookbook("mine").first()).isNotNull()
    }

    @Test
    fun anUnsentDeleteTheServerRefusesBringsItBack() = runTest {
        repository.refresh(force = true)
        repository.markDeleted("mine")
        writeStatus = HttpStatusCode.Forbidden
        repository = newRepository()
        repository.refresh()
        assertThat(repository.observeCookbook("mine").first()).isNotNull()
    }

    @Test
    fun anUnsentDeleteWaitsWhileTheServerIsUnreachable() = runTest {
        repository.refresh(force = true)
        repository.markDeleted("mine")
        writeStatus = HttpStatusCode.ServiceUnavailable
        readStatus = HttpStatusCode.ServiceUnavailable
        repository = newRepository()
        assertThat(repository.refresh().isLeft()).isTrue()
        assertThat(repository.observeCookbook("mine").first()).isNull()
        writeStatus = HttpStatusCode.OK
        readStatus = HttpStatusCode.OK
        repository.refresh()
        assertThat(deletes()).isEqualTo(2)
        assertThat(repository.observeCookbook("mine").first()).isNull()
    }

    @Test
    fun aCookbookDeletedOnAnotherDeviceGoesOnRefresh() = runTest {
        repository.refresh(force = true)
        listBody = cookbooks(cookbook("other", household = "h2", position = 1))
        repository.refresh(force = true)
        assertThat(repository.observeCookbooks().first().map { it.id }).containsExactly("other")
    }

    @Test
    fun aFailedReorderRestoresThePositions() = runTest {
        listBody = cookbooks(
            cookbook("a", household = "h1", position = 1),
            cookbook("b", household = "h1", position = 2),
        )
        repository.refresh(force = true)
        writeStatus = HttpStatusCode.InternalServerError
        repository.reorder(listOf("b", "a"))
        assertThat(repository.observeCookbooks().first().map { it.id }).containsExactly("a", "b")
        writeStatus = HttpStatusCode.OK
        repository.reorder(listOf("b", "a"))
        assertThat(repository.observeCookbooks().first().map { it.id }).containsExactly("b", "a")
    }

    private companion object {
        const val TAGS_FILTER = """{"parts":[{"attributeName":"tags.id","relationalOperator":"IN","value":["t1"]}]}"""
        const val OR_FILTER = """{"parts":[
            {"attributeName":"tags.id","relationalOperator":"IN","value":["t1"]},
            {"logicalOperator":"OR","attributeName":"rating","relationalOperator":">=","value":"5"}]}"""

        fun cookbook(id: String, household: String, position: Int, filter: String = """{"parts":[]}""") = """
            {"id":"$id","name":"Book $id","description":"","slug":"$id","position":$position,
             "public":false,"queryFilterString":"x","groupId":"g1","householdId":"$household",
             "queryFilter":$filter,"household":{"id":"$household","name":"House $household"}}
        """.trimIndent()

        fun cookbooks(vararg items: String) = """
            {"page":1,"per_page":-1,"total":${items.size},"total_pages":1,"next":null,"previous":null,
             "items":[${items.joinToString()}]}
        """.trimIndent()
    }
}
