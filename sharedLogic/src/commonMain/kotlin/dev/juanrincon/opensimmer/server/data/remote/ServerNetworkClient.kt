package dev.juanrincon.opensimmer.server.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

internal class ServerNetworkClient(private val client: HttpClient) {

    suspend fun about(): Either<DataError.NetworkError<Unit>, ServerAboutDto> =
        arrowNetworkHandler { client.get("/api/app/about") }

    suspend fun adminAbout(): Either<DataError.NetworkError<Unit>, ServerAdminAboutDto> =
        arrowNetworkHandler { client.get("/api/admin/about") }

    suspend fun check(): Either<DataError.NetworkError<Unit>, ServerCheckDto> =
        arrowNetworkHandler { client.get("/api/admin/about/check") }

    suspend fun statistics(): Either<DataError.NetworkError<Unit>, ServerStatisticsDto> =
        arrowNetworkHandler { client.get("/api/admin/about/statistics") }

    suspend fun maintenance(): Either<DataError.NetworkError<Unit>, MaintenanceSummaryDto> =
        arrowNetworkHandler { client.get("/api/admin/maintenance") }

    suspend fun backups(): Either<DataError.NetworkError<Unit>, AllBackupsDto> =
        arrowNetworkHandler { client.get("/api/admin/backups") }

    suspend fun sendTestEmail(to: String): Either<DataError.NetworkError<Unit>, EmailSuccessDto> =
        arrowNetworkHandler {
            client.post("/api/admin/email") {
                contentType(ContentType.Application.Json)
                setBody(EmailTestDto(to))
            }
        }
}
