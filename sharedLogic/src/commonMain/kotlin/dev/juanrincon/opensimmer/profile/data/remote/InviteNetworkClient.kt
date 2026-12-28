package dev.juanrincon.opensimmer.profile.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import dev.juanrincon.opensimmer.profile.data.remote.dto.CreateInviteDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.EmailInvitationDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.EmailInvitationResultDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.EmailReadyDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.HouseholdPageDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.InviteTokenDto
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/** Household invitations: links that let someone make a Mealie account in a household. */
internal class InviteNetworkClient(private val client: HttpClient) {

    /** The household's invite links, used up ones included. */
    suspend fun getInvites(): Either<DataError.NetworkError<Unit>, List<InviteTokenDto>> =
        arrowNetworkHandler { client.get("/api/households/invitations") }

    suspend fun createInvite(request: CreateInviteDto): Either<DataError.NetworkError<Unit>, InviteTokenDto> =
        arrowNetworkHandler {
            client.post("/api/households/invitations") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun emailInvite(request: EmailInvitationDto): Either<DataError.NetworkError<Unit>, EmailInvitationResultDto> =
        arrowNetworkHandler {
            client.post("/api/households/invitations/email") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    /** Every household in the user's group. */
    suspend fun getHouseholds(): Either<DataError.NetworkError<Unit>, HouseholdPageDto> =
        arrowNetworkHandler {
            client.get("/api/groups/households") { parameter("perPage", -1) }
        }

    /** Admin-only: whether the server can send email. */
    suspend fun getEmailReady(): Either<DataError.NetworkError<Unit>, EmailReadyDto> =
        arrowNetworkHandler { client.get("/api/admin/email") }
}
