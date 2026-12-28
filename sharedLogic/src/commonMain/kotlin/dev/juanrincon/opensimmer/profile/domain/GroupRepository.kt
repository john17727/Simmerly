package dev.juanrincon.opensimmer.profile.domain

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** The signed-in user's group: its name, privacy and AI providers, shared by every household in it. */
interface GroupRepository {
    /** As last synced, or null before the first successful sync. */
    fun observe(): Flow<GroupDetails?>

    suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit>

    /** Shows [change] at once and saves it; on failure the cache goes back. Needs "Manage group". */
    suspend fun updatePreferences(
        change: (GroupPreferences) -> GroupPreferences,
    ): Either<DataError.NetworkError<Unit>, Unit>

    /** Like [updatePreferences], for the provider roles and "Tidy up other imports". */
    suspend fun updateAi(change: (AiSettings) -> AiSettings): Either<DataError.NetworkError<Unit>, Unit>

    /** Needs "Manage group". */
    suspend fun provider(id: String): Either<DataError.NetworkError<Unit>, AiProvider>

    /** Creates a provider when [id] is null, otherwise updates it; then refreshes the group. */
    suspend fun saveProvider(id: String?, draft: AiProviderDraft): Either<DataError.NetworkError<Unit>, AiProvider>

    suspend fun deleteProvider(id: String): Either<DataError.NetworkError<Unit>, Unit>

    /** Tries [draft] without saving it; with [id], as changes to that saved provider. */
    suspend fun testProvider(id: String?, draft: AiProviderDraft): Either<DataError.NetworkError<Unit>, AiTestResult>

    /** The prompts as last fetched this session; null until [refreshPrompts] succeeds. */
    fun observePrompts(): Flow<AiPrompts?>

    /** Needs "Manage group", and Mealie 3.30 or newer. */
    suspend fun refreshPrompts(): Either<DataError.NetworkError<Unit>, AiPrompts>

    /** Adds to or replaces prompt [name]; [GLOBAL_PROMPT] can only be added to. [content] can't be blank. */
    suspend fun savePrompt(name: String, mode: PromptMode, content: String): Either<DataError.NetworkError<Unit>, AiPrompts>

    /** Back to Mealie's prompt; for [GLOBAL_PROMPT], clears the instructions. */
    suspend fun resetPrompt(name: String): Either<DataError.NetworkError<Unit>, AiPrompts>

    /** Admins only. */
    suspend fun rename(name: String): Either<DataError.NetworkError<Unit>, Unit>
}

data class GroupDetails(
    val id: String,
    val name: String,
    /** Null when the server didn't say. */
    val householdCount: Int?,
    val memberCount: Int?,
    val preferences: GroupPreferences,
    /** Null on servers without AI providers. */
    val ai: AiSettings?,
    val lastSyncedAt: Instant?,
)

data class GroupPreferences(
    val privateGroup: Boolean = true,
    val showAnnouncements: Boolean = true,
)

/** What each AI task uses, by provider id. Without a [main] provider, AI features are off. */
data class AiSettings(
    val main: String? = null,
    val photos: String? = null,
    val videos: String? = null,
    val enrichNonAiImports: Boolean = false,
    val providers: List<AiProviderSummary> = emptyList(),
) {
    val enabled: Boolean get() = main != null

    fun providerFor(role: AiRole): String? = when (role) {
        AiRole.Main -> main
        AiRole.Photos -> photos
        AiRole.Videos -> videos
    }

    fun with(role: AiRole, providerId: String?): AiSettings = when (role) {
        AiRole.Main -> copy(main = providerId)
        AiRole.Photos -> copy(photos = providerId)
        AiRole.Videos -> copy(videos = providerId)
    }

    fun rolesOf(providerId: String): List<AiRole> = AiRole.entries.filter { providerFor(it) == providerId }
}

/** The AI tasks a provider can be picked for, in the order Group settings shows them. */
enum class AiRole { Main, Photos, Videos }

data class AiProviderSummary(val id: String, val name: String)

/** A saved provider. Its API key is never sent back, and header and parameter values stay hidden. */
data class AiProvider(
    val id: String,
    val name: String,
    val baseUrl: String?,
    val model: String,
    val timeout: Int,
    val headerNames: List<String>,
    val paramNames: List<String>,
)

/**
 * A provider as typed. A blank [apiKey] keeps the saved key. In [headers] and [params] a null value
 * keeps the saved one, which only works while the base URL is unchanged.
 */
data class AiProviderDraft(
    val name: String,
    val baseUrl: String?,
    val apiKey: String,
    val model: String,
    val timeout: Int,
    val headers: Map<String, String?> = emptyMap(),
    val params: Map<String, String?> = emptyMap(),
)

data class AiTestResult(val success: Boolean, val message: String?, val supportsImages: Boolean?)

/** The name Mealie uses for the instructions added to every recipe prompt. */
const val GLOBAL_PROMPT = "global"

/** Mealie caps each prompt's text. */
const val PROMPT_MAX_LENGTH = 20_000

enum class PromptMode { Append, Override }

/** What Mealie tells the AI provider for one task, and the group's changes to it. */
data class AiPrompt(
    val name: String,
    /** System prompts copy the source faithfully; the global instructions don't apply to them. */
    val isSystem: Boolean,
    val defaultContent: String,
    /** Null while Mealie's prompt is used as is. */
    val mode: PromptMode? = null,
    val content: String? = null,
    /** Mealie's prompt changed after the group replaced it. */
    val defaultChanged: Boolean = false,
)

data class AiPrompts(
    val globalInstructions: String? = null,
    val prompts: List<AiPrompt> = emptyList(),
) {
    val changedCount: Int get() = prompts.count { it.mode != null }
}
