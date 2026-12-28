package dev.juanrincon.opensimmer.server.presentation

import androidx.lifecycle.ViewModel
import app.tracktion.core.domain.util.DataError
import dev.juanrincon.opensimmer.auth.domain.AuthRepository
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.server.domain.ServerRepository
import dev.juanrincon.opensimmer.server.presentation.orbit.EmailTest
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerConnection
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerDetailsIntent
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerDetailsSideEffect
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerDetailsState
import dev.juanrincon.opensimmer.server.presentation.orbit.UnreachableReason
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

class ServerDetailsViewModel(
    private val server: ServerRepository,
    private val profile: ProfileRepository,
    private val auth: AuthRepository,
    private val session: SessionDataStore,
    private val settings: SettingsRepository,
) : OrbitContainerHost<ServerDetailsState, ServerDetailsState, ServerDetailsSideEffect>, ViewModel() {

    override val container: OrbitContainer<ServerDetailsState, ServerDetailsState, ServerDetailsSideEffect> =
        orbitContainer(initialState = ServerDetailsState()) {
            observe()
            refresh()
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<ServerDetailsState> get() = container.stateFlow
    val sideEffectFlow: Flow<ServerDetailsSideEffect> get() = container.sideEffectFlow

    fun onEvent(event: ServerDetailsIntent) {
        when (event) {
            ServerDetailsIntent.RetryClicked -> intent {
                if (state.retrying) return@intent
                reduce { state.copy(retrying = true) }
                refresh()
            }
            ServerDetailsIntent.UpdateDismissed -> intent {
                state.details?.admin?.latestVersion?.let { settings.setDismissedUpdateVersion(it) }
            }
            ServerDetailsIntent.SendTestClicked -> intent {
                if (state.canSendTestEmail) reduce { state.copy(emailTest = EmailTest(to = state.accountEmail)) }
            }
            is ServerDetailsIntent.EmailChanged -> intent {
                val test = state.emailTest ?: return@intent
                if (!test.sending) reduce { state.copy(emailTest = test.copy(to = event.to, failure = null)) }
            }
            ServerDetailsIntent.EmailSendClicked -> sendTestEmail()
            ServerDetailsIntent.EmailDismissed -> intent {
                if (state.emailTest?.sending != true) reduce { state.copy(emailTest = null) }
            }
        }
    }

    // Each source is its own intent, so they're folded in side by side as they change.
    private fun observe() {
        intent {
            val address = session.getServerAddress().orEmpty()
            val method = auth.loginMethod()
            reduce {
                state.copy(address = address, host = address.substringAfter("://").trimEnd('/'), loginMethod = method)
            }
        }
        intent {
            server.observe().collect { cached ->
                reduce { state.copy(details = cached?.details, detailsSyncedAt = cached?.syncedAt) }
            }
        }
        intent {
            profile.observeSnapshot().collect { snapshot -> reduce { state.copy(lastSyncedAt = snapshot?.lastSyncedAt) } }
        }
        intent {
            settings.observe().map { it.dismissedUpdateVersion }.distinctUntilChanged().collect { dismissed ->
                reduce { state.copy(dismissedUpdateVersion = dismissed) }
            }
        }
        intent {
            profile.observeUser().collect { user ->
                reduce {
                    state.copy(
                        accountName = user?.fullName?.takeIf { it.isNotBlank() } ?: user?.username.orEmpty(),
                        accountEmail = user?.email.orEmpty(),
                        isAdmin = user?.admin == true,
                    )
                }
            }
        }
    }

    private fun refresh() = intent {
        // Whether to ask the admin-only endpoints: wait for the account to be known.
        val admin = profile.observeUser().filterNotNull().first().admin
        val result = server.refresh(admin)
        reduce {
            state.copy(
                retrying = false,
                connection = result.fold(ifLeft = { it.toConnection() }, ifRight = { ServerConnection.Connected }),
            )
        }
    }

    private fun sendTestEmail() = intent {
        val test = state.emailTest ?: return@intent
        val to = test.to.trim()
        if (test.sending || to.isEmpty()) return@intent
        reduce { state.copy(emailTest = test.copy(sending = true, failure = null)) }
        server.sendTestEmail(to).fold(
            ifLeft = { failure ->
                reduce { state.copy(emailTest = state.emailTest?.copy(sending = false, failure = failure)) }
            },
            ifRight = {
                reduce { state.copy(emailTest = null) }
                postSideEffect(ServerDetailsSideEffect.EmailSent(to))
            },
        )
    }
}

internal fun DataError.NetworkError<*>.toConnection(): ServerConnection = when (this) {
    DataError.NetworkError.NoInternet -> ServerConnection.Offline
    DataError.NetworkError.ServerError -> ServerConnection.Unreachable(UnreachableReason.ServerError)
    DataError.NetworkError.RequestTimeout -> ServerConnection.Unreachable(UnreachableReason.TimedOut)
    DataError.NetworkError.UnresolvedAddress -> ServerConnection.Unreachable(UnreachableReason.NotFound)
    else -> ServerConnection.Unreachable(UnreachableReason.Other)
}
