package dev.juanrincon.opensimmer.profile.presentation

import androidx.lifecycle.ViewModel
import app.tracktion.core.domain.util.DataError
import dev.juanrincon.opensimmer.auth.domain.AuthRepository
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.offline.domain.OfflineUsage
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.profile.domain.ProfileSnapshot
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileAccount
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileRow
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileRowKind
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileSideEffect
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileState
import dev.juanrincon.opensimmer.profile.presentation.orbit.ProfileStatus
import dev.juanrincon.opensimmer.profile.presentation.orbit.ServerInfo
import dev.juanrincon.opensimmer.profile.presentation.orbit.SignOutUi
import dev.juanrincon.opensimmer.recipes.domain.model.User
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

class ProfileScreenViewModel(
    private val repository: ProfileRepository,
    private val settings: SettingsRepository,
    private val authRepository: AuthRepository,
    private val offlineUsage: OfflineUsage,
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
                    event.row == ProfileRow.SignOut -> {
                        val saved = offlineUsage.footprint()
                        val signOut = SignOutUi(
                            host = state.server?.host.orEmpty(),
                            offlineCount = saved.count,
                            offlineBytes = saved.bytes,
                            offline = state.status == ProfileStatus.Offline ||
                                state.status == ProfileStatus.Error,
                            apiToken = authRepository.loginMethod() == LoginMethod.ApiToken,
                        )
                        reduce { state.copy(signOut = signOut) }
                    }
                    event.row.kind == ProfileRowKind.Web ->
                        postSideEffect(ProfileSideEffect.OpenWeb(event.row.webPath.orEmpty()))
                    else -> postSideEffect(ProfileSideEffect.OpenRow(event.row))
                }
            }

            is ProfileIntent.OnSettingToggled -> intent {
                when (event.row) {
                    ProfileRow.KeepScreenOn -> settings.setKeepScreenOn(event.value)
                    ProfileRow.CheckedToBottom -> settings.setCheckedToBottom(event.value)
                    ProfileRow.Haptics -> settings.setHaptics(event.value)
                    else -> Unit
                }
            }

            ProfileIntent.OnUpdateDismissed -> intent {
                state.server?.latestVersion?.let { settings.setDismissedUpdateVersion(it) }
            }

            ProfileIntent.OnEditProfileClicked -> intent {
                // The API-token note in the Sign out dialog links here too.
                if (state.signOut?.busy == false) reduce { state.copy(signOut = null) }
                postSideEffect(ProfileSideEffect.OpenRow(ProfileRow.EditProfile))
            }

            ProfileIntent.OnInviteClicked -> intent {
                postSideEffect(ProfileSideEffect.OpenRow(ProfileRow.Invite))
            }

            ProfileIntent.OnSignOutDismissed -> intent {
                // Too late once the server has been asked to end the session.
                if (state.signOut?.busy == false) reduce { state.copy(signOut = null) }
            }

            ProfileIntent.OnSignOutConfirmed -> intent {
                val signOut = state.signOut ?: return@intent
                if (signOut.busy) return@intent
                reduce { state.copy(signOut = signOut.copy(busy = true)) }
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

private fun DataError.NetworkError<*>.describe(): UiText = when (this) {
    DataError.NetworkError.ServerError -> uiText(StringKey.ProfileErrorServer)
    DataError.NetworkError.NoInternet,
    DataError.NetworkError.UnresolvedAddress -> uiText(StringKey.ProfileErrorNoConnection)
    DataError.NetworkError.RequestTimeout -> uiText(StringKey.ProfileErrorTimedOut)
    DataError.NetworkError.Unauthorized -> uiText(StringKey.ProfileErrorSignedOut)
    else -> uiText(StringKey.ProfileErrorUnexpected)
}
