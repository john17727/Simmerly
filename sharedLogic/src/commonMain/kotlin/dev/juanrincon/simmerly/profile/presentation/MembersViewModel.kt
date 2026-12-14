package dev.juanrincon.simmerly.profile.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.simmerly.profile.domain.InviteRepository
import dev.juanrincon.simmerly.profile.domain.MembersRepository
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.profile.presentation.orbit.DeleteDialog
import dev.juanrincon.simmerly.profile.presentation.orbit.MembersIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.MembersMessage
import dev.juanrincon.simmerly.profile.presentation.orbit.MembersState
import dev.juanrincon.simmerly.profile.presentation.orbit.MoveDialog
import dev.juanrincon.simmerly.profile.presentation.orbit.PermissionChange
import dev.juanrincon.simmerly.profile.presentation.orbit.with
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

/** Members: who's in the household, what each may do, and (admins) moving or deleting people. */
class MembersViewModel(
    private val members: MembersRepository,
    private val profile: ProfileRepository,
    private val invites: InviteRepository,
) : OrbitContainerHost<MembersState, MembersState, Nothing>, ViewModel() {

    override val container: OrbitContainer<MembersState, MembersState, Nothing> =
        orbitContainer(initialState = MembersState()) { observe() }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<MembersState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: MembersIntent) {
        when (event) {
            MembersIntent.Opened -> intent {
                reduce { state.copy(openMemberId = null, move = null, delete = null, failedPermission = null) }
                refresh()
            }
            is MembersIntent.MemberClicked -> intent {
                if (state.canEditPermissions) reduce { state.copy(openMemberId = event.id, failedPermission = null) }
            }
            MembersIntent.SheetDismissed -> intent { reduce { state.copy(openMemberId = null, failedPermission = null) } }
            is MembersIntent.PermissionToggled -> intent {
                val member = state.openMember ?: return@intent
                if (!state.canEditPermissions || member.id == state.meId) return@intent
                savePermission(PermissionChange(member.id, event.permission, event.on))
            }
            MembersIntent.RetryPermission -> intent {
                val change = state.failedPermission ?: return@intent
                reduce { state.copy(failedPermission = null) }
                savePermission(change)
            }
            MembersIntent.PermissionFailureShown -> intent { reduce { state.copy(failedPermission = null) } }

            MembersIntent.MoveClicked -> openMove()
            is MembersIntent.DestinationPicked -> intent {
                val move = state.move ?: return@intent
                val picked = move.households.firstOrNull { it.id == event.householdId }
                if (picked != null && !state.isCurrent(picked)) {
                    reduce { state.copy(move = move.copy(destinationId = event.householdId, failed = false)) }
                }
            }
            MembersIntent.MoveConfirmed -> confirmMove()

            MembersIntent.DeleteClicked -> intent {
                val member = state.openMember ?: return@intent
                if (state.isAdmin && !state.isOffline && member.id != state.meId) {
                    reduce { state.copy(delete = DeleteDialog(member.id)) }
                }
            }
            is MembersIntent.DeleteTyped -> intent {
                val delete = state.delete ?: return@intent
                reduce { state.copy(delete = delete.copy(typed = event.text, failed = false)) }
            }
            MembersIntent.DeleteConfirmed -> confirmDelete()

            MembersIntent.DialogDismissed -> intent {
                // Mid-request the dialog stays, so the outcome isn't lost.
                if (state.move?.moving != true && state.delete?.deleting != true) {
                    reduce { state.copy(move = null, delete = null) }
                }
            }
            MembersIntent.MessageShown -> intent { reduce { state.copy(message = null) } }
        }
    }

    private fun observe() = intent {
        combine(members.observe(), profile.observeUser()) { list, user -> list to user }
            .collect { (list, user) ->
                reduce {
                    state.copy(
                        loaded = state.loaded || list.members.isNotEmpty(),
                        members = list.members,
                        syncedAt = list.lastSyncedAt,
                        meId = user?.id.orEmpty(),
                        householdName = user?.householdName.orEmpty(),
                        isAdmin = user?.admin == true,
                        canManageGroup = user?.permissions?.canManage == true,
                        canInvite = user?.permissions?.canInvite == true,
                    )
                }
            }
    }

    private fun refresh() = intent {
        val user = profile.observeUser().filterNotNull().first()
        members.refresh(detailed = user.permissions.canManage)
            .onLeft { reduce { state.copy(isOffline = true, loaded = true) } }
            .onRight { reduce { state.copy(isOffline = false, loaded = true) } }
        if (user.permissions.canInvite) {
            invites.load().onRight { setup ->
                reduce { state.copy(openInvites = setup.openInvites) }
            }
        }
    }

    private fun savePermission(change: PermissionChange) = intent {
        val member = state.member(change.memberId) ?: return@intent
        members.setPermissions(member.id, member.permissions.with(change.permission, change.on))
            .onLeft { reduce { state.copy(failedPermission = change) } }
    }

    private fun openMove() = intent {
        val member = state.openMember ?: return@intent
        if (!state.isAdmin || state.isOffline || member.id == state.meId) return@intent
        reduce { state.copy(move = MoveDialog(member.id)) }
        members.households()
            .onRight { list -> reduce { state.copy(move = state.move?.copy(households = list, loading = false)) } }
            .onLeft { reduce { state.copy(move = state.move?.copy(loading = false, failed = true)) } }
    }

    private fun confirmMove() = intent {
        val move = state.move ?: return@intent
        val member = state.member(move.memberId) ?: return@intent
        val destination = move.households.firstOrNull { it.id == move.destinationId } ?: return@intent
        if (move.moving) return@intent
        reduce { state.copy(move = move.copy(moving = true, failed = false)) }
        members.move(member.id, destination)
            .onLeft { reduce { state.copy(move = move.copy(moving = false, failed = true)) } }
            .onRight {
                reduce {
                    state.copy(
                        move = null,
                        openMemberId = null,
                        message = MembersMessage.Moved(member.fullName, destination.name),
                    )
                }
            }
    }

    private fun confirmDelete() = intent {
        val delete = state.delete ?: return@intent
        val member = state.member(delete.memberId) ?: return@intent
        if (delete.deleting || delete.typed.trim() != state.confirmWord(member)) return@intent
        reduce { state.copy(delete = delete.copy(deleting = true, failed = false)) }
        members.delete(member.id)
            .onLeft { reduce { state.copy(delete = delete.copy(deleting = false, failed = true)) } }
            .onRight {
                reduce {
                    state.copy(delete = null, openMemberId = null, message = MembersMessage.Deleted(member.fullName))
                }
            }
    }
}
