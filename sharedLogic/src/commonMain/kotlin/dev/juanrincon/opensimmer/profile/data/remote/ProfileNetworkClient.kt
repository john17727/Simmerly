package dev.juanrincon.opensimmer.profile.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import dev.juanrincon.opensimmer.profile.data.remote.dto.AdminAboutDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AppInfoDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.HouseholdStatisticsDto
import io.ktor.client.HttpClient
import io.ktor.client.request.get

internal class ProfileNetworkClient(private val client: HttpClient) {

    suspend fun getStatistics(): Either<DataError.NetworkError<Unit>, HouseholdStatisticsDto> =
        arrowNetworkHandler { client.get("/api/households/statistics") }

    suspend fun getAppInfo(): Either<DataError.NetworkError<Unit>, AppInfoDto> =
        arrowNetworkHandler { client.get("/api/app/about") }

    suspend fun getAdminAbout(): Either<DataError.NetworkError<Unit>, AdminAboutDto> =
        arrowNetworkHandler { client.get("/api/admin/about") }
}
