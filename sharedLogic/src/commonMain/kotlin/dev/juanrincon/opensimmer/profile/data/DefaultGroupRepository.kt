package dev.juanrincon.opensimmer.profile.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.CacheMetadataDao
import dev.juanrincon.opensimmer.profile.data.local.GroupSettingsDao
import dev.juanrincon.opensimmer.profile.data.local.GroupSettingsEntity
import dev.juanrincon.opensimmer.profile.data.remote.GroupNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiPromptDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiPromptUpdateDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiPromptsDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderSettingsDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderSettingsUpdateDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderSummaryDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.AiProviderWriteDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.GroupPreferencesDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.GroupSelfDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.REDACTED
import dev.juanrincon.opensimmer.profile.data.remote.dto.RenameGroupDto
import dev.juanrincon.opensimmer.profile.domain.AiPrompt
import dev.juanrincon.opensimmer.profile.domain.AiPrompts
import dev.juanrincon.opensimmer.profile.domain.AiProvider
import dev.juanrincon.opensimmer.profile.domain.AiProviderDraft
import dev.juanrincon.opensimmer.profile.domain.AiProviderSummary
import dev.juanrincon.opensimmer.profile.domain.AiSettings
import dev.juanrincon.opensimmer.profile.domain.AiTestResult
import dev.juanrincon.opensimmer.profile.domain.GroupDetails
import dev.juanrincon.opensimmer.profile.domain.GroupPreferences
import dev.juanrincon.opensimmer.profile.domain.GroupRepository
import dev.juanrincon.opensimmer.profile.domain.PromptMode
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlin.time.Instant

internal class DefaultGroupRepository(
    private val dao: GroupSettingsDao,
    private val cacheMetadataDao: CacheMetadataDao,
    private val client: GroupNetworkClient,
    private val freshness: Freshness,
) : GroupRepository, ResettableCache {

    // One save at a time, so a failed one rolls back to what the server last accepted.
    private val saving = Mutex()

    // Prompts aren't cached on disk: they're only shown to managers, online.
    private val prompts = MutableStateFlow<AiPrompts?>(null)

    /** Sign-out: the next account must not see this group's prompts. */
    override suspend fun reset() {
        prompts.value = null
    }

    override fun observe(): Flow<GroupDetails?> =
        combine(dao.observe(), cacheMetadataDao.observe(CacheKeys.GROUP)) { entity, metadata ->
            entity?.toDomain(metadata?.lastSyncedAt)
        }

    override suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit> = coroutineScope {
        // The counts are a nicety: a server that refuses them still shows the rest.
        val households = async { client.householdCount().getOrNull()?.total }
        val members = async { client.memberCount().getOrNull()?.total }
        either {
            val group = client.getSelf().bind()
            val previous = dao.get()
            dao.upsert(
                group.toEntity(
                    householdCount = households.await() ?: previous?.householdCount,
                    memberCount = members.await() ?: previous?.memberCount,
                )
            )
            freshness.markSynced(CacheKeys.GROUP)
        }
    }

    override suspend fun updatePreferences(
        change: (GroupPreferences) -> GroupPreferences,
    ): Either<DataError.NetworkError<Unit>, Unit> = saving.withLock {
        val saved = dao.get() ?: return DataError.NetworkError.Unknown.left()
        val prefs = change(saved.preferences())
        val next = saved.copy(privateGroup = prefs.privateGroup, showAnnouncements = prefs.showAnnouncements)
        dao.upsert(next)
        client.updatePreferences(GroupPreferencesDto(next.privateGroup, next.showAnnouncements))
            .map { accepted ->
                dao.upsert(next.copy(privateGroup = accepted.privateGroup, showAnnouncements = accepted.showAnnouncements))
            }
            .onLeft { dao.upsert(saved) }
    }

    override suspend fun updateAi(change: (AiSettings) -> AiSettings): Either<DataError.NetworkError<Unit>, Unit> =
        saving.withLock {
            val saved = dao.get() ?: return DataError.NetworkError.Unknown.left()
            val ai = change(saved.aiSettings())
            val next = saved.copy(
                defaultProviderId = ai.main,
                imageProviderId = ai.photos,
                audioProviderId = ai.videos,
                enrichNonAiImports = ai.enrichNonAiImports,
            )
            dao.upsert(next)
            client.updateAiSettings(
                AiProviderSettingsUpdateDto(
                    defaultProviderId = ai.main,
                    imageProviderId = ai.photos,
                    audioProviderId = ai.videos,
                    enrichNonAiImports = ai.enrichNonAiImports,
                )
            )
                .map { accepted -> dao.upsert(next.withAi(accepted)) }
                .onLeft { dao.upsert(saved) }
        }

    override suspend fun provider(id: String): Either<DataError.NetworkError<Unit>, AiProvider> =
        client.getProvider(id).map { it.toDomain() }

    override suspend fun saveProvider(
        id: String?,
        draft: AiProviderDraft,
    ): Either<DataError.NetworkError<Unit>, AiProvider> = either {
        val body = draft.toDto()
        val saved = if (id == null) client.createProvider(body).bind() else client.updateProvider(id, body).bind()
        // The provider list and role names live in the group's settings.
        refresh()
        saved.toDomain()
    }

    override suspend fun deleteProvider(id: String): Either<DataError.NetworkError<Unit>, Unit> = either {
        client.deleteProvider(id).bind()
        refresh()
    }

    override suspend fun testProvider(
        id: String?,
        draft: AiProviderDraft,
    ): Either<DataError.NetworkError<Unit>, AiTestResult> =
        client.testProvider(id, draft.toDto()).map { AiTestResult(it.success, it.message, it.supportsImages) }

    override fun observePrompts(): Flow<AiPrompts?> = prompts.asStateFlow()

    override suspend fun refreshPrompts(): Either<DataError.NetworkError<Unit>, AiPrompts> =
        client.prompts().map(::keepPrompts)

    override suspend fun savePrompt(
        name: String,
        mode: PromptMode,
        content: String,
    ): Either<DataError.NetworkError<Unit>, AiPrompts> =
        client.savePrompt(name, AiPromptUpdateDto(mode.wire(), content)).map(::keepPrompts)

    override suspend fun resetPrompt(name: String): Either<DataError.NetworkError<Unit>, AiPrompts> =
        client.resetPrompt(name).map(::keepPrompts)

    private fun keepPrompts(dto: AiPromptsDto): AiPrompts = dto.toDomain().also { prompts.value = it }

    override suspend fun rename(name: String): Either<DataError.NetworkError<Unit>, Unit> = saving.withLock {
        val saved = dao.get() ?: return DataError.NetworkError.Unknown.left()
        val trimmed = name.trim()
        client.rename(RenameGroupDto(id = saved.groupId, name = trimmed))
            .map { dao.upsert(saved.copy(name = trimmed)) }
    }
}

private val json = Json { ignoreUnknownKeys = true }

private fun GroupSelfDto.toEntity(householdCount: Int?, memberCount: Int?): GroupSettingsEntity {
    val ai = aiProviderSettings
    return GroupSettingsEntity(
        groupId = id,
        name = name,
        householdCount = householdCount,
        memberCount = memberCount,
        privateGroup = preferences?.privateGroup ?: true,
        showAnnouncements = preferences?.showAnnouncements ?: true,
        aiSupported = ai != null,
        defaultProviderId = null,
        imageProviderId = null,
        audioProviderId = null,
        enrichNonAiImports = false,
        providersJson = "[]",
    ).let { if (ai != null) it.withAi(ai) else it }
}

private fun GroupSettingsEntity.withAi(ai: AiProviderSettingsDto) = copy(
    aiSupported = true,
    defaultProviderId = ai.defaultProviderId,
    imageProviderId = ai.imageProviderId,
    audioProviderId = ai.audioProviderId,
    enrichNonAiImports = ai.enrichNonAiImports,
    providersJson = json.encodeToString(ai.providers),
)

private fun GroupSettingsEntity.preferences() = GroupPreferences(privateGroup, showAnnouncements)

private fun GroupSettingsEntity.aiSettings() = AiSettings(
    main = defaultProviderId,
    photos = imageProviderId,
    videos = audioProviderId,
    enrichNonAiImports = enrichNonAiImports,
    providers = runCatching { json.decodeFromString<List<AiProviderSummaryDto>>(providersJson) }
        .getOrDefault(emptyList())
        .map { AiProviderSummary(it.id, it.name) },
)

private fun GroupSettingsEntity.toDomain(lastSyncedAt: Instant?) = GroupDetails(
    id = groupId,
    name = name,
    householdCount = householdCount,
    memberCount = memberCount,
    preferences = preferences(),
    ai = if (aiSupported) aiSettings() else null,
    lastSyncedAt = lastSyncedAt,
)

private fun AiProviderDto.toDomain() = AiProvider(
    id = id,
    name = name,
    baseUrl = baseUrl,
    model = model,
    timeout = timeout,
    headerNames = requestHeaders.keys.toList(),
    paramNames = requestParams.keys.toList(),
)

private fun AiProviderDraft.toDto() = AiProviderWriteDto(
    name = name.trim(),
    baseUrl = baseUrl?.trim()?.takeIf { it.isNotEmpty() },
    model = model.trim(),
    timeout = timeout,
    requestHeaders = headers.mapValues { [_, value] -> value ?: REDACTED },
    requestParams = params.mapValues { [_, value] -> value ?: REDACTED },
    apiKey = apiKey.trim(),
)

private fun AiPromptsDto.toDomain() = AiPrompts(
    globalInstructions = globalInstructions?.takeIf { it.isNotBlank() },
    prompts = prompts.map { it.toDomain() },
)

private fun AiPromptDto.toDomain() = AiPrompt(
    name = name,
    isSystem = isSystem,
    defaultContent = defaultContent,
    mode = when (mode) {
        "append" -> PromptMode.Append
        "override" -> PromptMode.Override
        else -> null
    },
    content = content,
    defaultChanged = defaultChanged,
)

private fun PromptMode.wire() = when (this) {
    PromptMode.Append -> "append"
    PromptMode.Override -> "override"
}
