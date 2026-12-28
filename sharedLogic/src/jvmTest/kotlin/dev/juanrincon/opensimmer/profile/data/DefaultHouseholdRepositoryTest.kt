package dev.juanrincon.opensimmer.profile.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.mealplan.data.HouseholdPreferencesStore
import dev.juanrincon.opensimmer.profile.data.remote.HouseholdNetworkClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DayOfWeek
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class DefaultHouseholdRepositoryTest {

    private lateinit var db: OpenSimmerDatabase
    private lateinit var weekStart: HouseholdPreferencesStore
    private lateinit var repository: DefaultHouseholdRepository
    private val requests = mutableListOf<Triple<HttpMethod, String, String>>()
    private var failWrites = false

    private val self = """{"id":"h1","name":"Home","slug":"home","groupId":"g1","group":"Rincon family",
        "users":[{"id":"u1","fullName":"Juan"},{"id":"u2","fullName":"Maria"},{"id":"u3","fullName":"Sam"}],
        "preferences":{"id":"p1","privateHousehold":false,"showAnnouncements":false,
        "lockRecipeEditsFromOtherHouseholds":true,"firstDayOfWeek":1,"recipePublic":true,
        "recipeShowNutrition":false,"recipeShowAssets":false,"recipeLandscapeView":false,
        "recipeDisableComments":false}}"""

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
        val dir = Files.createTempDirectory("household").toFile()
        weekStart = HouseholdPreferencesStore(PreferenceDataStoreFactory.create { dir.resolve("p.preferences_pb") })
        val client = HouseholdNetworkClient(HttpClient(MockEngine { req ->
            val body = (req.body as? TextContent)?.text.orEmpty()
            requests += Triple(req.method, req.url.encodedPath, body)
            val json = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when {
                req.method == HttpMethod.Get -> respond(self, HttpStatusCode.OK, json)
                failWrites -> respond("", HttpStatusCode.InternalServerError)
                req.url.encodedPath.endsWith("/preferences") -> respond(body, HttpStatusCode.OK, json)
                else -> respond("{}", HttpStatusCode.OK, json)
            }
        }) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        })
        repository = DefaultHouseholdRepository(
            dao = db.householdDao(),
            cacheMetadataDao = db.cacheMetadataDao(),
            client = client,
            weekStart = weekStart,
            freshness = Freshness(db.cacheMetadataDao()),
        )
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun refreshCachesTheHouseholdAndItsWeekStart() = runTest {
        assertThat(repository.refresh().isRight()).isTrue()
        val details = repository.observe().filterNotNull().first()
        assertThat(details.name).isEqualTo("Home")
        assertThat(details.groupName).isEqualTo("Rincon family")
        assertThat(details.memberCount).isEqualTo(3)
        assertThat(details.preferences.firstDayOfWeek).isEqualTo(DayOfWeek.MONDAY)
        assertThat(details.lastSyncedAt).isNotNull()
        assertThat(weekStart.observeFirstDayOfWeek().first()).isEqualTo(DayOfWeek.MONDAY)
    }

    @Test
    fun aSaveSendsEveryPreferenceAndKeepsTheOnesTheAppDoesNotShow() = runTest {
        repository.refresh()
        val result = repository.updatePreferences { it.copy(firstDayOfWeek = DayOfWeek.SUNDAY, recipeShowNutrition = true) }
        assertThat(result.isRight()).isTrue()

        val put = requests.last { it.first == HttpMethod.Put }
        assertThat(put.second).isEqualTo("/api/households/preferences")
        val body = Json.parseToJsonElement(put.third).jsonObject
        // Not shown in the app, but the server must not get it flipped back to its default (true).
        assertThat(body["showAnnouncements"]?.jsonPrimitive?.boolean ?: true).isFalse()
        assertThat(body["recipeShowNutrition"]?.jsonPrimitive?.boolean).isEqualTo(true)
        assertThat(body["firstDayOfWeek"]?.jsonPrimitive?.int ?: 0).isEqualTo(0)

        val details = repository.observe().filterNotNull().first()
        assertThat(details.preferences.recipeShowNutrition).isTrue()
        assertThat(weekStart.observeFirstDayOfWeek().first()).isEqualTo(DayOfWeek.SUNDAY)
    }

    @Test
    fun aRefusedSaveRollsTheCacheBack() = runTest {
        repository.refresh()
        failWrites = true
        val result = repository.updatePreferences { it.copy(privateHousehold = true) }
        assertThat(result.isLeft()).isTrue()
        assertThat(repository.observe().filterNotNull().first().preferences.privateHousehold).isFalse()
    }

    @Test
    fun renameGoesThroughTheAdminEndpoint() = runTest {
        repository.refresh()
        assertThat(repository.rename("  Casa ").isRight()).isTrue()
        val put = requests.last { it.first == HttpMethod.Put }
        assertThat(put.second).isEqualTo("/api/admin/households/h1")
        assertThat(put.third).contains("\"name\":\"Casa\"")
        assertThat(put.third).contains("\"groupId\":\"g1\"")
        assertThat(repository.observe().filterNotNull().first().name).isEqualTo("Casa")
    }
}
