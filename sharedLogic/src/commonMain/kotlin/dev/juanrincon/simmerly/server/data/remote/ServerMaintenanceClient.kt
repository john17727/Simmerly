package dev.juanrincon.simmerly.server.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dev.juanrincon.simmerly.core.data.remote.mapTransportException
import dev.juanrincon.simmerly.server.domain.ServerActionError
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.forms.InputProvider
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CancellationException
import kotlinx.io.Buffer
import kotlinx.io.RawSink
import kotlinx.io.RawSource
import kotlinx.io.buffered
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Mealie's admin maintenance and backup endpoints. */
internal class ServerMaintenanceClient(private val client: HttpClient) {

    suspend fun summary(): Either<ServerActionError, MaintenanceSummaryDto> =
        action { client.get("/api/admin/maintenance").success().body() }

    suspend fun storage(): Either<ServerActionError, MaintenanceStorageDto> =
        action { client.get("/api/admin/maintenance/storage").success().body() }

    suspend fun clean(path: String): Either<ServerActionError, Unit> =
        action { client.post("/api/admin/maintenance/clean/$path") { long() }.success() }

    suspend fun backups(): Either<ServerActionError, AllBackupsDto> =
        action { client.get("/api/admin/backups").success().body() }

    suspend fun createBackup(): Either<ServerActionError, Unit> =
        action { client.post("/api/admin/backups") { long() }.success() }

    suspend fun deleteBackup(name: String): Either<ServerActionError, Unit> =
        action { client.delete("/api/admin/backups/${name.encodeURLPathPart()}").success() }

    suspend fun restoreBackup(name: String): Either<ServerActionError, Unit> =
        action { client.post("/api/admin/backups/${name.encodeURLPathPart()}/restore") { long() }.success() }

    /** Mealie hands out a short-lived token for a backup, then serves the file for that token. */
    suspend fun download(name: String, sink: RawSink): Either<ServerActionError, Unit> = action {
        val token = client.get("/api/admin/backups/${name.encodeURLPathPart()}").success().body<FileTokenDto>().fileToken
        client.prepareGet("/api/utils/download") {
            parameter("token", token)
            long()
        }.execute { response ->
            response.success()
            val channel = response.bodyAsChannel()
            val buffer = Buffer()
            sink.use { out ->
                while (!channel.isClosedForRead) {
                    channel.readRemaining(CHUNK_BYTES).use { chunk -> buffer.transferFrom(chunk) }
                    if (buffer.size > 0) out.write(buffer, buffer.size)
                }
                out.flush()
            }
        }
    }

    suspend fun upload(fileName: String, size: Long?, open: () -> RawSource): Either<ServerActionError, Unit> =
        action {
            client.submitFormWithBinaryData(
                url = "/api/admin/backups/upload",
                formData = formData {
                    append(
                        key = "archive",
                        value = InputProvider(size) { open().buffered() },
                        headers = Headers.build {
                            append(HttpHeaders.ContentType, "application/zip")
                            append(HttpHeaders.ContentDisposition, "filename=\"${fileName.replace("\"", "")}\"")
                        },
                    )
                },
            ) { long() }.success()
        }

    /**
     * Backups, restores, cleanups and file transfers take as long as the server's data does, far past
     * the client's usual limit. Only a stalled connection gives up.
     */
    private fun HttpRequestBuilder.long() = timeout {
        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
        socketTimeoutMillis = STALL_MILLIS
    }

    private suspend fun HttpResponse.success(): HttpResponse {
        if (!status.isSuccess()) throw Rejection(status.value, errorMessage(runCatching { bodyAsText() }.getOrNull()))
        return this
    }

    private class Rejection(val status: Int, override val message: String?) : Exception(message)

    private suspend fun <T> action(block: suspend () -> T): Either<ServerActionError, T> =
        try {
            block().right()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Rejection) {
            ServerActionError.Rejected(e.status, e.message).left()
        } catch (e: Exception) {
            mapTransportException<Unit>(e).toActionError().left()
        }

    private companion object {
        const val CHUNK_BYTES = 64L * 1024
        const val STALL_MILLIS = 120_000L
    }
}

private val lenient = Json { ignoreUnknownKeys = true }

/**
 * Mealie's error text, from `{"detail": {"message": …}}` or `{"detail": "…"}`. Null for a body
 * without one, such as a proxy's HTML error page.
 */
internal fun errorMessage(body: String?): String? {
    val root = body?.let { runCatching { lenient.parseToJsonElement(it) }.getOrNull() } as? JsonObject ?: return null
    val detail: JsonElement = root["detail"] ?: return null
    val text = when (detail) {
        is JsonPrimitive -> detail.contentOrNull
        is JsonObject -> detail["message"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
        else -> null
    }
    return text?.trim()?.takeIf { it.isNotEmpty() }
}

internal fun DataError.NetworkError<*>.toActionError(): ServerActionError = when (this) {
    DataError.NetworkError.NoInternet -> ServerActionError.Offline
    DataError.NetworkError.RequestTimeout,
    DataError.NetworkError.UnresolvedAddress,
    DataError.NetworkError.ServerError -> ServerActionError.Unreachable
    else -> ServerActionError.Rejected(null, null)
}
