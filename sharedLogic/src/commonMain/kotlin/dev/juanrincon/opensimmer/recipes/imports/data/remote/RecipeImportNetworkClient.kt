package dev.juanrincon.opensimmer.recipes.imports.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandlerNoContent
import dev.juanrincon.opensimmer.core.data.remote.mapTransportException
import dev.juanrincon.opensimmer.core.utils.DeviceLanguage
import dev.juanrincon.opensimmer.core.utils.deviceLanguage
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportFile
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.server.data.remote.errorMessage
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.FormBuilder
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.fromHttpToGmtDate
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readLine
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** How sending an import ended. */
internal sealed interface SendResult {
    data class Done(val slug: String) : SendResult
    data class Failed(val error: ImportError) : SendResult

    /** The server may have taken it, but the answer never came. It must not be sent again. */
    data object Dropped : SendResult
}

/** Mealie's recipe import endpoints. */
internal class RecipeImportNetworkClient(
    private val client: HttpClient,
    private val language: () -> DeviceLanguage = ::deviceLanguage,
    /** The stream sends a sign of life every 15 seconds; without one for this long it is gone. */
    private val stallMillis: Long = 60_000,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Whether the server answers at all. */
    suspend fun ping(): Boolean =
        arrowNetworkHandlerNoContent<Unit> { client.get("/api/app/about") }.isRight()

    /**
     * Sends [source] and stays until the server is done with it. [onStarted] gets the server's time
     * once it has taken the import, and [onProgress] each step it reports.
     */
    suspend fun send(
        source: ImportSource,
        onStarted: suspend (Instant?) -> Unit,
        onProgress: suspend (String) -> Unit,
    ): SendResult = when (source) {
        is ImportSource.Link -> streamOrPlain("/api/recipes/create/url", onStarted, onProgress) {
            setBody(ImportUrlDto(source.url, source.includeTags, source.includeCategories))
        }
        is ImportSource.Page -> streamOrPlain("/api/recipes/create/html-or-json", onStarted, onProgress) {
            setBody(ImportPageDto(source.data, source.url, source.includeTags, source.includeCategories))
        }
        is ImportSource.Ai -> streamOrPlain("/api/recipes/create/ai", onStarted, onProgress) {
            setBody(MultiPartFormDataContent(formData {
                if (source.text.isNotBlank()) append("content", source.text)
                source.translateTo?.let { append("translateLanguage", it) }
                append("createNewOrganizers", source.createOrganizers.toString())
                source.photos.forEach { file("images", it) }
                source.documents.forEach { file("documents", it) }
            }))
        }
        is ImportSource.Archive -> attempt {
            plain("/api/recipes/create/zip", onStarted) {
                setBody(MultiPartFormDataContent(formData { file("archive", source.file) }))
            }
        }
        is ImportSource.Several -> error("A list of links goes through sendSeveral")
    }

    /** Hands over a list of links. Returns the report the server writes its results to. */
    suspend fun sendSeveral(source: ImportSource.Several): Either<ImportError, String> {
        val tags = source.tags.map { it.toDto() }
        val categories = source.categories.map { it.toDto() }
        return answer {
            client.post("/api/recipes/create/url/bulk") {
                importCall()
                setBody(ImportBulkDto(source.links.map { ImportBulkItemDto(it, tags, categories) }))
            }.accepted().body<ImportBulkStartedDto>().reportId
        }
    }

    suspend fun report(id: String): Either<ImportError, ImportReportDto> =
        answer { client.get("/api/groups/reports/$id").accepted().body() }

    /** Servers from before progress streams have the same import without `/stream`. */
    private suspend fun streamOrPlain(
        path: String,
        onStarted: suspend (Instant?) -> Unit,
        onProgress: suspend (String) -> Unit,
        body: HttpRequestBuilder.() -> Unit,
    ): SendResult {
        val streamed = attempt {
            client.preparePost("$path/stream") {
                importCall()
                body()
            }.execute { response ->
                response.accepted()
                onStarted(response.serverTime())
                readEvents(response.bodyAsChannel(), onProgress)
            }
        }
        return if (streamed == SendResult.Failed(ImportError.Unsupported)) attempt { plain(path, onStarted, body) } else streamed
    }

    /** One request that answers with the slug when the import is over. */
    private suspend fun plain(
        path: String,
        onStarted: suspend (Instant?) -> Unit,
        body: HttpRequestBuilder.() -> Unit,
    ): SendResult = client.preparePost(path) {
        importCall()
        // Nothing comes back until the recipe is saved, so silence means little here.
        timeout {
            requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            socketTimeoutMillis = PLAIN_STALL_MILLIS
        }
        body()
    }.execute { response ->
        response.accepted()
        onStarted(response.serverTime())
        val slug = json.decodeFromString<String>(response.bodyAsText())
        SendResult.Done(slug)
    }

    /** Reads server-sent events up to `done` or `error`. Other lines, such as pings, are skipped. */
    private suspend fun readEvents(channel: ByteReadChannel, onProgress: suspend (String) -> Unit): SendResult {
        var event = ""
        val data = StringBuilder()
        while (true) {
            // Not every engine applies the socket timeout, hence the second watch on silence.
            val line = withTimeoutOrNull(stallMillis.milliseconds) { channel.readLine() } ?: return SendResult.Dropped
            when {
                line.startsWith("event:") -> event = line.removePrefix("event:").trim()
                line.startsWith("data:") -> {
                    if (data.isNotEmpty()) data.append('\n')
                    data.append(line.removePrefix("data:").removePrefix(" "))
                }
                line.isEmpty() -> {
                    val content = runCatching { json.decodeFromString<ImportEventDto>(data.toString()) }.getOrNull()
                    when (event) {
                        "progress" -> content?.message?.takeIf { it.isNotBlank() }?.let { onProgress(it) }
                        "done" -> return content?.slug?.let { SendResult.Done(it) } ?: SendResult.Dropped
                        "error" -> return SendResult.Failed(importError(content?.message))
                    }
                    event = ""
                    data.clear()
                }
            }
        }
    }

    private fun HttpRequestBuilder.importCall() {
        header(HttpHeaders.AcceptLanguage, language().tag)
        timeout {
            requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            socketTimeoutMillis = stallMillis
        }
    }

    private suspend fun attempt(block: suspend () -> SendResult): SendResult = try {
        block()
    } catch (e: Refusal) {
        e.error?.let { SendResult.Failed(it) } ?: SendResult.Dropped
    } catch (e: Exception) {
        // Only this coroutine's own cancellation goes through; Ktor also uses it for lost connections.
        currentCoroutineContext().ensureActive()
        if (e.neverSent()) SendResult.Failed(ImportError.Unreachable) else SendResult.Dropped
    }

    private suspend fun <T> answer(block: suspend () -> T): Either<ImportError, T> = try {
        block().right()
    } catch (e: Refusal) {
        (e.error ?: ImportError.Unreachable).left()
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        val error = mapTransportException<Unit>(e)
        (if (error == DataError.NetworkError.Serialization) ImportError.Rejected(null) else ImportError.Unreachable).left()
    }

    private fun Exception.neverSent(): Boolean = this !is SocketTimeoutException &&
        when (mapTransportException<Unit>(this)) {
            DataError.NetworkError.NoInternet, DataError.NetworkError.UnresolvedAddress -> true
            else -> false
        }

    /** A null [error]: a proxy gave up waiting, which says nothing about the import. */
    private class Refusal(val error: ImportError?) : Exception()

    private suspend fun HttpResponse.accepted(): HttpResponse {
        if (status.isSuccess()) return this
        throw Refusal(
            when (status.value) {
                401, 403 -> ImportError.NotAllowed
                404, 405 -> ImportError.Unsupported
                413 -> ImportError.TooLarge
                502, 503 -> ImportError.Unreachable
                408, 504, 524 -> null
                else -> importError(errorMessage(runCatching { bodyAsText() }.getOrNull()))
            }
        )
    }

    private fun HttpResponse.serverTime(): Instant? = headers[HttpHeaders.Date]?.let { date ->
        runCatching { Instant.fromEpochMilliseconds(date.fromHttpToGmtDate().timestamp) }.getOrNull()
    }

    private fun Organizer.toDto() = ImportOrganizerDto(id, name)

    private fun FormBuilder.file(key: String, file: ImportFile) = append(key, file.bytes, Headers.build {
        append(HttpHeaders.ContentType, MIME_TYPES[file.extension] ?: "application/octet-stream")
        val name = file.name.filterNot { it == '"' || it == '\\' || it.isISOControl() }
        append(HttpHeaders.ContentDisposition, "filename=\"$name\"")
    })

    private companion object {
        const val PLAIN_STALL_MILLIS = 300_000L

        val MIME_TYPES = mapOf(
            "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png", "webp" to "image/webp",
            "gif" to "image/gif", "heic" to "image/heic", "heif" to "image/heif", "avif" to "image/avif",
            "pdf" to "application/pdf",
            "doc" to "application/msword",
            "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "odt" to "application/vnd.oasis.opendocument.text",
            "rtf" to "application/rtf", "md" to "text/markdown", "txt" to "text/plain",
            "zip" to "application/zip",
        )
    }
}

/** Link and page imports fail with one of Mealie's codes, the AI ones with text for people. */
internal fun importError(message: String?): ImportError = when {
    message == null -> ImportError.Rejected(null)
    "BAD_RECIPE_DATA" in message || "NO_RECIPE_DATA" in message -> ImportError.NoRecipe
    "CONNECTION_ERROR" in message -> ImportError.SiteUnreachable
    else -> ImportError.Rejected(message)
}
