package dev.juanrincon.opensimmer.recipes.imports

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.auth.domain.AuthState
import dev.juanrincon.opensimmer.core.aRecipeEntity
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.utils.DeviceLanguage
import dev.juanrincon.opensimmer.initialload.domain.UserRepository
import dev.juanrincon.opensimmer.recipes.data.remote.RecipeNetworkClient
import dev.juanrincon.opensimmer.recipes.data.remote.dto.RecipeSummaryDto
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.imports.data.DefaultRecipeImporter
import dev.juanrincon.opensimmer.recipes.imports.data.ImportTimings
import dev.juanrincon.opensimmer.recipes.imports.data.ImportedRecipeStore
import dev.juanrincon.opensimmer.recipes.imports.data.remote.RecipeImportNetworkClient
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportFile
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportJob
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportedRecipe
import app.tracktion.core.domain.util.DataError
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.writeStringUtf8
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import dev.juanrincon.opensimmer.recipes.imports.data.local.RecipeImportDao
import dev.juanrincon.opensimmer.share.SharedImportFiles
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Runs in real time with short waits: the database and the HTTP engine use their own threads. */
class DefaultRecipeImporterTest {

    private lateinit var db: OpenSimmerDatabase
    private val session = FakeSessionDataStore()
    private val store = FakeStore()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val calls = java.util.Collections.synchronizedList(mutableListOf<String>())
    private val bodies = java.util.Collections.synchronizedList(mutableListOf<String>())

    @Volatile private var online = true
    @Volatile private var recipes: List<String> = emptyList()
    @Volatile private var onCreate: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData =
        { events(done("soup")) }
    @Volatile private var report: () -> String = { "{}" }
    private var lastFilter: String? = null

    private val link = ImportSource.Link("https://example.com/soup", includeTags = true)

    @BeforeTest
    fun setUp() = runBlocking {
        db = buildTestDatabase()
        session.setServerAddress("https://mealie.test")
        session.setUserId("me")
    }

    @AfterTest
    fun tearDown() = runBlocking {
        // SQLite crashes the process when a query is still running on a database that closes.
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    private val http = HttpClient(MockEngine { request ->
        val path = request.url.encodedPath
        if (!online) throw java.net.ConnectException("refused")
        when {
            path == "/api/app/about" -> respond("{}", HttpStatusCode.OK, JSON)
            path == "/api/recipes" -> {
                lastFilter = request.url.parameters["queryFilter"]
                respond(page(recipes), HttpStatusCode.OK, JSON)
            }
            path.startsWith("/api/groups/reports/") -> respond(report(), HttpStatusCode.OK, JSON)
            else -> {
                calls += path
                bodies += request.body.toByteArray().decodeToString()
                onCreate(request)
            }
        }
    }) {
        install(HttpTimeout)
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        defaultRequest { contentType(ContentType.Application.Json) }
    }

    private val shared = SharedImportFiles(java.nio.file.Files.createTempDirectory("opensimmer-share").toString() + "/imports")

    /** The iOS share extension's importer: its jobs go in the shared folder. */
    private fun extensionImporter() = importer(dao = shared, inbox = null, handsOver = true)

    private fun importer(
        giveUp: kotlin.time.Duration = 10.minutes,
        dao: RecipeImportDao = db.recipeImportDao(),
        inbox: RecipeImportDao? = shared,
        handsOver: Boolean = false,
    ) = DefaultRecipeImporter(
        client = RecipeImportNetworkClient(http, language = { DeviceLanguage("es-CO", "Spanish") }, stallMillis = 2_000),
        recipes = RecipeNetworkClient(http),
        store = store,
        database = db,
        session = session,
        users = FakeUsers,
        timings = ImportTimings(poll = 20.milliseconds, retryWaiting = 30.milliseconds, giveUp = giveUp),
        dao = dao,
        inbox = inbox,
        handsOver = handsOver,
        scope = scope,
    )

    private fun MockRequestHandleScope.events(vararg events: String) =
        respond(events.joinToString(""), HttpStatusCode.OK, EVENTS)

    private suspend fun DefaultRecipeImporter.await(id: String, match: (ImportPhase) -> Boolean): ImportPhase =
        withTimeout(5.seconds) {
            jobs.first { jobs -> jobs.firstOrNull { it.id == id }?.let { match(it.phase) } == true }
        }.first { it.id == id }.phase

    private suspend fun DefaultRecipeImporter.awaitEnd(id: String) =
        await(id) { it is ImportPhase.Done || it is ImportPhase.Failed || it is ImportPhase.Finished }

    /** A job shows its new phase just before the device's copy is updated, so the copy may be a moment behind. */
    private suspend fun awaitNothingStored() =
        withTimeout(5.seconds) { while (db.recipeImportDao().getAll().isNotEmpty()) kotlinx.coroutines.delay(10.milliseconds) }

    private suspend fun awaitJob(importer: DefaultRecipeImporter, match: (ImportJob) -> Boolean): ImportJob =
        withTimeout(5.seconds) { importer.jobs.first { it.any(match) } }.first(match)

    @Test
    fun aLinkBecomesARecipeInTheCache() = runBlocking {
        onCreate = { request ->
            assertThat(request.headers[HttpHeaders.AcceptLanguage]).isEqualTo("es-CO")
            events(": ping\n\n", progress("Descargando"), done("soup"))
        }
        val importer = importer()

        val id = importer.import(link)

        assertThat(importer.awaitEnd(id)).isEqualTo(ImportPhase.Done(ImportedRecipe("id-soup", "soup", "")))
        assertThat(calls).containsExactly("/api/recipes/create/url/stream")
        assertThat(bodies.single())
            .isEqualTo("""{"url":"https://example.com/soup","includeTags":true,"includeCategories":false}""")
        awaitNothingStored()
    }

    @Test
    fun progressArrivesWhileTheStreamIsStillOpen() = runBlocking {
        val channel = ByteChannel(autoFlush = true)
        onCreate = { respond(channel, HttpStatusCode.OK, EVENTS) }
        val importer = importer()
        val id = importer.import(link)

        // Split mid-line, as a network may.
        channel.writeStringUtf8("event: prog")
        channel.writeStringUtf8("ress\ndata: {\"message\": \"Getting the page\"}\n\n")
        importer.await(id) { it == ImportPhase.Running("Getting the page") }
        channel.writeStringUtf8("event: progress\ndata: {\"message\": \"Reading it\"}\n\n")
        importer.await(id) { it == ImportPhase.Running("Reading it", finished = listOf("Getting the page")) }

        channel.writeStringUtf8(done("soup"))
        assertThat(importer.awaitEnd(id)).isInstanceOf<ImportPhase.Done>()
        channel.close()
    }

    @Test
    fun failuresSayWhatWentWrong() = runBlocking {
        val importer = importer()
        suspend fun failure(answer: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): ImportPhase {
            onCreate = answer
            return importer.awaitEnd(importer.import(link))
        }
        assertThat(failure { events(error("BAD_RECIPE_DATA")) }).isEqualTo(ImportPhase.Failed(ImportError.NoRecipe))
        assertThat(failure { events(error("CONNECTION_ERROR")) }).isEqualTo(ImportPhase.Failed(ImportError.SiteUnreachable))
        assertThat(failure { events(error("No pude leerla")) })
            .isEqualTo(ImportPhase.Failed(ImportError.Rejected("No pude leerla")))
        assertThat(failure { respond("", HttpStatusCode.PayloadTooLarge) }).isEqualTo(ImportPhase.Failed(ImportError.TooLarge))
        assertThat(failure { respond("", HttpStatusCode.Forbidden) }).isEqualTo(ImportPhase.Failed(ImportError.NotAllowed))
        assertThat(store.added).isEmpty()
    }

    @Test
    fun anOlderServerGetsTheSameImportWithoutAStream() = runBlocking {
        onCreate = { request ->
            if (request.url.encodedPath.endsWith("/stream")) respond("", HttpStatusCode.MethodNotAllowed)
            else respond("\"soup\"", HttpStatusCode.Created, JSON)
        }
        val importer = importer()

        assertThat(importer.awaitEnd(importer.import(link))).isInstanceOf<ImportPhase.Done>()
        assertThat(calls).containsExactly("/api/recipes/create/url/stream", "/api/recipes/create/url")
    }

    @Test
    fun aDroppedConnectionFindsTheRecipeInsteadOfSendingAgain() = runBlocking {
        val before = Clock.System.now() - 1.minutes
        // An older copy from the same page is not this import's.
        recipes = listOf(summary("old", "https://example.com/soup", before))
        onCreate = { events(progress("Getting the page")) }
        val importer = importer()
        val id = importer.import(link)
        importer.await(id) { it == ImportPhase.Reconnecting }

        recipes = listOf(summary("new", "http://www.example.com/soup/", Clock.System.now())) + recipes

        assertThat((importer.awaitEnd(id) as ImportPhase.Done).recipe.id).isEqualTo("id-new")
        assertThat(calls).containsExactly("/api/recipes/create/url/stream")
    }

    @Test
    fun aBrokenConnectionCountsAsDroppedToo() = runBlocking {
        onCreate = { throw IOException("Connection reset") }
        val importer = importer(giveUp = 100.milliseconds)

        assertThat(importer.awaitEnd(importer.import(link))).isEqualTo(ImportPhase.Failed(ImportError.Lost))
        assertThat(calls).containsExactly("/api/recipes/create/url/stream")
    }

    @Test
    fun anImportWithoutALinkIsFoundOnlyWhenThereIsNoDoubt() = runBlocking {
        onCreate = { events(progress("Reading")) }
        val importer = importer(giveUp = 300.milliseconds)
        val id = importer.import(ImportSource.Ai("2 eggs"))
        importer.await(id) { it == ImportPhase.Reconnecting }
        val now = Clock.System.now()
        recipes = listOf(summary("mine", null, now), summary("theirs", null, now, user = "someone"))
        assertThat((importer.awaitEnd(id) as ImportPhase.Done).recipe.id).isEqualTo("id-mine")

        recipes = listOf(summary("a", null, now), summary("b", null, now))
        val second = importer.import(ImportSource.Ai("3 eggs"))
        assertThat(importer.awaitEnd(second)).isEqualTo(ImportPhase.Failed(ImportError.Lost))
    }

    @Test
    fun nothingIsSentWithoutAConnection() = runBlocking {
        online = false
        val importer = importer()

        assertThat(importer.awaitEnd(importer.import(link))).isEqualTo(ImportPhase.Failed(ImportError.Unreachable))
        assertThat(calls).isEmpty()
    }

    @Test
    fun aSavedLinkGoesOutOnceTheServerAnswersEvenAfterARestart() = runBlocking {
        online = false
        importer().saveForLater(link)
        session.emitAuthState(AuthState.Authenticated)

        val restarted = importer()
        restarted.start(scope)
        val waiting = awaitJob(restarted) { it.phase == ImportPhase.Waiting }
        assertThat(waiting.source).isEqualTo(link)

        online = true
        assertThat(restarted.awaitEnd(waiting.id)).isInstanceOf<ImportPhase.Done>()
        assertThat(calls).containsExactly("/api/recipes/create/url/stream")
        awaitNothingStored()
    }

    @Test
    fun aRunningImportIsPickedUpAfterARestart() = runBlocking {
        onCreate = { events(progress("Getting the page")) }
        val first = importer()
        val id = first.import(link)
        first.await(id) { it == ImportPhase.Reconnecting }
        first.reset()
        session.emitAuthState(AuthState.Authenticated)
        recipes = listOf(summary("new", link.url, Clock.System.now()))

        val restarted = importer()
        restarted.start(scope)

        assertThat(awaitJob(restarted) { it.phase is ImportPhase.Done }.id).isEqualTo(id)
        assertThat(calls).containsExactly("/api/recipes/create/url/stream")
    }

    @Test
    fun aLinkSavedInTheShareExtensionGoesOutFromTheApp() = runBlocking {
        online = false
        extensionImporter().saveForLater(link)
        session.emitAuthState(AuthState.Authenticated)
        session.setToken("token")
        val app = importer()
        app.start(scope)
        val waiting = awaitJob(app) { it.phase == ImportPhase.Waiting }
        assertThat(waiting.source).isEqualTo(link)
        assertThat(shared.getAll()).isEmpty()

        online = true
        assertThat(app.awaitEnd(waiting.id)).isInstanceOf<ImportPhase.Done>()
        assertThat(calls).containsExactly("/api/recipes/create/url/stream")
    }

    @Test
    fun aRecipeThatArrivedInTheShareExtensionUnseenIsAnnouncedByTheApp() = runBlocking {
        session.emitAuthState(AuthState.Authenticated)
        session.setToken("token")
        val app = importer()
        app.start(scope)
        val extension = extensionImporter()
        val id = extension.import(link)
        extension.awaitEnd(id)
        recipes = listOf(summary("new", link.url, Clock.System.now()))

        // Back in the app, which was already running.
        withTimeout(5.seconds) { while (shared.getAll().isEmpty()) kotlinx.coroutines.delay(10.milliseconds) }
        app.sendWaiting()

        assertThat(awaitJob(app) { it.phase is ImportPhase.Done }.id).isEqualTo(id)
        assertThat(calls).containsExactly("/api/recipes/create/url/stream")
    }

    @Test
    fun whatWasSeenInTheShareExtensionLeavesNothingBehind() = runBlocking {
        val extension = extensionImporter()
        val id = extension.import(link)
        extension.awaitEnd(id)
        extension.dismiss(id)
        assertThat(shared.getAll()).isEmpty()
    }

    @Test
    fun signingOutForgetsSharedImportsToo() = runBlocking {
        extensionImporter().saveForLater(link)
        importer().reset()
        assertThat(shared.getAll()).isEmpty()
    }

    @Test
    fun aFailureNobodySawIsStillThereAfterARestart() = runBlocking {
        onCreate = { events(error("No pude: leerla")) }
        val first = importer()
        val id = first.import(link)
        first.awaitEnd(id)
        session.emitAuthState(AuthState.Authenticated)
        withTimeout(5.seconds) { while (db.recipeImportDao().getAll().single().status != "Failed") kotlinx.coroutines.delay(
            10.milliseconds
        ) }

        val restarted = importer()
        restarted.start(scope)

        assertThat(awaitJob(restarted) { it.id == id }.phase)
            .isEqualTo(ImportPhase.Failed(ImportError.Rejected("No pude: leerla")))
        restarted.dismiss(id)
        assertThat(db.recipeImportDao().getAll()).isEmpty()
    }

    @Test
    fun aListIsFollowedUntilItsReportIsDone() = runBlocking {
        onCreate = { respond("""{"reportId":"rep"}""", HttpStatusCode.Accepted, JSON) }
        var asked = 0
        val now = Clock.System.now()
        recipes = listOf(summary("Soup", null, now + 1.seconds), summary("Soup", null, now - 5.minutes))
        report = {
            if (asked++ < 2) """{"id":"rep","status":"in-progress","timestamp":"$now","entries":[]}"""
            else """{"id":"rep","status":"partial","timestamp":"$now","entries":[
                {"success":true,"message":"Successfully imported recipe Soup"},
                {"success":false,"message":"failed to scrape url https://b.example/y","exception":"x"},
                {"success":false,"message":"Algo nuevo"}]}"""
        }
        val importer = importer()
        val several = ImportSource.Several(
            listOf("https://a.example/x", "https://b.example/y"),
            tags = listOf(Organizer("t1", "Weeknight")),
        )

        val id = importer.importSeveral(several).getOrNull()!!
        val finished = (importer.awaitEnd(id) as ImportPhase.Finished).report

        assertThat(finished.imported.single().recipe?.id).isEqualTo("id-Soup")
        assertThat(finished.failed.map { it.url }).containsExactly("https://b.example/y", null)
        assertThat(store.summaries.size).isEqualTo(1)
        assertThat(bodies.single()).contains(""""tags":[{"id":"t1","name":"Weeknight"}]""")
        assertThat(importer.report("rep")).isEqualTo(finished.right())
    }

    @Test
    fun photosAndOptionsGoOutAsAForm() = runBlocking {
        val importer = importer()
        val source = ImportSource.Ai(
            text = "Nana's",
            photos = listOf(ImportFile("a\"1.jpg", "one".encodeToByteArray()), ImportFile("b.png", "two".encodeToByteArray())),
            documents = listOf(ImportFile("c.pdf", "three".encodeToByteArray())),
            translateTo = "Spanish",
            createOrganizers = true,
        )

        importer.awaitEnd(importer.import(source))

        assertThat(calls).containsExactly("/api/recipes/create/ai/stream")
        val form = bodies.single()
        listOf(
            "name=\"content\"", "Nana's", "name=\"translateLanguage\"", "Spanish", "name=\"createNewOrganizers\"", "true",
            "name=\"images\"; filename=\"a1.jpg\"", "image/jpeg", "filename=\"b.png\"", "name=\"documents\"; filename=\"c.pdf\"",
        ).forEach { assertThat(form).contains(it) }
        assertThat(form.indexOf("a1.jpg") < form.indexOf("b.png")).isEqualTo(true)
    }

    @Test
    fun aRepeatedLinkIsFoundOnTheDeviceAndThenOnTheServer() = runBlocking {
        val importer = importer()
        db.recipeDao().upsert(aRecipeEntity(id = "local", name = "Soup").copy(originalUrl = "http://www.Example.com/soup/"))
        assertThat(importer.findExisting("https://example.com/soup?utm_source=x")?.id).isEqualTo("local")
        assertThat(lastFilter).isNull()

        recipes = listOf(
            summary("longer", "https://example.com/stew-and-more", Clock.System.now()),
            summary("stew", "https://example.com/stew", Clock.System.now()),
        )
        assertThat(importer.findExisting("https://www.example.com/stew")).isNotNull().transform { it.id }.isEqualTo("id-stew")
        assertThat(lastFilter).isEqualTo("org_url LIKE \"%example.com/stew%\"")
        assertThat(importer.findExisting("https://example.com/other")).isNull()
    }

    @Test
    fun signingOutForgetsImportsAndWritesNothingAfterwards() = runBlocking {
        val channel = ByteChannel(autoFlush = true)
        onCreate = { respond(channel, HttpStatusCode.OK, EVENTS) }
        val importer = importer()
        val id = importer.import(link)
        channel.writeStringUtf8(progress("Getting the page"))
        importer.await(id) { it == ImportPhase.Running("Getting the page") }

        importer.reset()
        db.recipeImportDao().delete(id)
        channel.writeStringUtf8(done("soup"))
        channel.close()
        kotlinx.coroutines.delay(150.milliseconds)

        assertThat(importer.jobs.value).isEmpty()
        assertThat(store.added).isEmpty()
        assertThat(db.recipeImportDao().getAll()).isEmpty()
    }

    private class FakeStore : ImportedRecipeStore {
        val added = java.util.Collections.synchronizedList(mutableListOf<String>())
        val summaries = mutableListOf<RecipeSummaryDto>()

        override suspend fun addBySlug(slug: String): Either<RecipesError, ImportedRecipe> {
            added += slug
            return if (slug == "gone") RecipesError.FetchError.left() else ImportedRecipe("id-$slug", slug, "").right()
        }

        override suspend fun addSummaries(recipes: List<RecipeSummaryDto>) {
            summaries += recipes
        }
    }

    private object FakeUsers : UserRepository {
        override suspend fun loadSelf(): Either<DataError.NetworkError<Unit>, Unit> = Unit.right()
        override suspend fun loadSelfRatings(): Either<DataError.NetworkError<Unit>, Unit> = Unit.right()
        override suspend fun loadSelfFavorites(): Either<DataError.NetworkError<Unit>, Unit> = Unit.right()
        override suspend fun currentUserId(): Either<DataError.NetworkError<Unit>, String> = "me".right()
    }

    private companion object {
        val JSON = headersOf(HttpHeaders.ContentType, "application/json")
        val EVENTS = headersOf(HttpHeaders.ContentType, "text/event-stream")

        fun progress(message: String) = "event: progress\ndata: {\"message\": \"$message\"}\n\n"
        fun done(slug: String) = "event: done\ndata: {\"slug\": \"$slug\"}\n\n"
        fun error(message: String) = "event: error\ndata: {\"message\": \"$message\"}\n\n"

        fun page(items: List<String>) =
            """{"page":1,"per_page":20,"total":${items.size},"total_pages":1,"items":[${items.joinToString()}],"next":null,"previous":null}"""

        fun summary(slug: String, url: String?, createdAt: Instant, user: String = "me") = """{
            "id":"id-$slug","userId":"$user","householdId":"h","groupId":"g","name":"$slug","slug":"$slug",
            "recipeServings":1.0,"recipeYieldQuantity":0.0,"recipeYield":"","description":"",
            "recipeCategory":[],"tags":[],"tools":[],"orgURL":${url?.let { "\"$it\"" }},
            "dateAdded":"2026-12-22","dateUpdated":"$createdAt","createdAt":"$createdAt","updatedAt":"$createdAt"}"""
    }
}
