package dev.juanrincon.opensimmer.profile.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * `GET /api/groups/self`. [aiProviderSettings] is absent on servers older than Mealie's AI providers
 * (v3.26); everyone in the group gets it here, unlike `/groups/ai-providers/settings`.
 */
@Serializable
internal data class GroupSelfDto(
    val id: String,
    val name: String,
    val slug: String = "",
    val preferences: GroupPreferencesDto? = null,
    val aiProviderSettings: AiProviderSettingsDto? = null,
)

/**
 * `PUT /api/groups/preferences` takes both fields. No defaults: the shared Json omits default values,
 * and a missing field would fall back to Mealie's default instead of the current one.
 */
@Serializable
internal data class GroupPreferencesDto(
    val privateGroup: Boolean,
    val showAnnouncements: Boolean,
)

@Serializable
internal data class AiProviderSettingsDto(
    val defaultProviderId: String? = null,
    val imageProviderId: String? = null,
    val audioProviderId: String? = null,
    val enrichNonAiImports: Boolean = false,
    val providers: List<AiProviderSummaryDto> = emptyList(),
)

@Serializable
internal data class AiProviderSummaryDto(val id: String, val name: String)

/** `PUT /api/groups/ai-providers/settings`: all three ids are required, each may be null. No defaults (see above). */
@Serializable
internal data class AiProviderSettingsUpdateDto(
    val defaultProviderId: String?,
    val imageProviderId: String?,
    val audioProviderId: String?,
    val enrichNonAiImports: Boolean,
)

/**
 * A provider as Mealie returns it. The API key is never returned, and header and parameter values
 * come back as [REDACTED]; sending [REDACTED] back keeps the stored value while the base URL is unchanged.
 */
@Serializable
internal data class AiProviderDto(
    val id: String,
    val name: String,
    val baseUrl: String? = null,
    val model: String,
    val timeout: Int = 300,
    val requestHeaders: Map<String, String> = emptyMap(),
    val requestParams: Map<String, String> = emptyMap(),
)

/**
 * Create, update, and test body. [apiKey] defaults to blank so it is left out of the request when
 * not typed: Mealie then keeps the stored key (and refuses an explicit blank one).
 */
@Serializable
internal data class AiProviderWriteDto(
    val name: String,
    val baseUrl: String?,
    val model: String,
    val timeout: Int,
    val requestHeaders: Map<String, String>,
    val requestParams: Map<String, String>,
    val apiKey: String = "",
)

@Serializable
internal data class AiProviderTestResultDto(
    val success: Boolean,
    val message: String? = null,
    val supportsImages: Boolean? = null,
)

/** Only [total] is read, to count households and people. */
@Serializable
internal data class PageTotalDto(val total: Int? = null)

/** `PUT /api/admin/groups/{id}`: renames only; omitted preferences and AI settings are left alone. */
@Serializable
internal data class RenameGroupDto(val id: String, val name: String)

/** `GET /api/groups/ai-providers/prompts`, and what saving or resetting one answers with. */
@Serializable
internal data class AiPromptsDto(
    /** The text added to every recipe prompt; only ever appended. */
    val globalInstructions: String? = null,
    val prompts: List<AiPromptDto> = emptyList(),
)

@Serializable
internal data class AiPromptDto(
    val name: String,
    val isSystem: Boolean = false,
    val defaultContent: String = "",
    /** "append" or "override"; null while Mealie's prompt is used as is. */
    val mode: String? = null,
    val content: String? = null,
    val defaultChanged: Boolean = false,
)

/** `PUT /api/groups/ai-providers/prompts/{name}`. Mealie refuses blank [content]. */
@Serializable
internal data class AiPromptUpdateDto(val mode: String, val content: String)

internal const val REDACTED = "********"
