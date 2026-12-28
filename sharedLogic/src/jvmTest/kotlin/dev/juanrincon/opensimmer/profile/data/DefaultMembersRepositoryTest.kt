package dev.juanrincon.opensimmer.profile.data

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.profile.data.remote.HouseholdNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.InviteNetworkClient
import dev.juanrincon.opensimmer.profile.domain.Household
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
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
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class DefaultMembersRepositoryTest {

    private lateinit var db: OpenSimmerDatabase
    private lateinit var repository: DefaultMembersRepository
    private val requests = mutableListOf<Triple<HttpMethod, String, String>>()
    private var failWrites = false

    private val self = """{"id":"h1","name":"Home","slug":"home","groupId":"g1","group":"Rincon family",
        "users":[{"id":"u1","fullName":"Juan"},{"id":"u2","fullName":"Maria"}],"preferences":{}}"""

    private val members = """{"page":1,"per_page":-1,"total":2,"total_pages":1,"next":null,"previous":null,
        "items":[
          {"id":"u1","username":"juan","fullName":"Juan","email":"juan@m.test","admin":true,
           "canInvite":true,"canManage":true,"canManageHousehold":true,"canOrganize":true},
          {"id":"u2","username":"maria","fullName":"Maria","email":"maria@m.test","admin":false,
           "canInvite":false,"canManage":false,"canManageHousehold":false,"canOrganize":false}]}"""

    private val adminUser = """{"id":"u2","username":"maria","fullName":"Maria","email":"maria@m.test",
        "authMethod":"Mealie","admin":false,"group":"Rincon family","household":"Home","groupId":"g1",
        "householdId":"h1","groupSlug":"rincon","householdSlug":"home","canInvite":false,"canManage":false,
        "canManageHousehold":false,"canOrganize":false,"advanced":true,"tokens":[]}"""

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
        val engine = MockEngine { req ->
            val body = (req.body as? TextContent)?.text.orEmpty()
            requests += Triple(req.method, req.url.encodedPath, body)
            val json = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            val path = req.url.encodedPath
            when {
                req.method == HttpMethod.Get && path.endsWith("/households/self") -> respond(self, HttpStatusCode.OK, json)
                req.method == HttpMethod.Get && path.endsWith("/households/members") -> respond(members, HttpStatusCode.OK, json)
                req.method == HttpMethod.Get && path.startsWith("/api/admin/users/") -> respond(adminUser, HttpStatusCode.OK, json)
                failWrites -> respond("", HttpStatusCode.InternalServerError)
                else -> respond("{}", HttpStatusCode.OK, json)
            }
        }
        val http = HttpClient(engine) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
        repository = DefaultMembersRepository(
            dao = db.householdMemberDao(),
            cacheMetadataDao = db.cacheMetadataDao(),
            client = HouseholdNetworkClient(http),
            inviteClient = InviteNetworkClient(http),
            freshness = Freshness(db.cacheMetadataDao()),
        )
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun managersGetDetailsAndEveryoneElseOnlyNames() = runTest {
        repository.refresh(detailed = true)
        val detailed = repository.observe().first().members
        assertThat(detailed.map { it.username }).containsExactly("juan", "maria")
        assertThat(detailed.first().admin).isTrue()

        repository.refresh(detailed = false)
        val names = repository.observe().first().members
        assertThat(names.map { it.fullName }).containsExactly("Juan", "Maria")
        assertThat(names.all { !it.detailed && it.username.isEmpty() }).isTrue()
        assertThat(requests.last().second).isEqualTo("/api/households/self")
    }

    @Test
    fun aRefusedPermissionChangeRollsBack() = runTest {
        repository.refresh(detailed = true)
        failWrites = true
        val result = repository.setPermissions("u2", UserPermissions(canInvite = true))
        assertThat(result.isLeft()).isTrue()
        val maria = repository.observe().first().members.first { it.id == "u2" }
        assertThat(maria.permissions.canInvite).isFalse()
    }

    @Test
    fun movingSendsTheWholeUserWithTheNewHouseholdAndDropsTheRow() = runTest {
        repository.refresh(detailed = true)
        assertThat(repository.move("u2", Household("h2", "Cabin")).isRight()).isTrue()

        val put = requests.last { it.first == HttpMethod.Put }
        assertThat(put.second).isEqualTo("/api/admin/users/u2")
        val body = Json.parseToJsonElement(put.third).jsonObject
        assertThat(body["household"]?.jsonPrimitive?.content).isEqualTo("Cabin")
        assertThat(body["householdId"]?.jsonPrimitive?.content).isEqualTo("h2")
        // Fields the app never reads still go back unchanged.
        assertThat(body["advanced"]?.jsonPrimitive?.content).isEqualTo("true")
        assertThat(repository.observe().first().members.map { it.id }).containsExactly("u1")
    }

    @Test
    fun deletingHitsTheAdminEndpointAndDropsTheRow() = runTest {
        repository.refresh(detailed = true)
        assertThat(repository.delete("u2").isRight()).isTrue()
        assertThat(requests.last().first).isEqualTo(HttpMethod.Delete)
        assertThat(requests.last().second).isEqualTo("/api/admin/users/u2")
        assertThat(repository.observe().first().members.map { it.id }).containsExactly("u1")
    }
}
