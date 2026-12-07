package dev.juanrincon.simmerly.profile.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.simmerly.profile.domain.EmailOutcome
import dev.juanrincon.simmerly.profile.domain.InviteRepository
import dev.juanrincon.simmerly.profile.presentation.orbit.EmailStatus
import dev.juanrincon.simmerly.profile.presentation.orbit.InviteIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.InviteState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

/** Invite someone: pick a household and number of uses, make a link, then share or email it. */
class InviteViewModel(
    private val repository: InviteRepository,
) : OrbitContainerHost<InviteState, InviteState, Nothing>, ViewModel() {

    override val container: OrbitContainer<InviteState, InviteState, Nothing> =
        orbitContainer(initialState = InviteState())

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<InviteState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: InviteIntent) {
        when (event) {
            InviteIntent.Opened -> open()
            is InviteIntent.HouseholdSelected -> intent {
                if (state.canPickHousehold) reduce { state.copy(selectedHouseholdId = event.id, createFailed = false) }
            }
            InviteIntent.IncreaseUses -> intent {
                if (state.canIncreaseUses) reduce { state.copy(uses = state.uses + 1) }
            }
            InviteIntent.DecreaseUses -> intent {
                if (state.canDecreaseUses) reduce { state.copy(uses = state.uses - 1) }
            }
            InviteIntent.CreateClicked -> create()
            InviteIntent.OpenExistingClicked -> intent {
                val invite = state.latestOpenInvite ?: return@intent
                reduce { state.copy(invite = invite, inviteIsExisting = true) }
            }
            is InviteIntent.EmailChanged -> intent {
                reduce { state.copy(email = event.value, emailStatus = null) }
            }
            InviteIntent.SendEmailClicked -> sendEmail()
        }
    }

    // The ViewModel outlives the sheet, so each opening starts over at setup.
    private fun open() = intent {
        reduce { InviteState() }
        repository.load().fold(
            ifLeft = { reduce { state.copy(loading = false) } },
            ifRight = { setup ->
                reduce {
                    state.copy(
                        loading = false,
                        ownHouseholdName = setup.ownHouseholdName,
                        households = setup.households,
                        canPickHousehold = setup.isAdmin && setup.households.size > 1,
                        openInvites = setup.openInvites,
                        canEmail = setup.canEmail,
                    )
                }
            },
        )
    }

    private fun create() = intent {
        val s = state
        if (s.creating) return@intent
        reduce { state.copy(creating = true, createFailed = false) }
        repository.create(s.uses, s.selectedHouseholdId).fold(
            ifLeft = { reduce { state.copy(creating = false, createFailed = true) } },
            ifRight = { invite ->
                reduce {
                    state.copy(
                        creating = false,
                        invite = invite,
                        inviteIsExisting = false,
                        openInvites = state.openInvites + invite,
                    )
                }
            },
        )
    }

    private fun sendEmail() = intent {
        val s = state
        val invite = s.invite ?: return@intent
        if (!s.canSendEmail) return@intent
        val to = s.email.trim()
        reduce { state.copy(sending = true, emailStatus = null) }
        val status = repository.sendEmail(to, invite.token).fold(
            ifLeft = { EmailStatus.Failed(reason = null) },
            ifRight = { outcome ->
                when (outcome) {
                    EmailOutcome.Sent -> EmailStatus.Sent(to)
                    is EmailOutcome.Failed -> EmailStatus.Failed(outcome.reason)
                }
            },
        )
        reduce { state.copy(sending = false, emailStatus = status) }
    }
}
