package dev.juanrincon.opensimmer.profile.data

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.profile.data.remote.GroupNetworkClient
import dev.juanrincon.opensimmer.profile.domain.AiProviderDraft
import dev.juanrincon.opensimmer.profile.domain.AiRole
import dev.juanrincon.opensimmer.profile.domain.PromptMode
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class DefaultGroupRepositoryTest {

    private lateinit var db: OpenSimmerDatabase
    private lateinit var repository: DefaultGroupRepository
    private val requests = mutableListOf<Triple<HttpMethod, String, String>>()
    private var failWrites = false
    private var withAi = true

    private val settings = """{"defaultProviderId":"p1","imageProviderId":"p1","audioProviderId":null,
        "enrichNonAiImports":true,"providers":[{"id":"p1","name":"OpenAI"},{"id":"p2","name":"Ollama"}],
        "aiEnabled":true,"audioProviderEnabled":false,"imageProviderEnabled":true,"enrichNonAiImportsEnabled":true}"""

    private fun self() = """{"id":"g1","name":"Rincon family","slug":"rincon-family",
        "preferences":{"privateGroup":false,"showAnnouncements":false,"groupId":"g1","id":"x"}
        ${if (withAi) ",\"aiProviderSettings\":$settings" else ""}}"""

    private val provider = """{"id":"p1","name":"OpenAI","baseUrl":null,"model":"gpt-5","timeout":300,
        "requestHeaders":{"OpenAI-Organization":"********"},"requestParams":{}}"""

    private val prompts = """{"globalInstructions":"Metric.","prompts":[
        {"name":"recipes.build-recipe","isSystem":false,"defaultContent":"Build it.","mode":"override","content":"Mine.","defaultChanged":true},
        {"name":"recipes.translate-recipe","isSystem":false,"defaultContent":"Translate it.","mode":null,"content":null},
        {"name":"system.compile-source","isSystem":true,"defaultContent":"Copy it.","somethingNew":1}]}"""

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
        val client = GroupNetworkClient(HttpClient(MockEngine { req ->
            val body = (req.body as? TextContent)?.text.orEmpty()
            val path = req.url.encodedPath
            requests += Triple(req.method, path, body)
            val json = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when {
                path == "/api/groups/self" -> respond(self(), HttpStatusCode.OK, json)
                path == "/api/groups/households" -> respond("""{"total":2,"items":[]}""", HttpStatusCode.OK, json)
                path == "/api/groups/members" -> respond("""{"total":5,"items":[]}""", HttpStatusCode.OK, json)
                path.contains("/prompts") -> respond(prompts, HttpStatusCode.OK, json)
                req.method == HttpMethod.Get -> respond(provider, HttpStatusCode.OK, json)
                failWrites -> respond("", HttpStatusCode.InternalServerError)
                path.endsWith("/preferences") -> respond(body, HttpStatusCode.OK, json)
                path.endsWith("/settings") -> respond(settings.replace("\"audioProviderId\":null", "\"audioProviderId\":\"p2\""), HttpStatusCode.OK, json)
                path.endsWith("/test") -> respond("""{"success":true,"supportsImages":true}""", HttpStatusCode.OK, json)
                path.startsWith("/api/groups/ai-providers/providers") -> respond(provider, HttpStatusCode.OK, json)
                else -> respond("{}", HttpStatusCode.OK, json)
            }
        }) {
            install(HttpTimeout)
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        })
        repository = DefaultGroupRepository(
            dao = db.groupSettingsDao(),
            cacheMetadataDao = db.cacheMetadataDao(),
            client = client,
            freshness = Freshness(db.cacheMetadataDao()),
        )
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun refreshCachesTheGroupItsCountsAndAiSettings() = runTest {
        assertThat(repository.refresh().isRight()).isTrue()
        val details = repository.observe().filterNotNull().first()
        assertThat(details.name).isEqualTo("Rincon family")
        assertThat(details.householdCount).isEqualTo(2)
        assertThat(details.memberCount).isEqualTo(5)
        assertThat(details.preferences.privateGroup).isFalse()
        val ai = details.ai!!
        assertThat(ai.main).isEqualTo("p1")
        assertThat(ai.rolesOf("p1")).isEqualTo(listOf(AiRole.Main, AiRole.Photos))
        assertThat(ai.providers.map { it.name }).isEqualTo(listOf("OpenAI", "Ollama"))
        assertThat(details.lastSyncedAt).isNotNull()
    }

    @Test
    fun serversWithoutAiProvidersHaveNoAiSettings() = runTest {
        withAi = false
        repository.refresh()
        assertThat(repository.observe().filterNotNull().first().ai).isNull()
    }

    @Test
    fun aPreferencesSaveSendsBothFields() = runTest {
        repository.refresh()
        assertThat(repository.updatePreferences { it.copy(privateGroup = true) }.isRight()).isTrue()
        val put = requests.last { it.first == HttpMethod.Put }
        assertThat(put.second).isEqualTo("/api/groups/preferences")
        val body = Json.parseToJsonElement(put.third).jsonObject
        assertThat(body["privateGroup"]?.jsonPrimitive?.boolean).isEqualTo(true)
        // Mealie's default is true; it must not come back just because the app left it out.
        assertThat(body["showAnnouncements"]?.jsonPrimitive?.boolean).isEqualTo(false)
    }

    @Test
    fun anAiSaveAlwaysSendsAllThreeRoles() = runTest {
        repository.refresh()
        assertThat(repository.updateAi { it.with(AiRole.Videos, "p2") }.isRight()).isTrue()
        val put = requests.last { it.first == HttpMethod.Put }
        assertThat(put.second).isEqualTo("/api/groups/ai-providers/settings")
        val body = Json.parseToJsonElement(put.third).jsonObject
        assertThat(body.keys).isEqualTo(setOf("defaultProviderId", "imageProviderId", "audioProviderId", "enrichNonAiImports"))
        assertThat(body["audioProviderId"]?.jsonPrimitive?.content).isEqualTo("p2")

        repository.updateAi { it.with(AiRole.Photos, null) }
        val cleared = Json.parseToJsonElement(requests.last { it.first == HttpMethod.Put }.third).jsonObject
        assertThat(cleared["imageProviderId"]).isEqualTo(JsonNull)
    }

    @Test
    fun aRefusedAiSaveRollsTheCacheBack() = runTest {
        repository.refresh()
        failWrites = true
        assertThat(repository.updateAi { it.copy(enrichNonAiImports = false) }.isLeft()).isTrue()
        assertThat(repository.observe().filterNotNull().first().ai!!.enrichNonAiImports).isTrue()
    }

    @Test
    fun hiddenValuesAndABlankKeyAreKeptOnUpdate() = runTest {
        repository.refresh()
        val draft = AiProviderDraft(
            name = " OpenAI ", baseUrl = "", apiKey = "", model = "gpt-5", timeout = 300,
            headers = mapOf("OpenAI-Organization" to null), params = mapOf("temperature" to "0.2"),
        )
        assertThat(repository.saveProvider("p1", draft).isRight()).isTrue()
        val put = requests.last { it.first == HttpMethod.Put }
        assertThat(put.second).isEqualTo("/api/groups/ai-providers/providers/p1")
        val body = Json.parseToJsonElement(put.third).jsonObject
        // Left out entirely: Mealie keeps the stored key, and refuses a blank one.
        assertThat(body.keys).doesNotContain("apiKey")
        assertThat(body["name"]?.jsonPrimitive?.content).isEqualTo("OpenAI")
        assertThat(body["baseUrl"]).isEqualTo(JsonNull)
        assertThat(body["requestHeaders"]!!.jsonObject["OpenAI-Organization"]?.jsonPrimitive?.content).isEqualTo("********")
        assertThat(body["requestParams"]!!.jsonObject["temperature"]?.jsonPrimitive?.content).isEqualTo("0.2")
        // Saving refreshes the group so the provider list and names follow.
        assertThat(requests.last().second).contains("/api/groups/")
    }

    @Test
    fun aTypedKeyIsSentAndTestsUseTheRightEndpoint() = runTest {
        val draft = AiProviderDraft(name = "Ollama", baseUrl = "http://ollama/v1", apiKey = "ollama", model = "llama3.2", timeout = 600)
        val result = repository.testProvider(null, draft)
        assertThat(result.getOrNull()?.supportsImages).isEqualTo(true)
        val post = requests.last { it.first == HttpMethod.Post }
        assertThat(post.second).isEqualTo("/api/groups/ai-providers/providers/test")
        assertThat(post.third).contains("\"apiKey\":\"ollama\"")
        repository.testProvider("p1", draft)
        assertThat(requests.last { it.first == HttpMethod.Post }.second).isEqualTo("/api/groups/ai-providers/providers/p1/test")
    }

    @Test
    fun renameSendsOnlyTheName() = runTest {
        repository.refresh()
        assertThat(repository.rename("  Casa ").isRight()).isTrue()
        val put = requests.last { it.first == HttpMethod.Put }
        assertThat(put.second).isEqualTo("/api/admin/groups/g1")
        assertThat(Json.parseToJsonElement(put.third).jsonObject.keys).isEqualTo(setOf("id", "name"))
        assertThat(put.third).contains("\"name\":\"Casa\"")
        assertThat(repository.observe().filterNotNull().first().name).isEqualTo("Casa")
    }

    @Test
    fun promptsAreReadAndKeptForEveryScreen() = runTest {
        val read = repository.refreshPrompts().getOrNull()!!
        assertThat(read.globalInstructions).isEqualTo("Metric.")
        assertThat(read.changedCount).isEqualTo(1)
        val build = read.prompts.first()
        assertThat(build.mode).isEqualTo(PromptMode.Override)
        assertThat(build.defaultChanged).isTrue()
        assertThat(read.prompts.last().isSystem).isTrue()
        assertThat(repository.observePrompts().first()).isEqualTo(read)
    }

    @Test
    fun signOutForgetsTheGroupsPrompts() = runTest {
        repository.refreshPrompts()

        repository.reset()

        assertThat(repository.observePrompts().first()).isNull()
    }

    @Test
    fun savingAndResettingAPromptUseItsName() = runTest {
        repository.savePrompt("recipes.translate-recipe", PromptMode.Append, "British English.")
        val put = requests.last()
        assertThat(put.first).isEqualTo(HttpMethod.Put)
        assertThat(put.second).isEqualTo("/api/groups/ai-providers/prompts/recipes.translate-recipe")
        assertThat(Json.parseToJsonElement(put.third).jsonObject["mode"]?.jsonPrimitive?.content).isEqualTo("append")
        repository.resetPrompt("global")
        assertThat(requests.last().first).isEqualTo(HttpMethod.Delete)
        assertThat(requests.last().second).isEqualTo("/api/groups/ai-providers/prompts/global")
        assertThat(repository.observePrompts().first()).isNotNull()
    }
}
