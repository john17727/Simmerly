package dev.juanrincon.simmerly.server.data

import arrow.core.Either
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.simmerly.server.data.remote.ServerMaintenanceClient
import dev.juanrincon.simmerly.server.data.remote.errorMessage
import dev.juanrincon.simmerly.server.domain.CleanTarget
import dev.juanrincon.simmerly.server.domain.ServerActionError
import dev.juanrincon.simmerly.server.domain.formatServerSize
import dev.juanrincon.simmerly.server.domain.parseServerSize
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.readRemaining
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.io.Buffer
import kotlinx.io.readByteArray
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.json.Json
import kotlin.test.Test

private const val STORAGE = """{"tempDirSize":"12.0 MB","backupsDirSize":"186.0 MB","groupsDirSize":"24.0 MB",
    "recipesDirSize":"980.0 MB","userDirSize":"6.0 MB"}"""
private const val SUMMARY = """{"dataDirSize":"1.18 GB","cleanableImages":37,"cleanableDirs":5}"""

/** Restore and delete are only sent to this mock, never to a real server. */
class DefaultServerMaintenanceRepositoryTest {

    private val requests = mutableListOf<Pair<HttpMethod, String>>()
    private var backups = mutableListOf(
        """{"name":"a.zip","date":"2026-12-12T18:05:37","size":"48 MB"}""",
        """{"name":"before upgrade.zip","date":"2026-10-02T19:45:00","size":"43 MB"}""",
    )
    private var failWith: Pair<HttpStatusCode, String>? = null
    private val file = ByteArray(300_000) { (it % 251).toByte() }
    private var uploaded: HttpRequestData? = null

    private fun repository(): DefaultServerMaintenanceRepository {
        val engine = MockEngine { req ->
            val path = req.url.encodedPath
            requests += req.method to path
            val json = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            failWith?.let { [status, body] -> return@MockEngine respond(body, status, json) }
            when {
                path == "/api/admin/maintenance/storage" -> respond(STORAGE, HttpStatusCode.OK, json)
                path == "/api/admin/maintenance" -> respond(SUMMARY, HttpStatusCode.OK, json)
                path.startsWith("/api/admin/maintenance/clean/") -> respond("""{"message":"ok"}""", HttpStatusCode.OK, json)
                path == "/api/admin/backups" && req.method == HttpMethod.Get ->
                    respond("""{"imports":[${backups.joinToString()}],"templates":[]}""", HttpStatusCode.OK, json)
                path == "/api/admin/backups" -> {
                    backups += """{"name":"new.zip","date":"2026-12-15T09:41:02","size":"49 MB"}"""
                    respond("", HttpStatusCode.Created)
                }
                path == "/api/admin/backups/upload" -> {
                    uploaded = req
                    respond("""{"message":"ok"}""", HttpStatusCode.OK, json)
                }
                path == "/api/utils/download" -> {
                    assertThat(req.url.parameters["token"]).isEqualTo("t0k3n")
                    respond(file, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/zip"))
                }
                req.method == HttpMethod.Get -> respond("""{"fileToken":"t0k3n"}""", HttpStatusCode.OK, json)
                else -> respond("""{"message":"ok","error":false}""", HttpStatusCode.OK, json)
            }
        }
        val client = HttpClient(engine) {
            install(HttpTimeout)
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
        return DefaultServerMaintenanceRepository(ServerMaintenanceClient(client))
    }

    @Test
    fun storageReadsMealiesSizes() = runTest {
        val report = repository().storage().getOrNull()!!

        assertThat(report.usage.recipes).isEqualTo(980L * 1024 * 1024)
        assertThat(report.usage.total).isEqualTo(1208L * 1024 * 1024)
        assertThat(report.cleanable.images).isEqualTo(37)
        assertThat(report.cleanable.folders).isEqualTo(5)
    }

    @Test
    fun eachCleanupPostsToItsOwnEndpoint() = runTest {
        val repo = repository()
        CleanTarget.entries.forEach { repo.clean(it) }

        assertThat(requests).containsExactly(
            HttpMethod.Post to "/api/admin/maintenance/clean/images",
            HttpMethod.Post to "/api/admin/maintenance/clean/recipe-folders",
            HttpMethod.Post to "/api/admin/maintenance/clean/temp",
        )
    }

    @Test
    fun aRejectionKeepsTheStatusAndMealiesMessage() = runTest {
        failWith = HttpStatusCode.InternalServerError to """{"detail":{"message":"storage is read-only","error":true}}"""

        assertThat(repository().clean(CleanTarget.Images))
            .isEqualTo(Either.Left(ServerActionError.Rejected(500, "storage is read-only")))
    }

    @Test
    fun backupsAreNewestFirstWithSizesInBytes() = runTest {
        val list = repository().backups().getOrNull()!!

        assertThat(list.map { it.name }).containsExactly("a.zip", "before upgrade.zip")
        assertThat(list.first().size).isEqualTo(48L * 1024 * 1024)
    }

    @Test
    fun aNewBackupIsFoundByComparingTheLists() = runTest {
        val made = repository().createBackup().getOrNull()

        assertThat(made?.name).isEqualTo("new.zip")
        assertThat(requests.map { it.first }).containsExactly(HttpMethod.Get, HttpMethod.Post, HttpMethod.Get)
    }

    @Test
    fun namesAreEscapedInThePath() = runTest {
        val repo = repository()
        repo.restoreBackup("before upgrade.zip")
        repo.deleteBackup("before upgrade.zip")

        assertThat(requests).containsExactly(
            HttpMethod.Post to "/api/admin/backups/before%20upgrade.zip/restore",
            HttpMethod.Delete to "/api/admin/backups/before%20upgrade.zip",
        )
    }

    @Test
    fun aDownloadStreamsTheWholeFileIntoTheSinkAndClosesIt() = runTest {
        val sink = ClosingBuffer()

        val result = repository().downloadBackup("a.zip", sink)

        assertThat(result.isRight()).isTrue()
        assertThat(sink.closed).isTrue()
        assertThat(sink.buffer.readByteArray().contentEquals(file)).isTrue()
        assertThat(requests.map { it.second }).containsExactly("/api/admin/backups/a.zip", "/api/utils/download")
    }

    @Test
    fun anUploadSendsTheFileAsArchive() = runTest {
        val result = repository().uploadBackup("old.zip", 11) { Buffer().apply { writeString("zip-content") } }

        assertThat(result.isRight()).isTrue()
        val body = (uploaded!!.body as OutgoingContent.WriteChannelContent).let { content ->
            val channel = ByteChannel(autoFlush = true)
            launch { content.writeTo(channel); channel.flushAndClose() }
            channel.readRemaining().readString()
        }
        assertThat(body).contains("name=\"archive\"")
        assertThat(body).contains("filename=\"old.zip\"")
        assertThat(body).contains("zip-content")
    }

    @Test
    fun errorMessagesAreReadFromEitherShape() {
        assertThat(errorMessage("""{"detail":{"message":"Nope"}}""")).isEqualTo("Nope")
        assertThat(errorMessage("""{"detail":"Not found"}""")).isEqualTo("Not found")
        assertThat(errorMessage("<html>Bad gateway</html>")).isNull()
        assertThat(errorMessage(null)).isNull()
    }

    @Test
    fun sizesRoundTripInMealiesUnits() {
        assertThat(parseServerSize("512 bytes")).isEqualTo(512L)
        assertThat(parseServerSize("1.5 KB")).isEqualTo(1536L)
        assertThat(parseServerSize("nonsense")).isNull()
        assertThat(formatServerSize(980L * 1024 * 1024)).isEqualTo("980 MB")
        assertThat(formatServerSize(1229L * 1024 * 1024)).isEqualTo("1.2 GB")
        assertThat(formatServerSize(28L * 1024 * 1024)).isEqualTo("28 MB")
    }
}

/** A sink that remembers being closed. */
private class ClosingBuffer : kotlinx.io.RawSink {
    val buffer = Buffer()
    var closed = false
    override fun write(source: Buffer, byteCount: Long) = buffer.write(source, byteCount)
    override fun flush() = Unit
    override fun close() {
        closed = true
    }
}
