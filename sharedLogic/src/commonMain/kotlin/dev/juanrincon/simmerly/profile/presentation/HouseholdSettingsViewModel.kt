package dev.juanrincon.simmerly.profile.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.simmerly.profile.domain.HouseholdRepository
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.profile.presentation.orbit.HouseholdChange
import dev.juanrincon.simmerly.profile.presentation.orbit.HouseholdSettingsIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.HouseholdSettingsState
import dev.juanrincon.simmerly.profile.presentation.orbit.HouseholdSwitch
import dev.juanrincon.simmerly.profile.presentation.orbit.RenameDialog
import dev.juanrincon.simmerly.profile.presentation.orbit.with
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

/** Household settings: the household's name and the preferences everyone in it shares. */
class HouseholdSettingsViewModel(
    private val household: HouseholdRepository,
    private val profile: ProfileRepository,
) : OrbitContainerHost<HouseholdSettingsState, HouseholdSettingsState, Nothing>, ViewModel() {

    override val container: OrbitContainer<HouseholdSettingsState, HouseholdSettingsState, Nothing> =
        orbitContainer(initialState = HouseholdSettingsState()) { observe() }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<HouseholdSettingsState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: HouseholdSettingsIntent) {
        when (event) {
            HouseholdSettingsIntent.Opened -> intent {
                reduce { state.copy(weekPickerOpen = false, renameDialog = null, failedChange = null) }
                refresh()
            }
            is HouseholdSettingsIntent.Toggled -> intent {
                if (!state.canEdit) return@intent
                if (event.switch == HouseholdSwitch.RecipePublic &&
                    state.publicLockedByPrivate
                ) return@intent
                save(HouseholdChange.Toggle(event.switch, event.on))
            }
            HouseholdSettingsIntent.WeekPickerOpened -> intent {
                if (state.canEdit) reduce { state.copy(weekPickerOpen = true) }
            }
            HouseholdSettingsIntent.WeekPickerDismissed -> intent { reduce { state.copy(weekPickerOpen = false) } }
            is HouseholdSettingsIntent.WeekStartPicked -> intent {
                reduce { state.copy(weekPickerOpen = false) }
                val previous = state.preferences.firstDayOfWeek
                if (!state.canEdit || event.day == previous) return@intent
                save(HouseholdChange.WeekStart(event.day, previous))
            }

            HouseholdSettingsIntent.RenameClicked -> intent {
                if (state.canRename) reduce { state.copy(renameDialog = RenameDialog(state.name)) }
            }
            is HouseholdSettingsIntent.RenameChanged -> intent {
                val dialog = state.renameDialog ?: return@intent
                reduce { state.copy(renameDialog = dialog.copy(name = event.name, failed = false)) }
            }
            HouseholdSettingsIntent.RenameConfirmed -> rename()
            HouseholdSettingsIntent.RenameDismissed -> intent {
                if ((state.renameDialog)?.saving != true) {
                    reduce { state.copy(renameDialog = null) }
                }
            }

            HouseholdSettingsIntent.RetryClicked -> intent {
                val change = state.failedChange ?: return@intent
                reduce { state.copy(failedChange = null) }
                save(change)
            }
            HouseholdSettingsIntent.FailureShown -> intent { reduce { state.copy(failedChange = null) } }
        }
    }

    private fun observe() = intent {
        combine(household.observe(), profile.observeUser()) { details, user -> details to user }
            .collect { (details, user) ->
                reduce {
                    state.copy(
                        loaded = details != null,
                        name = details?.name.orEmpty(),
                        groupName = details?.groupName.orEmpty(),
                        memberCount = details?.memberCount ?: 0,
                        preferences = details?.preferences ?: state.preferences,
                        syncedAt = details?.lastSyncedAt,
                        canManage = user?.permissions?.canManageHousehold == true,
                        isAdmin = user?.admin == true,
                    )
                }
            }
    }

    private fun refresh() = intent {
        household.refresh()
            .onLeft { reduce { state.copy(isOffline = true) } }
            .onRight { reduce { state.copy(isOffline = false) } }
    }

    private fun save(change: HouseholdChange) = intent {
        household.updatePreferences { prefs ->
            when (change) {
                is HouseholdChange.Toggle -> prefs.with(change.switch, change.on)
                is HouseholdChange.WeekStart -> prefs.copy(firstDayOfWeek = change.day)
            }
        }.onLeft { reduce { state.copy(failedChange = change) } }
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
        household.rename(name)
            .onLeft { reduce { state.copy(renameDialog = dialog.copy(saving = false, failed = true)) } }
            .onRight { reduce { state.copy(renameDialog = null) } }
    }
}
