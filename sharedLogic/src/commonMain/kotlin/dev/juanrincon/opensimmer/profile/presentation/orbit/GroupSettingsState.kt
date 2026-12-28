package dev.juanrincon.opensimmer.profile.presentation.orbit

import dev.juanrincon.opensimmer.profile.domain.AiPrompts
import dev.juanrincon.opensimmer.profile.domain.AiProvider
import dev.juanrincon.opensimmer.profile.domain.AiProviderDraft
import dev.juanrincon.opensimmer.profile.domain.AiRole
import dev.juanrincon.opensimmer.profile.domain.AiSettings
import dev.juanrincon.opensimmer.profile.domain.GroupPreferences
import kotlin.time.Instant

/** A change Mealie refused or never got, kept so the snackbar can say what went back and retry it. */
sealed interface GroupChange {
    data class PrivateGroup(val on: Boolean) : GroupChange

    data class EnrichImports(val on: Boolean) : GroupChange

    /** [previous] is the provider's name the role went back to, or null for none. */
    data class Role(val role: AiRole, val providerId: String?, val previous: String?) : GroupChange
}

/** One request header or parameter in the provider editor. */
data class KeyValueField(
    val key: String,
    val value: String = "",
    /** Saved on the server, so its value is hidden and kept unless a new one is typed. */
    val saved: Boolean = false,
)

enum class KeyValueKind { Header, Param }

sealed interface ProviderTest {
    data object Running : ProviderTest

    data class Connected(val model: String, val supportsImages: Boolean) : ProviderTest

    /** [message] is Mealie's, or null when Mealie itself couldn't be reached. */
    data class Failed(val message: String?) : ProviderTest
}

enum class ProviderField { Name, BaseUrl, ApiKey, Model, Timeout }

data class ProviderEditor(
    /** Null when adding a provider. */
    val id: String? = null,
    /** The saved name, for the editor's title and the delete dialog. */
    val savedName: String = "",
    val savedBaseUrl: String? = null,
    val loading: Boolean = false,
    val name: String = "",
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val timeout: String = DEFAULT_TIMEOUT.toString(),
    val headers: List<KeyValueField> = emptyList(),
    val params: List<KeyValueField> = emptyList(),
    val advancedOpen: Boolean = false,
    val test: ProviderTest? = null,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
    /** Field errors show only once Save or Test has been tried. */
    val showErrors: Boolean = false,
    val confirmDelete: Boolean = false,
    val deleting: Boolean = false,
    val deleteFailed: Boolean = false,
) {
    val isAdd: Boolean get() = id == null

    /** A new base URL means Mealie needs the key and every hidden value again. */
    val baseUrlChanged: Boolean
        get() = !isAdd && baseUrl.trim().ifEmpty { null } != savedBaseUrl?.trim()?.ifEmpty { null }

    val errors: Set<ProviderField>
        get() = buildSet {
            if (name.isBlank()) add(ProviderField.Name)
            if (model.isBlank()) add(ProviderField.Model)
            if (apiKey.isBlank() && (isAdd || baseUrlChanged)) add(ProviderField.ApiKey)
            if (timeout.trim().toIntOrNull()?.takeIf { it >= 0 } == null) add(ProviderField.Timeout)
        }

    /** A saved row whose hidden value no longer counts, or a new row missing its name or value. */
    fun needsValue(field: KeyValueField): Boolean =
        if (field.saved) baseUrlChanged && field.value.isEmpty()
        else field.key.isBlank() != field.value.isEmpty()

    val isValid: Boolean
        get() = errors.isEmpty() && (headers + params).none(::needsValue)

    fun rows(kind: KeyValueKind) = if (kind == KeyValueKind.Header) headers else params

    fun withRows(kind: KeyValueKind, rows: List<KeyValueField>) =
        if (kind == KeyValueKind.Header) copy(headers = rows) else copy(params = rows)

    fun toDraft() = AiProviderDraft(
        name = name,
        baseUrl = baseUrl,
        apiKey = apiKey,
        model = model,
        timeout = timeout.trim().toIntOrNull() ?: DEFAULT_TIMEOUT,
        headers = headers.toDraftMap(),
        params = params.toDraftMap(),
    )

    companion object {
        const val DEFAULT_TIMEOUT = 300

        fun of(provider: AiProvider) = ProviderEditor(
            id = provider.id,
            savedName = provider.name,
            savedBaseUrl = provider.baseUrl,
            name = provider.name,
            baseUrl = provider.baseUrl.orEmpty(),
            model = provider.model,
            timeout = provider.timeout.toString(),
            headers = provider.headerNames.map { KeyValueField(it, saved = true) },
            params = provider.paramNames.map { KeyValueField(it, saved = true) },
        )
    }
}

/** Blank new rows are dropped; a saved row with nothing typed keeps its stored value (null). */
private fun List<KeyValueField>.toDraftMap(): Map<String, String?> =
    filter { it.saved || it.key.isNotBlank() }
        .associate { it.key.trim() to if (it.saved && it.value.isEmpty()) null else it.value }

data class GroupSettingsState(
    /** False until the group has been loaded once (from the cache or the server). */
    val loaded: Boolean = false,
    val name: String = "",
    val householdCount: Int? = null,
    val memberCount: Int? = null,
    val preferences: GroupPreferences = GroupPreferences(),
    /** Null on servers without AI providers; the AI section is hidden then. */
    val ai: AiSettings? = null,
    /** Model and address per provider id, fetched while online for people who can manage the group. */
    val providerDetails: Map<String, AiProvider> = emptyMap(),
    /** For the AI prompts row's summary; null until fetched, or on servers without prompts. */
    val prompts: AiPrompts? = null,
    /** "Manage group": may change these settings. */
    val canManage: Boolean = false,
    /** Only admins can rename a group in Mealie. */
    val isAdmin: Boolean = false,
    val isOffline: Boolean = false,
    val syncedAt: Instant? = null,
    val pickerRole: AiRole? = null,
    val editor: ProviderEditor? = null,
    val renameDialog: RenameDialog? = null,
    val failedChange: GroupChange? = null,
) {
    val canEdit: Boolean get() = canManage && !isOffline && loaded
    val canRename: Boolean get() = isAdmin && !isOffline && loaded

    val aiEnabled: Boolean get() = ai?.enabled == true

    /** The Providers list and the AI prompts row, only for people who can change them, online. */
    val showProviders: Boolean get() = canEdit && ai?.providers?.isNotEmpty() == true

    fun providerName(id: String?): String? = id?.let { pid -> ai?.providers?.firstOrNull { it.id == pid }?.name }

    /** Photos and Videos need a main provider; Main can always be picked. */
    fun canPick(role: AiRole): Boolean = canEdit && (role == AiRole.Main || aiEnabled)
}

sealed interface GroupSettingsIntent {
    /** The two-pane layout keeps the ViewModel between openings, so each opening refreshes. */
    data object Opened : GroupSettingsIntent

    data class PrivateToggled(val on: Boolean) : GroupSettingsIntent
    data class EnrichToggled(val on: Boolean) : GroupSettingsIntent

    data class RoleClicked(val role: AiRole) : GroupSettingsIntent
    data class RolePicked(val providerId: String?) : GroupSettingsIntent
    data object PickerDismissed : GroupSettingsIntent

    data object AddProviderClicked : GroupSettingsIntent
    data class ProviderClicked(val id: String) : GroupSettingsIntent
    data class FieldChanged(val field: ProviderField, val value: String) : GroupSettingsIntent
    data object AdvancedToggled : GroupSettingsIntent
    data class RowAdded(val kind: KeyValueKind) : GroupSettingsIntent
    data class RowChanged(val kind: KeyValueKind, val index: Int, val key: String, val value: String) : GroupSettingsIntent
    /** Replaces a saved row's hidden value with a new one. */
    data class RowReplaced(val kind: KeyValueKind, val index: Int) : GroupSettingsIntent
    data class RowRemoved(val kind: KeyValueKind, val index: Int) : GroupSettingsIntent
    data object TestClicked : GroupSettingsIntent
    data object SaveClicked : GroupSettingsIntent
    data object EditorDismissed : GroupSettingsIntent

    data object DeleteClicked : GroupSettingsIntent
    data object DeleteConfirmed : GroupSettingsIntent
    data object DeleteDismissed : GroupSettingsIntent

    data object RenameClicked : GroupSettingsIntent
    data class RenameChanged(val name: String) : GroupSettingsIntent
    data object RenameConfirmed : GroupSettingsIntent
    data object RenameDismissed : GroupSettingsIntent

    data object RetryClicked : GroupSettingsIntent
    data object FailureShown : GroupSettingsIntent
}
