package dev.juanrincon.opensimmer.server.data

import arrow.core.Either
import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.server.data.remote.ServerNetworkClient
import dev.juanrincon.opensimmer.server.domain.EmailTestFailure
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Instant

private const val ABOUT = """{"version":"v3.32.0","allowSignup":false,"allowPasswordLogin":true,
    "enableOidc":true,"oidcProviderName":"Pocket ID","tokenTime":48}"""
private const val ADMIN_ABOUT = """{"version":"v3.32.0","versionLatest":"v3.33.0","dbType":"postgres",
    "defaultGroup":"Rincon family","defaultHousehold":"Home","buildId":"a3f9c21e","recipeScraperVersion":"15.8.0"}"""
private const val CHECK = """{"emailReady":true,"oidcReady":true,"baseUrlSet":false,"isUpToDate":false,"ldapReady":false}"""
private const val STATISTICS = """{"totalUsers":5,"totalHouseholds":2,"totalGroups":1,"totalRecipes":120}"""
private const val MAINTENANCE = """{"dataDirSize":"1.2 GB","cleanableImages":37,"cleanableDirs":2}"""
private const val BACKUPS = """{"imports":[
    {"name":"a.zip","date":"2026-12-12T03:00:00.123456","size":"48 MB"},
    {"name":"b.zip","date":"2026-12-14T03:00:00","size":"49 MB"}],"templates":[]}"""

class DefaultServerRepositoryTest {

    private lateinit var db: OpenSimmerDatabase
    private val paths = mutableListOf<String>()
    private val failing = mutableSetOf<String>()
    private var aboutStatus = HttpStatusCode.OK
    private var emailAnswer = """{"success":true}"""
    private var emailBody = ""
    private val now = Instant.parse("2026-12-15T09:41:00Z")

    private fun repository(): DefaultServerRepository {
        val engine = MockEngine { req ->
            val path = req.url.encodedPath
            paths += path
            val json = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            if (path in failing) return@MockEngine respond("", HttpStatusCode.InternalServerError)
            when (path) {
                "/api/app/about" -> respond(ABOUT, aboutStatus, json)
                "/api/admin/about" -> respond(ADMIN_ABOUT, HttpStatusCode.OK, json)
                "/api/admin/about/check" -> respond(CHECK, HttpStatusCode.OK, json)
                "/api/admin/about/statistics" -> respond(STATISTICS, HttpStatusCode.OK, json)
                "/api/admin/maintenance" -> respond(MAINTENANCE, HttpStatusCode.OK, json)
                "/api/admin/backups" -> respond(BACKUPS, HttpStatusCode.OK, json)
                "/api/admin/email" -> {
                    emailBody = (req.body as? TextContent)?.text.orEmpty()
                    respond(emailAnswer, HttpStatusCode.OK, json)
                }
                else -> respond("", HttpStatusCode.NotFound)
            }
        }
        val client = HttpClient(engine) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
        return DefaultServerRepository(
            db.serverDetailsDao(),
            ServerNetworkClient(client),
            clock = object : Clock { override fun now() = now },
        )
    }

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun aMemberOnlyAsksWhatEveryoneMayRead() = runTest {
        val repo = repository()
        repo.refresh(admin = false)

        assertThat(paths).containsExactlyInAnyOrder("/api/app/about")
        val cached = repo.observe().first()!!
        assertThat(cached.syncedAt).isEqualTo(now)
        val details = cached.details
        assertThat(details.version).isEqualTo("3.32.0")
        assertThat(details.ssoName).isEqualTo("Pocket ID")
        assertThat(details.allowSignup).isFalse()
        assertThat(details.tokenHours).isEqualTo(48)
        assertThat(details.admin).isNull()
    }

    @Test
    fun anAdminGetsHealthCountsAndMaintenance() = runTest {
        val repo = repository()
        repo.refresh(admin = true)

        val admin = repo.observe().first()!!.details.admin!!
        assertThat(admin.latestVersion).isEqualTo("3.33.0")
        assertThat(admin.updateAvailable).isTrue()
        assertThat(admin.emailReady).isTrue()
        assertThat(admin.baseUrlSet).isFalse()
        assertThat(admin.ssoReady).isEqualTo(true)
        assertThat(admin.people).isEqualTo(5)
        assertThat(admin.households).isEqualTo(2)
        assertThat(admin.database).isEqualTo("postgres")
        assertThat(admin.defaultGroup).isEqualTo("Rincon family")
        assertThat(admin.buildId).isEqualTo("a3f9c21e")
        assertThat(admin.storageUsed).isEqualTo("1.2 GB")
        assertThat(admin.unusedImages).isEqualTo(37)
        assertThat(admin.backupCount).isEqualTo(2)
        assertThat(admin.newestBackup).isEqualTo(LocalDateTime(2026, 12, 14, 3, 0))
    }

    @Test
    fun anAdminCallThatFailsKeepsWhatWasKnown() = runTest {
        val repo = repository()
        repo.refresh(admin = true)
        failing += "/api/admin/maintenance"
        failing += "/api/admin/about/statistics"

        val result = repo.refresh(admin = true)

        assertThat(result.isRight()).isTrue()
        val admin = repo.observe().first()!!.details.admin!!
        assertThat(admin.storageUsed).isEqualTo("1.2 GB")
        assertThat(admin.people).isEqualTo(5)
    }

    @Test
    fun aServerThatDoesNotAnswerKeepsTheLastDetails() = runTest {
        val repo = repository()
        repo.refresh(admin = false)
        aboutStatus = HttpStatusCode.ServiceUnavailable

        val result = repo.refresh(admin = false)

        assertThat(result.isLeft()).isTrue()
        assertThat(repo.observe().first()).isNotNull()
    }

    @Test
    fun aTestEmailGoesToTheGivenAddress() = runTest {
        val result = repository().sendTestEmail(" juan@example.com ")

        assertThat(result.isRight()).isTrue()
        assertThat(emailBody).isEqualTo("""{"email":"juan@example.com"}""")
    }

    @Test
    fun aRefusedTestEmailCarriesMealiesReason() = runTest {
        emailAnswer = """{"success":false,"error":"(535, '5.7.8 Username and Password not accepted')"}"""

        val result = repository().sendTestEmail("juan@example.com")

        assertThat(result).isEqualTo(
            Either.Left(EmailTestFailure.Rejected("(535, '5.7.8 Username and Password not accepted')"))
        )
    }

    @Test
    fun aTestEmailThatNeverArrivesIsANetworkFailure() = runTest {
        failing += "/api/admin/email"

        assertThat(repository().sendTestEmail("juan@example.com")).isEqualTo(Either.Left(EmailTestFailure.Network))
    }

    @Test
    fun backupTimesAreReadInSeveralShapes() {
        assertThat(parseBackupDate("2026-12-14T03:00:00.123456")).isEqualTo(LocalDateTime(2026, 12, 14, 3, 0))
        assertThat(parseBackupDate("2026-12-14 03:00:00")).isEqualTo(LocalDateTime(2026, 12, 14, 3, 0))
        assertThat(parseBackupDate("garbage")).isNull()
    }
}
