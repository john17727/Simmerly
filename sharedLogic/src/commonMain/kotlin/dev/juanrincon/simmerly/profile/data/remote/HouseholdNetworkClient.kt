package dev.juanrincon.simmerly.profile.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.simmerly.core.data.remote.arrowNetworkHandler
import dev.juanrincon.simmerly.core.data.remote.arrowNetworkHandlerNoContent
import dev.juanrincon.simmerly.profile.data.remote.dto.HouseholdPreferencesFullDto
import dev.juanrincon.simmerly.profile.data.remote.dto.HouseholdSelfDto
import dev.juanrincon.simmerly.profile.data.remote.dto.RenameHouseholdDto
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/** The signed-in user's household: details, shared preferences and (admins only) its name. */
internal class HouseholdNetworkClient(private val client: HttpClient) {

    suspend fun getSelf(): Either<DataError.NetworkError<Unit>, HouseholdSelfDto> =
        arrowNetworkHandler { client.get("/api/households/self") }

    /** Needs "Manage household". Replaces every preference, so [preferences] must be complete. */
    suspend fun updatePreferences(
        preferences: HouseholdPreferencesFullDto,
    ): Either<DataError.NetworkError<Unit>, HouseholdPreferencesFullDto> =
        arrowNetworkHandler {
            client.put("/api/households/preferences") {
                contentType(ContentType.Application.Json)
                setBody(preferences)
            }
        }

    /** Admin only: Mealie has no rename for household managers. */
    suspend fun rename(body: RenameHouseholdDto): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            client.put("/api/admin/households/${body.id}") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
}
