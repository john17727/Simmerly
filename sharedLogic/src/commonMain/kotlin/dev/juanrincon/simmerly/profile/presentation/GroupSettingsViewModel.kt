package dev.juanrincon.simmerly.profile.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.simmerly.profile.domain.GroupRepository
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.profile.presentation.orbit.GroupChange
import dev.juanrincon.simmerly.profile.presentation.orbit.GroupSettingsIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.GroupSettingsState
import dev.juanrincon.simmerly.profile.presentation.orbit.KeyValueField
import dev.juanrincon.simmerly.profile.presentation.orbit.ProviderEditor
import dev.juanrincon.simmerly.profile.presentation.orbit.ProviderField
import dev.juanrincon.simmerly.profile.presentation.orbit.ProviderTest
import dev.juanrincon.simmerly.profile.presentation.orbit.RenameDialog
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer

private typealias GroupSyntax = Syntax<GroupSettingsState, Nothing>

/** Group settings: privacy and AI providers, shared by every household in the group. */
class GroupSettingsViewModel(
    private val group: GroupRepository,
    private val profile: ProfileRepository,
) : OrbitContainerHost<GroupSettingsState, GroupSettingsState, Nothing>, ViewModel() {

    override val container: OrbitContainer<GroupSettingsState, GroupSettingsState, Nothing> =
        orbitContainer(initialState = GroupSettingsState()) { observe() }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<GroupSettingsState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: GroupSettingsIntent) {
        when (event) {
            GroupSettingsIntent.Opened -> intent {
                reduce {
                    state.copy(pickerRole = null, editor = null, renameDialog = null, failedChange = null)
                }
                refresh()
            }

            is GroupSettingsIntent.PrivateToggled -> intent {
                if (state.canEdit) save(GroupChange.PrivateGroup(event.on))
            }
            is GroupSettingsIntent.EnrichToggled -> intent {
                if (state.canEdit && state.aiEnabled) save(GroupChange.EnrichImports(event.on))
            }

            is GroupSettingsIntent.RoleClicked -> intent {
                if (state.canPick(event.role)) reduce { state.copy(pickerRole = event.role) }
            }
            is GroupSettingsIntent.RolePicked -> intent {
                val role = state.pickerRole ?: return@intent
                reduce { state.copy(pickerRole = null) }
                val current = state.ai?.providerFor(role)
                if (!state.canEdit || event.providerId == current) return@intent
                save(GroupChange.Role(role, event.providerId, state.providerName(current)))
            }
            GroupSettingsIntent.PickerDismissed -> intent { reduce { state.copy(pickerRole = null) } }

            GroupSettingsIntent.AddProviderClicked -> intent {
                if (state.canEdit) reduce { state.copy(editor = ProviderEditor()) }
            }
            is GroupSettingsIntent.ProviderClicked -> openProvider(event.id)
            is GroupSettingsIntent.FieldChanged -> editEditor {
                when (event.field) {
                    ProviderField.Name -> copy(name = event.value)
                    ProviderField.BaseUrl -> copy(baseUrl = event.value)
                    ProviderField.ApiKey -> copy(apiKey = event.value)
                    ProviderField.Model -> copy(model = event.value)
                    ProviderField.Timeout -> copy(timeout = event.value.filter(Char::isDigit))
                }.copy(test = null, saveFailed = false)
            }
            GroupSettingsIntent.AdvancedToggled -> editEditor { copy(advancedOpen = !advancedOpen) }
            is GroupSettingsIntent.RowAdded -> editEditor {
                withRows(event.kind, rows(event.kind) + KeyValueField(key = ""))
            }
            is GroupSettingsIntent.RowChanged -> editEditor {
                val rows = rows(event.kind)
                val row = rows.getOrNull(event.index) ?: return@editEditor this
                // A saved row's name can't change: Mealie matches hidden values by name.
                val next = if (row.saved) row.copy(value = event.value) else row.copy(key = event.key, value = event.value)
                withRows(event.kind, rows.toMutableList().also { it[event.index] = next }).copy(test = null, saveFailed = false)
            }
            is GroupSettingsIntent.RowReplaced -> editEditor {
                val rows = rows(event.kind)
                val row = rows.getOrNull(event.index) ?: return@editEditor this
                withRows(event.kind, rows.toMutableList().also { it[event.index] = row.copy(key = row.key, saved = false) })
            }
            is GroupSettingsIntent.RowRemoved -> editEditor {
                val rows = rows(event.kind)
                if (event.index !in rows.indices) return@editEditor this
                withRows(event.kind, rows.toMutableList().also { it.removeAt(event.index) }).copy(test = null, saveFailed = false)
            }
            GroupSettingsIntent.TestClicked -> test()
            GroupSettingsIntent.SaveClicked -> saveProvider()
            GroupSettingsIntent.EditorDismissed -> intent {
                val editor = state.editor ?: return@intent
                if (!editor.saving && !editor.deleting) reduce { state.copy(editor = null) }
            }

            GroupSettingsIntent.DeleteClicked -> editEditor {
                if (isAdd) this else copy(confirmDelete = true, deleteFailed = false)
            }
            GroupSettingsIntent.DeleteDismissed -> editEditor {
                if (deleting) this else copy(confirmDelete = false, deleteFailed = false)
            }
            GroupSettingsIntent.DeleteConfirmed -> deleteProvider()

            GroupSettingsIntent.RenameClicked -> intent {
                if (state.canRename) reduce { state.copy(renameDialog = RenameDialog(state.name)) }
            }
            is GroupSettingsIntent.RenameChanged -> intent {
                val dialog = state.renameDialog ?: return@intent
                reduce { state.copy(renameDialog = dialog.copy(name = event.name, failed = false)) }
            }
            GroupSettingsIntent.RenameConfirmed -> rename()
            GroupSettingsIntent.RenameDismissed -> intent {
                if (state.renameDialog?.saving != true) reduce { state.copy(renameDialog = null) }
            }

            GroupSettingsIntent.RetryClicked -> intent {
                val change = state.failedChange ?: return@intent
                reduce { state.copy(failedChange = null) }
                save(change)
            }
            GroupSettingsIntent.FailureShown -> intent { reduce { state.copy(failedChange = null) } }
        }
    }

    private fun observe() = intent {
        combine(group.observe(), profile.observeUser(), group.observePrompts()) { details, user, prompts ->
            Triple(details, user, prompts)
        }
            .collect { [details, user, prompts] ->
                reduce {
                    state.copy(
                        prompts = prompts,
                        loaded = details != null,
                        name = details?.name.orEmpty(),
                        householdCount = details?.householdCount,
                        memberCount = details?.memberCount,
                        preferences = details?.preferences ?: state.preferences,
                        ai = details?.ai,
                        syncedAt = details?.lastSyncedAt,
                        canManage = user?.permissions?.canManage == true,
                        isAdmin = user?.admin == true,
                    )
                }
            }
    }

    private fun refresh() = intent {
        group.refresh()
            .onLeft { reduce { state.copy(isOffline = true) } }
            .onRight {
                reduce { state.copy(isOffline = false) }
                loadProviderDetails()
            }
    }

    /**
     * The provider rows show each one's model; Mealie only lists names, so each is fetched. The AI
     * prompts row's summary comes along; it lands through [GroupRepository.observePrompts].
     */
    private suspend fun GroupSyntax.loadProviderDetails() {
        if (!state.canManage) return
        val ids = state.ai?.providers?.map { it.id }.orEmpty()
        val details = coroutineScope {
            val prompts = async { group.refreshPrompts() }
            val fetched = ids.map { id -> async { group.provider(id).getOrNull() } }.awaitAll()
            prompts.await()
            fetched
        }.filterNotNull().associateBy { it.id }
        reduce { state.copy(providerDetails = details) }
    }

    private fun save(change: GroupChange) = intent {
        when (change) {
            is GroupChange.PrivateGroup -> group.updatePreferences { it.copy(privateGroup = change.on) }
            is GroupChange.EnrichImports -> group.updateAi { it.copy(enrichNonAiImports = change.on) }
            is GroupChange.Role -> group.updateAi { it.with(change.role, change.providerId) }
        }.onLeft { reduce { state.copy(failedChange = change) } }
    }

    private fun openProvider(id: String) = intent {
        if (!state.canEdit) return@intent
        state.providerDetails[id]?.let { provider ->
            reduce { state.copy(editor = ProviderEditor.of(provider)) }
            return@intent
        }
        val name = state.providerName(id).orEmpty()
        reduce { state.copy(editor = ProviderEditor(id = id, savedName = name, name = name, loading = true)) }
        group.provider(id)
            .onRight { provider ->
                reduce {
                    if (state.editor?.id != id) state
                    else state.copy(
                        editor = ProviderEditor.of(provider),
                        providerDetails = state.providerDetails + (id to provider),
                    )
                }
            }
            .onLeft { reduce { if (state.editor?.id == id) state.copy(editor = null, isOffline = true) else state } }
    }

    private fun editEditor(change: ProviderEditor.() -> ProviderEditor) = intent {
        val editor = state.editor ?: return@intent
        if (editor.loading || editor.saving) return@intent
        reduce { state.copy(editor = editor.change()) }
    }

    private fun test() = intent {
        val editor = state.editor ?: return@intent
        if (editor.loading || editor.saving || editor.test == ProviderTest.Running) return@intent
        if (!editor.isValid) {
            reduce { state.copy(editor = editor.copy(showErrors = true)) }
            return@intent
        }
        reduce { state.copy(editor = editor.copy(test = ProviderTest.Running, showErrors = true)) }
        val result = group.testProvider(editor.id, editor.toDraft()).fold(
            ifLeft = { ProviderTest.Failed(null) },
            ifRight = {
                if (it.success) ProviderTest.Connected(editor.model.trim(), it.supportsImages == true)
                else ProviderTest.Failed(it.message)
            },
        )
        reduce { state.editor?.let { state.copy(editor = it.copy(test = result)) } ?: state }
    }

    private fun saveProvider() = intent {
        val editor = state.editor ?: return@intent
        if (editor.loading || editor.saving) return@intent
        if (!editor.isValid) {
            reduce { state.copy(editor = editor.copy(showErrors = true)) }
            return@intent
        }
        reduce { state.copy(editor = editor.copy(saving = true, saveFailed = false, showErrors = true)) }
        group.saveProvider(editor.id, editor.toDraft())
            .onLeft { reduce { state.copy(editor = state.editor?.copy(saving = false, saveFailed = true)) } }
            .onRight { saved ->
                reduce { state.copy(editor = null, providerDetails = state.providerDetails + (saved.id to saved)) }
            }
    }

    private fun deleteProvider() = intent {
        val editor = state.editor ?: return@intent
        val id = editor.id ?: return@intent
        if (editor.deleting) return@intent
        reduce { state.copy(editor = editor.copy(deleting = true, deleteFailed = false)) }
        group.deleteProvider(id)
            .onLeft { reduce { state.copy(editor = state.editor?.copy(deleting = false, deleteFailed = true)) } }
            .onRight { reduce { state.copy(editor = null, providerDetails = state.providerDetails - id) } }
    }

    private fun rename() = intent {
        val dialog = state.renameDialog ?: return@intent
        val name = dialog.name.trim()
        if (name.isEmpty() || dialog.saving) return@intent
        if (name == state.name) {
            reduce { state.copy(renameDialog = null) }
            return@intent
        }
        reduce { state.copy(renameDialog = dialog.copy(saving = true, failed = false)) }
        group.rename(name)
            .onLeft { reduce { state.copy(renameDialog = dialog.copy(saving = false, failed = true)) } }
            .onRight { reduce { state.copy(renameDialog = null) } }
    }
}
