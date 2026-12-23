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
import dev.juanrincon.simmerly.recipes.data.remote.dto.RecipeDetailDto
import dev.juanrincon.simmerly.recipes.domain.RecipesError
import dev.juanrincon.simmerly.recipes.edit.data.DefaultRecipeEditRepository
import dev.juanrincon.simmerly.recipes.edit.data.DraftPhotoStore
import dev.juanrincon.simmerly.recipes.edit.data.remote.RecipeEditNetworkClient
import dev.juanrincon.simmerly.recipes.edit.data.toEditable
import dev.juanrincon.simmerly.recipes.edit.domain.EditFood
import dev.juanrincon.simmerly.recipes.edit.domain.EditIngredient
import dev.juanrincon.simmerly.recipes.edit.domain.EditOrganizer
import dev.juanrincon.simmerly.recipes.edit.domain.EditSession
import dev.juanrincon.simmerly.recipes.edit.domain.EditSubstitution
import dev.juanrincon.simmerly.recipes.edit.domain.EditableRecipe
import dev.juanrincon.simmerly.recipes.edit.domain.FoodAlias
import dev.juanrincon.simmerly.recipes.edit.domain.FoodBook
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReader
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
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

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

                HttpMethod.Get if path == "/api/foods" -> respond("""{"page":1,"per_page":-1,"total":1,"total_pages":1,"next":null,"previous":null,"items":[${foodJson("parsley", "Parsley")}]}""", HttpStatusCode.OK, jsonHeaders)

                HttpMethod.Get if path == "/api/units" -> respond("""{"page":1,"per_page":-1,"total":1,"total_pages":1,"next":null,"previous":null,"items":[]}""", HttpStatusCode.OK, jsonHeaders)

                HttpMethod.Get if path == "/api/foods/basil" -> respond(foodJson("basil", "Basil"), HttpStatusCode.OK, jsonHeaders)

                HttpMethod.Get if path == "/api/foods/food-1" -> respond(foodJson("food-1", "Black pepper"), HttpStatusCode.OK, jsonHeaders)

                HttpMethod.Put if path == "/api/foods/food-1" -> {
                    val text = (req.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                    foodBody = json.parseToJsonElement(text).jsonObject
                    respond("{}", foodPutStatus, jsonHeaders)
                }

                HttpMethod.Post if path.startsWith("/api/parser/") -> respond(parserJson, HttpStatusCode.OK, jsonHeaders)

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

    private var foodBody: JsonObject? = null
    private var foodPutStatus = HttpStatusCode.OK
    private var parserJson = "[]"

    private fun foodJson(id: String, name: String) =
        """{"id":"$id","name":"$name","pluralName":null,"description":"","labelId":null,"label":null,"recipeCount":3,
            "aliases":[{"name":"Peppercorn"}],"extras":{"k":"v"},"createdAt":"2026-01-01T00:00:00Z","updatedAt":"2026-01-01T00:00:00Z"}"""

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

        assertThat(newBase.getOrNull()?.dateUpdated).isEqualTo("2026-12-21T09:00:00Z")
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

    private fun parsed(name: String, substitutions: String = "[]") =
        """{"input":"normalised","confidence":{"average":0.9},"ingredient":{"quantity":2.0,"unit":null,
            "food":{"id":"$name","name":"$name"},"note":"","substitutions":$substitutions}}"""

    @Test
    fun readingNamesTheSubstitutesTheParserOnlyGivesIdsFor() = runTest {
        parserJson = """[${parsed("cilantro", """[{"substituteFoodId":"parsley","note":null},{"substituteFoodId":"basil","note":null},{"substituteFoodId":null,"note":"dill"}]""")},${parsed("salt")}]"""

        val reading = repository.readIngredients(listOf("2 cilantro", "salt"), IngredientReader.Standard).getOrNull()!!

        // Basil isn't in the list, so it's asked for on its own.
        assertThat(reading.lines[0].substitutions).containsExactly(
            EditSubstitution(EditFood("parsley", "Parsley")), EditSubstitution(EditFood("basil", "Basil")), EditSubstitution(note = "dill"),
        )
        assertThat(reading.lines[0].quantity).isEqualTo("2")
        assertThat(reading.book!!.foods.single().recipeCount).isEqualTo(3)
    }

    @Test
    fun oneLineIsReadOnItsOwnWithoutLoadingTheFoodsAgain() = runTest {
        parserJson = parsed("salt")

        val reading = repository.readIngredients(listOf("salt"), IngredientReader.Ai, FoodBook(emptyList(), emptyList()))

        assertThat(reading.isRight()).isTrue()
        assertThat(calls).containsExactly("POST /api/parser/ingredient")
    }

    @Test
    fun aDifferentNumberOfLinesBackIsAFailedRead() = runTest {
        parserJson = "[${parsed("salt")}]"
        val reading = repository.readIngredients(listOf("salt", "pepper"), IngredientReader.Standard)
        assertThat(reading.leftOrNull()).isEqualTo(RecipeEditError.Failed)
    }

    @Test
    fun aNewFoodUsedAsASubstituteGetsTheSameId() = runTest {
        val session = opened()
        val rice = EditFood(null, "Rice")
        val draft = session.draft.copy(ingredients = session.draft.ingredients.map {
            when ((it as? EditIngredient.Item)?.key) {
                "ref-1" -> (it as EditIngredient.Item).copy(substitutions = listOf(EditSubstitution(rice)))
                "ref-2" -> (it as EditIngredient.Item).copy(raw = "", food = rice)
                else -> it
            }
        })

        repository.save(session, draft, force = false)

        assertThat(calls.count { it == "POST /api/foods" }).isEqualTo(1)
        val sub = putBody!!["recipeIngredient"]!!.jsonArray[0].jsonObject["substitutions"]!!.jsonArray.single().jsonObject
        assertThat(sub["substituteFoodId"]).isEqualTo(JsonPrimitive("food-new"))
    }

    @Test
    fun whatWasMadeBeforeAFailedSaveIsNotMadeAgain() = runTest {
        val session = opened()
        // This server can make the tag but not the tool, so the save stops between them.
        val draft = session.draft.copy(
            tags = session.draft.tags + EditOrganizer(null, "Weeknight"),
            tools = listOf(EditOrganizer(null, "Wok")),
        )
        assertThat(repository.save(session, draft, force = false).isLeft()).isTrue()

        val stored = Json { explicitNulls = false }.decodeFromString(EditableRecipe.serializer(), db.recipeDraftDao().get("recipe-1")!!.draftJson)
        assertThat(stored.tags.last().id).isEqualTo("tag-new")
        repository.save(session, stored.copy(tools = emptyList()), force = false)

        assertThat(calls.count { it == "POST /api/organizers/tags" }).isEqualTo(1)
    }

    @Test
    fun anotherNameForAFoodIsAddedToAllOfItAfterTheRecipe() = runTest {
        val session = opened()
        val names = listOf(FoodAlias("food-1", "peppercorn"), FoodAlias("food-1", "Tellicherry"), FoodAlias("unused", "x"))

        val saved = repository.save(session, session.draft.copy(foodAliases = names), force = false).getOrNull()!!

        assertThat(saved.aliasesSaved).isTrue()
        assertThat(foodBody!!["aliases"].toString()).isEqualTo("""[{"name":"Peppercorn"},{"name":"Tellicherry"}]""")
        assertThat(foodBody!!["extras"].toString()).isEqualTo("""{"k":"v"}""")
        assertThat(calls.indexOf("PUT /api/recipes/sheet-pan-chicken") < calls.indexOf("PUT /api/foods/food-1")).isTrue()
        assertThat(calls.none { "unused" in it }).isTrue()
    }

    @Test
    fun aNameTheServerRefusesDoesNotFailTheSave() = runTest {
        val session = opened()
        foodPutStatus = HttpStatusCode.Forbidden

        val saved = repository.save(session, session.draft.copy(foodAliases = listOf(FoodAlias("food-1", "Tellicherry"))), force = false)

        assertThat(saved.getOrNull()?.aliasesSaved).isEqualTo(false)
        assertThat(db.recipeDraftDao().get("recipe-1")).isNull()
    }
}
