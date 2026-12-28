package dev.juanrincon.opensimmer.profile.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandlerNoContent
import dev.juanrincon.opensimmer.core.data.remote.dto.ItemListDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.HouseholdMemberDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.SetPermissionsDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.HouseholdPreferencesFullDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.HouseholdSelfDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.RenameHouseholdDto
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.JsonObject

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

    /** Needs "Manage group"; everyone else gets a 403 and only sees names from [getSelf]. */
    suspend fun getMembers(): Either<DataError.NetworkError<Unit>, ItemListDto<HouseholdMemberDto>> =
        arrowNetworkHandler {
            client.get("/api/households/members") {
                parameter("page", 1)
                parameter("perPage", -1)
            }
        }

    /** Needs "Manage group". */
    suspend fun setPermissions(body: SetPermissionsDto): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            client.put("/api/households/permissions") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    /** Admin only, as raw JSON: moving someone sends the whole user back with a new household. */
    suspend fun getUserRaw(id: String): Either<DataError.NetworkError<Unit>, JsonObject> =
        arrowNetworkHandler { client.get("/api/admin/users/$id") }

    /** Admin only. Mealie replaces every field, and picks the household by its name. */
    suspend fun updateUserRaw(id: String, user: JsonObject): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            client.put("/api/admin/users/$id") {
                contentType(ContentType.Application.Json)
                setBody(user)
            }
        }

    /** Admin only; removes the account from Mealie entirely. */
    suspend fun deleteUser(id: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent { client.delete("/api/admin/users/$id") }
}
