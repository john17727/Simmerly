package dev.juanrincon.opensimmer.profile.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandler
import dev.juanrincon.opensimmer.core.data.remote.arrowNetworkHandlerNoContent
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiPromptUpdateDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiPromptsDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderSettingsDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderSettingsUpdateDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderTestResultDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderWriteDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.GroupPreferencesDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.GroupSelfDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.PageTotalDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.RenameGroupDto
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

private const val AI = "/api/groups/ai-providers"

/**
 * The signed-in user's group. Everything under [AI] needs "Manage group"; `/groups/self` is open to
 * everyone in the group.
 */
internal class GroupNetworkClient(private val client: HttpClient) {

    suspend fun getSelf(): Either<DataError.NetworkError<Unit>, GroupSelfDto> =
        arrowNetworkHandler { client.get("/api/groups/self") }

    suspend fun householdCount(): Either<DataError.NetworkError<Unit>, PageTotalDto> =
        arrowNetworkHandler { client.get("/api/groups/households") { parameter("perPage", 1) } }

    suspend fun memberCount(): Either<DataError.NetworkError<Unit>, PageTotalDto> =
        arrowNetworkHandler { client.get("/api/groups/members") { parameter("perPage", 1) } }

    suspend fun updatePreferences(body: GroupPreferencesDto): Either<DataError.NetworkError<Unit>, GroupPreferencesDto> =
        arrowNetworkHandler {
            client.put("/api/groups/preferences") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    suspend fun updateAiSettings(
        body: AiProviderSettingsUpdateDto,
    ): Either<DataError.NetworkError<Unit>, AiProviderSettingsDto> =
        arrowNetworkHandler {
            client.put("$AI/settings") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    suspend fun getProvider(id: String): Either<DataError.NetworkError<Unit>, AiProviderDto> =
        arrowNetworkHandler { client.get("$AI/providers/$id") }

    suspend fun createProvider(body: AiProviderWriteDto): Either<DataError.NetworkError<Unit>, AiProviderDto> =
        arrowNetworkHandler {
            client.post("$AI/providers") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    suspend fun updateProvider(
        id: String,
        body: AiProviderWriteDto,
    ): Either<DataError.NetworkError<Unit>, AiProviderDto> =
        arrowNetworkHandler {
            client.put("$AI/providers/$id") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    suspend fun deleteProvider(id: String): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent { client.delete("$AI/providers/$id") }

    /** Tests [body] as a new provider, or with [id], as unsaved changes to a saved one. */
    suspend fun testProvider(
        id: String?,
        body: AiProviderWriteDto,
    ): Either<DataError.NetworkError<Unit>, AiProviderTestResultDto> =
        arrowNetworkHandler {
            client.post(if (id == null) "$AI/providers/test" else "$AI/providers/$id/test") {
                contentType(ContentType.Application.Json)
                setBody(body)
                // Mealie waits for the provider to answer, which can take a while for local models.
                timeout { requestTimeoutMillis = TEST_TIMEOUT_MS }
            }
        }

    suspend fun prompts(): Either<DataError.NetworkError<Unit>, AiPromptsDto> =
        arrowNetworkHandler { client.get("$AI/prompts") }

    suspend fun savePrompt(name: String, body: AiPromptUpdateDto): Either<DataError.NetworkError<Unit>, AiPromptsDto> =
        arrowNetworkHandler {
            client.put("$AI/prompts/$name") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    /** Back to Mealie's prompt; for `global`, clears the instructions. */
    suspend fun resetPrompt(name: String): Either<DataError.NetworkError<Unit>, AiPromptsDto> =
        arrowNetworkHandler { client.delete("$AI/prompts/$name") }

    /** Admin only. */
    suspend fun rename(body: RenameGroupDto): Either<DataError.NetworkError<Unit>, Unit> =
        arrowNetworkHandlerNoContent {
            client.put("/api/admin/groups/${body.id}") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    private companion object {
        const val TEST_TIMEOUT_MS = 120_000L
    }
}
