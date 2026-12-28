package dev.juanrincon.opensimmer.profile.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.opensimmer.auth.domain.AuthRepository
import dev.juanrincon.opensimmer.auth.domain.ServerSwitch
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.auth.domain.isSameServer
import dev.juanrincon.opensimmer.auth.domain.normalizeServerAddress
import dev.juanrincon.opensimmer.offline.domain.OfflineUsage
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchPhase
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchServerIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchServerSideEffect
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchServerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import kotlin.time.Duration.Companion.milliseconds

/** How long typing pauses before the address is checked. */
internal const val SWITCH_CHECK_DELAY_MILLIS = 700L

class SwitchServerViewModel(
    private val authRepository: AuthRepository,
    private val session: SessionDataStore,
    private val profile: ProfileRepository,
    private val offlineUsage: OfflineUsage,
    private val serverSwitch: ServerSwitch,
) : OrbitContainerHost<SwitchServerState, SwitchServerState, SwitchServerSideEffect>, ViewModel() {

    override val container: OrbitContainer<SwitchServerState, SwitchServerState, SwitchServerSideEffect> =
        orbitContainer(initialState = SwitchServerState()) { loadCurrent() }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<SwitchServerState> get() = container.stateFlow
    val sideEffectFlow: Flow<SwitchServerSideEffect> get() = container.sideEffectFlow

    private var pendingCheck: Job? = null

    fun onEvent(event: SwitchServerIntent) {
        when (event) {
            is SwitchServerIntent.OnAddressChanged -> intent {
                // A text field reports its text again when it is rebuilt, after a fold say.
                if (event.value == state.address) return@intent
                pendingCheck?.cancel()
                val phase = if (event.value.isBlank()) SwitchPhase.Start else SwitchPhase.Checking
                reduce { state.copy(address = event.value, phase = phase, confirming = false) }
                if (event.value.isNotBlank()) pendingCheck = check(event.value, SWITCH_CHECK_DELAY_MILLIS)
            }

            SwitchServerIntent.OnCheckNow -> intent {
                val canCheck = state.phase == SwitchPhase.Checking || state.phase == SwitchPhase.Unreachable
                if (state.address.isBlank() || !canCheck) return@intent
                pendingCheck?.cancel()
                reduce { state.copy(phase = SwitchPhase.Checking) }
                pendingCheck = check(state.address, 0)
            }

            SwitchServerIntent.OnContinue -> intent {
                if (!state.canContinue) return@intent
                val footprint = state.footprint ?: offlineUsage.footprint()
                reduce { state.copy(confirming = true, footprint = footprint) }
            }

            SwitchServerIntent.OnConfirmBack -> intent { reduce { state.copy(confirming = false) } }

            SwitchServerIntent.OnGoToSignIn -> intent {
                val server = state.found ?: return@intent
                if (!state.confirming) return@intent
                serverSwitch.begin(server)
                postSideEffect(SwitchServerSideEffect.Close)
            }
        }
    }

    private fun check(typed: String, after: Long) = intent {
        delay(after.milliseconds)
        val address = normalizeServerAddress(typed)
        val current = session.getServerAddress()
        val phase = if (current != null && isSameServer(address, current)) {
            SwitchPhase.Same
        } else {
            authRepository.checkServer(address).fold(
                ifLeft = { SwitchPhase.Unreachable },
                ifRight = { SwitchPhase.Found(it) },
            )
        }
        // The answer is about the address as it was; an edit since then has started over.
        if (state.address == typed && state.phase == SwitchPhase.Checking) {
            reduce { state.copy(phase = phase) }
        }
    }

    private fun loadCurrent() = intent {
        val host = session.getServerAddress()?.substringAfter("://").orEmpty()
        val user = profile.observeUser().first()
        reduce {
            state.copy(
                currentHost = host,
                accountName = user?.fullName?.ifBlank { user.username }.orEmpty(),
                householdName = user?.householdName.orEmpty(),
            )
        }
    }
}
