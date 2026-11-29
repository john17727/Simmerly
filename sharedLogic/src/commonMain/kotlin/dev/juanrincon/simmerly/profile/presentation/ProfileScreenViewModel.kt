package dev.juanrincon.simmerly.profile.presentation

import androidx.lifecycle.ViewModel
import app.tracktion.core.domain.util.DataError
import dev.juanrincon.simmerly.auth.domain.AuthRepository
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.profile.domain.ProfileSnapshot
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileAccount
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRow
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRowKind
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileSideEffect
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileState
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileStatus
import dev.juanrincon.simmerly.profile.presentation.orbit.ServerInfo
import dev.juanrincon.simmerly.recipes.domain.model.User
import dev.juanrincon.simmerly.settings.domain.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

class ProfileScreenViewModel(
    private val repository: ProfileRepository,
    private val settings: SettingsRepository,
    private val authRepository: AuthRepository,
) : OrbitContainerHost<ProfileState, ProfileState, ProfileSideEffect>, ViewModel() {

    override val container: OrbitContainer<ProfileState, ProfileState, ProfileSideEffect> =
        orbitContainer(initialState = ProfileState()) {
            observeUser()
            observeSnapshot()
            observeSettings()
            refresh()
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<ProfileState> get() = container.stateFlow
    val sideEffectFlow: Flow<ProfileSideEffect> get() = container.sideEffectFlow

    fun onEvent(event: ProfileIntent) {
        when (event) {
            ProfileIntent.OnRefresh -> refresh()

            is ProfileIntent.OnRowClicked -> intent {
                when {
                    event.row == ProfileRow.SignOut -> reduce { state.copy(confirmSignOut = true) }
                    event.row.kind == ProfileRowKind.Web ->
                        postSideEffect(ProfileSideEffect.OpenWeb(event.row.webPath.orEmpty()))
                    else -> postSideEffect(ProfileSideEffect.OpenRow(event.row))
                }
            }

            is ProfileIntent.OnSettingToggled -> intent {
                when (event.row) {
                    ProfileRow.KeepScreenOn -> settings.setKeepScreenOn(event.value)
                    ProfileRow.CheckedToBottom -> settings.setCheckedToBottom(event.value)
                    ProfileRow.WifiOnlyPhotos -> settings.setWifiOnlyPhotos(event.value)
                    ProfileRow.Haptics -> settings.setHaptics(event.value)
                    else -> Unit
                }
            }

            ProfileIntent.OnUpdateDismissed -> intent {
                state.server?.latestVersion?.let { settings.setDismissedUpdateVersion(it) }
            }

            // Edit profile and Invite are designed later; they open a placeholder for now.
            ProfileIntent.OnEditProfileClicked -> intent {
                postSideEffect(ProfileSideEffect.OpenRow(ProfileRow.EditProfile))
            }

            ProfileIntent.OnInviteClicked -> intent {
                postSideEffect(ProfileSideEffect.OpenRow(ProfileRow.Invite))
            }

            ProfileIntent.OnSignOutDismissed -> intent { reduce { state.copy(confirmSignOut = false) } }

            ProfileIntent.OnSignOutConfirmed -> intent {
                reduce { state.copy(confirmSignOut = false) }
                // The auth state flips to signed-out and navigation returns to Login.
                authRepository.logout()
            }
        }
    }

    private fun observeUser() = intent {
        repository.observeUser().collect { user ->
            reduce {
                state.copy(
                    account = user?.toAccount(),
                    permissions = user?.permissions ?: state.permissions,
                )
            }
        }
    }

    private fun observeSnapshot() = intent {
        repository.observeSnapshot().collect { snapshot ->
            reduce { state.copy(stats = snapshot?.stats, server = snapshot?.toServerInfo()) }
        }
    }

    private fun observeSettings() = intent {
        settings.observe().collect { reduce { state.copy(settings = it) } }
    }

    private fun refresh() = intent {
        // Keep showing cached content while refreshing; the skeleton is only for the first load.
        if (state.account == null) reduce { state.copy(status = ProfileStatus.Loading) }
        repository.refresh().fold(
            ifLeft = { error ->
                reduce {
                    val cached = state.account != null && state.stats != null
                    state.copy(
                        status = if (cached) ProfileStatus.Offline else ProfileStatus.Error,
                        errorDetail = error.describe(),
                    )
                }
            },
            ifRight = { reduce { state.copy(status = ProfileStatus.Ready, errorDetail = null) } },
        )
    }
}

private fun User.toAccount() = ProfileAccount(
    name = fullName.ifBlank { username },
    handle = username,
    initials = initialsOf(fullName.ifBlank { username }),
    image = image,
    isAdmin = admin,
    householdName = householdName,
)

private fun ProfileSnapshot.toServerInfo() = ServerInfo(
    address = serverAddress,
    host = serverHost,
    version = serverVersion,
    updateAvailable = updateAvailable,
    latestVersion = latestVersion,
    lastSyncedAt = lastSyncedAt,
)

internal fun initialsOf(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .take(2).joinToString("") { it.first().uppercase() }

private fun DataError.NetworkError<*>.describe(): String = when (this) {
    DataError.NetworkError.ServerError -> "Error 5xx"
    DataError.NetworkError.NoInternet,
    DataError.NetworkError.UnresolvedAddress -> "No connection"
    DataError.NetworkError.RequestTimeout -> "Timed out"
    DataError.NetworkError.Unauthorized -> "Signed out"
    else -> "Unexpected error"
}
