package dev.juanrincon.opensimmer.profile.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandlerNoContent
import dev.juanrincon.opensimmer.profile.data.remote.dto.ChangePasswordDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.CreateTokenDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.CreatedTokenDto
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.serialization.json.JsonObject

/** The signed-in user's own account: details, password, photo and API tokens. */
internal class AccountNetworkClient(private val client: HttpClient) {

    /**
     * `GET /api/users/self` as raw JSON. Saving details sends the whole user back (Mealie's update
     * takes every field, permissions included), so the fields the app doesn't model must survive.
     */
    suspend fun getSelfRaw(): Either<DataError.NetworkError<Unit>, JsonObject> =
        arrowNetworkHandler { client.get("/api/users/self") }

    /** `PUT /api/users/{id}`; a 400 means Mealie refused it, e.g. a username or email already in use. */
    suspend fun updateUser(id: String, user: JsonObject): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            client.put("/api/users/$id") {
                contentType(ContentType.Application.Json)
                setBody(user)
            }
        }

    /** `PUT /api/users/password`; a 400 means the current password is wrong. */
    suspend fun changePassword(current: String, new: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            client.put("/api/users/password") {
                contentType(ContentType.Application.Json)
                setBody(ChangePasswordDto(currentPassword = current, newPassword = new))
            }
        }

    /** `POST /api/users/{id}/image`. Mealie converts whatever it gets to WebP. */
    suspend fun uploadPhoto(id: String, bytes: ByteArray, extension: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            client.post("/api/users/$id/image") {
                setBody(
                    MultiPartFormDataContent(
                        formData {
                            append("profile", bytes, Headers.build {
                                append(HttpHeaders.ContentType, "image/$extension")
                                append(HttpHeaders.ContentDisposition, "filename=\"profile.$extension\"")
                            })
                        }
                    )
                )
            }
        }

    suspend fun createToken(name: String): Either<DataError.NetworkError<Unit>, CreatedTokenDto> =
        arrowNetworkHandler {
            client.post("/api/users/api-tokens") {
                contentType(ContentType.Application.Json)
                setBody(CreateTokenDto(name))
            }
        }

    suspend fun deleteToken(id: Int): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent { client.delete("/api/users/api-tokens/$id") }
}
