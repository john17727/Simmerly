package dev.juanrincon.simmerly.recipes.edit

import arrow.core.left
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.simmerly.core.buildTestDatabase
import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase
import dev.juanrincon.simmerly.offline.data.OfflinePhotoStore
import dev.juanrincon.simmerly.recipes.FakeOrganizerRepository
import dev.juanrincon.simmerly.recipes.FakeRecipeRepository
import dev.juanrincon.simmerly.recipes.domain.RecipesError
import dev.juanrincon.simmerly.recipes.edit.data.DefaultRecipeEditRepository
import dev.juanrincon.simmerly.recipes.edit.data.DraftPhotoStore
import dev.juanrincon.simmerly.recipes.edit.data.toEditable
import dev.juanrincon.simmerly.recipes.data.remote.dto.RecipeDetailDto
import dev.juanrincon.simmerly.recipes.edit.data.remote.RecipeEditNetworkClient
import dev.juanrincon.simmerly.recipes.edit.domain.EditFood
import dev.juanrincon.simmerly.recipes.edit.domain.EditIngredient
import dev.juanrincon.simmerly.recipes.edit.domain.EditOrganizer
import dev.juanrincon.simmerly.recipes.edit.domain.EditSession
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditError
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class DefaultRecipeEditRepositoryTest {

    private lateinit var db: SimmerlyDatabase
    private lateinit var repository: DefaultRecipeEditRepository
    private val recipes = FakeRecipeRepository()
    private val calls = mutableListOf<String>()
    private var putBody: JsonObject? = null
    private var serverDateUpdated = "2026-12-20T10:00:00Z"
    private var putStatus = HttpStatusCode.OK
    private val json = Json { ignoreUnknownKeys = true }

    private fun serverRecipe(): JsonObject {
        val base = json.parseToJsonElement(EDIT_SERVER_RECIPE).jsonObject
        return JsonObject(base + ("dateUpdated" to JsonPrimitive(serverDateUpdated)))
    }

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
        val client = RecipeEditNetworkClient(HttpClient(MockEngine { req ->
            val path = req.url.encodedPath
            calls += "${req.method.value} $path"
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (req.method) {
                HttpMethod.Get if path.startsWith("/api/recipes/") ->
                    respond(serverRecipe().toString(), HttpStatusCode.OK, jsonHeaders)

                HttpMethod.Put if path == "/api/recipes/sheet-pan-chicken" -> {
                    val text = (req.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                    putBody = json.parseToJsonElement(text).jsonObject
                    if (putStatus != HttpStatusCode.OK) return@MockEngine respond("", putStatus)
                    val saved = JsonObject(putBody!! + mapOf(
                        "slug" to JsonPrimitive("better-chicken"),
                        "dateUpdated" to JsonPrimitive("2026-12-21T09:00:00Z"),
                    ))
                    respond(saved.toString(), HttpStatusCode.OK, jsonHeaders)
                }

                HttpMethod.Put if path == "/api/recipes/better-chicken/image" ->
                    respond("""{"image":"webp"}""", HttpStatusCode.OK, jsonHeaders)

                HttpMethod.Post if path == "/api/foods" ->
                    respond(
                        """{"id":"food-new","name":"Rice","pluralName":null,"description":"","labelId":null,"label":null,
                                "createdAt":"2026-12-21T09:00:00Z","updatedAt":"2026-12-21T09:00:00Z"}""",
                        HttpStatusCode.Created, jsonHeaders,
                    )

                HttpMethod.Post if path == "/api/organizers/tags" ->
                    respond(buildJsonObject { put("id", "tag-new"); put("name", "Weeknight") }.toString(), HttpStatusCode.Created, jsonHeaders)

                else -> respond("", HttpStatusCode.NotFound)
            }
        }) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            defaultRequest { contentType(ContentType.Application.Json) }
        })
        // The cache has nothing for this recipe; the editor starts from the server's copy.
        recipes.recipeDetailsFlow().tryEmit(RecipesError.FetchError.left())
        repository = DefaultRecipeEditRepository(
            client = client,
            database = db,
            recipes = recipes,
            organizerRepository = FakeOrganizerRepository(),
            photos = DraftPhotoStore(Files.createTempDirectory("drafts").toString()),
            offlinePhotos = offlinePhotos,
        )
    }

    private val offlinePhotos = OfflinePhotoStore(Files.createTempDirectory("offline").toString())

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private suspend fun opened(): EditSession = repository.open("recipe-1").getOrNull()!!

    @Test
    fun opensFromTheServerCopy() = runTest {
        val session = opened()

        assertThat(session.original.name).isEqualTo("Sheet Pan Chicken")
        assertThat(session.draft).isEqualTo(session.original)
        assertThat(session.baseDateUpdated).isEqualTo("2026-12-20T10:00:00Z")
        assertThat(session.resumed).isFalse()
        assertThat(session.offline).isFalse()
    }

    @Test
    fun aStoredDraftIsResumed() = runTest {
        val original = json.decodeFromJsonElement(RecipeDetailDto.serializer(), serverRecipe()).toEditable()
        val session = EditSession("recipe-1", original, original, serverDateUpdated, null, resumed = false, offline = false)
        repository.saveDraft(session, original.copy(name = "Half done"))

        val again = opened()

        assertThat(again.draft.name).isEqualTo("Half done")
        assertThat(again.resumed).isTrue()
    }

    @Test
    fun savingSendsTheMergedRecipeAndClearsTheDraft() = runTest {
        val session = opened()
        repository.saveDraft(session, session.draft.copy(name = "Better Chicken"))

        val newBase = repository.save(session, session.draft.copy(name = "Better Chicken"), force = false)

        assertThat(newBase.getOrNull()).isEqualTo("2026-12-21T09:00:00Z")
        val body = putBody!!
        assertThat(body["name"]).isEqualTo(JsonPrimitive("Better Chicken"))
        assertThat(body["extras"]).isEqualTo(serverRecipe()["extras"])
        assertThat(db.recipeDraftDao().get("recipe-1")).isNull()
        assertThat(recipes.refreshedRecipeIds).containsExactly("recipe-1")
    }

    /** iOS moves the app's folder on every update; the draft still holds the old full path. */
    @Test
    fun aDraftPhotoIsFoundAfterTheAppFolderMoved() = runTest {
        val stored = repository.storePhoto("recipe-1", byteArrayOf(1, 2, 3), "jpg")
        val original = anEditableRecipe()
        val draft = original.copy(photo = stored.copy(path = "/old/app/folder/recipe-1.jpg"))
        repository.saveDraft(EditSession("recipe-1", original, draft, "2026-12-20T10:00:00Z", null, resumed = false, offline = false), draft)

        val reopened = opened()

        assertThat(reopened.resumed).isTrue()
        assertThat(reopened.draft.photo).isEqualTo(stored)
    }

    @Test
    fun aRecipeChangedOnTheServerIsAConflict() = runTest {
        val session = opened()
        serverDateUpdated = "2026-12-21T08:00:00Z"

        val result = repository.save(session, session.draft.copy(name = "Mine"), force = false)

        assertThat(result.leftOrNull()).isNotNull().isInstanceOf(RecipeEditError.Conflict::class)
        assertThat((result.leftOrNull() as RecipeEditError.Conflict).savedAt).isNotNull()
        assertThat(putBody).isNull()
    }

    @Test
    fun saveAnywaySkipsTheConflictCheck() = runTest {
        val session = opened()
        serverDateUpdated = "2026-12-21T08:00:00Z"

        val result = repository.save(session, session.draft.copy(name = "Mine"), force = true)

        assertThat(result.isRight()).isTrue()
        assertThat(putBody!!["name"]).isEqualTo(JsonPrimitive("Mine"))
    }

    @Test
    fun aNewPhotoIsUploadedAndDropsTheOneSavedForOfflineUse() = runTest {
        offlinePhotos.write("recipe-1", byteArrayOf(1))
        val session = opened()
        val photo = repository.storePhoto("recipe-1", byteArrayOf(1, 2, 3), "jpg")

        val result = repository.save(session, session.draft.copy(photo = photo), force = false)

        assertThat(result.isRight()).isTrue()
        assertThat(calls).contains("PUT /api/recipes/better-chicken/image")
        assertThat(offlinePhotos.pathFor("recipe-1")).isNull()
    }

    @Test
    fun savingWithoutANewPhotoKeepsTheOneSavedForOfflineUse() = runTest {
        offlinePhotos.write("recipe-1", byteArrayOf(1))
        val session = opened()

        repository.save(session, session.draft.copy(name = "Mine"), force = false)

        assertThat(offlinePhotos.pathFor("recipe-1")).isNotNull()
    }

    @Test
    fun theSameTimeWrittenDifferentlyIsNotAConflict() = runTest {
        val session = opened()
        serverDateUpdated = "2026-12-20T10:00:00.000+00:00"

        assertThat(repository.save(session, session.draft.copy(name = "Mine"), force = false).isRight()).isTrue()
    }

    @Test
    fun newFoodsAndTagsAreMadeOnceBeforeTheRecipeIsSent() = runTest {
        val session = opened()
        val draft = session.draft.copy(
            tags = session.draft.tags + EditOrganizer(id = null, name = "Weeknight"),
            ingredients = session.draft.ingredients.map {
                if (it is EditIngredient.Item && it.key == "ref-2") it.copy(raw = "", food = EditFood(null, "Rice")) else it
            } + EditIngredient.Item(key = "ref-3", quantity = "1", food = EditFood(null, "rice")),
        )

        repository.save(session, draft, force = false)

        assertThat(calls.count { it == "POST /api/foods" }).isEqualTo(1)
        assertThat(calls.indexOf("POST /api/foods") < calls.indexOf("PUT /api/recipes/sheet-pan-chicken")).isTrue()
        val ingredients = putBody!!["recipeIngredient"]!!.jsonArray
        assertThat(ingredients[1].jsonObject["food"]!!.jsonObject["id"]).isEqualTo(JsonPrimitive("food-new"))
        assertThat(ingredients[2].jsonObject["food"]!!.jsonObject["id"]).isEqualTo(JsonPrimitive("food-new"))
        val tags = putBody!!["tags"]!!.jsonArray
        assertThat(tags[1].jsonObject["id"]).isEqualTo(JsonPrimitive("tag-new"))
    }

    @Test
    fun aRejectedSaveFromAHouseholdLockIsForbiddenAndKeepsTheDraft() = runTest {
        val session = opened()
        putStatus = HttpStatusCode.Forbidden
        val draft = session.draft.copy(name = "Mine")
        repository.saveDraft(session, draft)

        val result = repository.save(session, draft, force = false)

        assertThat(result.leftOrNull()).isEqualTo(RecipeEditError.Forbidden)
        assertThat(db.recipeDraftDao().get("recipe-1")).isNotNull()
    }
}
