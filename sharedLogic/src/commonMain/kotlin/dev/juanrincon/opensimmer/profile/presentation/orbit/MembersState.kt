package dev.juanrincon.opensimmer.profile.presentation.orbit

import dev.juanrincon.opensimmer.profile.domain.Household
import dev.juanrincon.opensimmer.profile.domain.HouseholdMember
import dev.juanrincon.opensimmer.profile.domain.Invite
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import kotlin.time.Instant

/** The four Mealie permissions, in the order the member sheet lists them. */
enum class MemberPermission { ManageHousehold, Invite, Organize, ManageGroup }

fun UserPermissions.has(permission: MemberPermission): Boolean = when (permission) {
    MemberPermission.ManageHousehold -> canManageHousehold
    MemberPermission.Invite -> canInvite
    MemberPermission.Organize -> canOrganize
    MemberPermission.ManageGroup -> canManage
}

internal fun UserPermissions.with(permission: MemberPermission, on: Boolean): UserPermissions = when (permission) {
    MemberPermission.ManageHousehold -> copy(canManageHousehold = on)
    MemberPermission.Invite -> copy(canInvite = on)
    MemberPermission.Organize -> copy(canOrganize = on)
    MemberPermission.ManageGroup -> copy(canManage = on)
}

data class PermissionChange(val memberId: String, val permission: MemberPermission, val on: Boolean)

data class MoveDialog(
    val memberId: String,
    val households: List<Household> = emptyList(),
    val loading: Boolean = true,
    val destinationId: String? = null,
    val moving: Boolean = false,
    val failed: Boolean = false,
)

data class DeleteDialog(
    val memberId: String,
    val typed: String = "",
    val deleting: Boolean = false,
    val failed: Boolean = false,
)

sealed interface MembersMessage {
    data class Moved(val name: String, val household: String) : MembersMessage
    data class Deleted(val name: String) : MembersMessage
}

data class MembersState(
    val loaded: Boolean = false,
    val householdName: String = "",
    val members: List<HouseholdMember> = emptyList(),
    val meId: String = "",
    val isAdmin: Boolean = false,
    /** "Manage group": Mealie only lets these users see details and change permissions. */
    val canManageGroup: Boolean = false,
    val canInvite: Boolean = false,
    val isOffline: Boolean = false,
    val syncedAt: Instant? = null,
    val openInvites: List<Invite> = emptyList(),

    /** The member whose sheet is open. */
    val openMemberId: String? = null,
    val failedPermission: PermissionChange? = null,
    val move: MoveDialog? = null,
    val delete: DeleteDialog? = null,
    val message: MembersMessage? = null,
) {
    val canEditPermissions: Boolean get() = canManageGroup && !isOffline
    val openMember: HouseholdMember? get() = members.firstOrNull { it.id == openMemberId }
    val latestOpenInvite: Invite? get() = openInvites.lastOrNull()

    fun member(id: String?): HouseholdMember? = members.firstOrNull { it.id == id }

    /** Mealie names households uniquely within a group, and the user only knows their own by name. */
    fun isCurrent(household: Household): Boolean = household.name == householdName

    /** What a member types to confirm deleting [member]: their username, or email without one. */
    fun confirmWord(member: HouseholdMember): String = member.username.ifBlank { member.email }
}

sealed interface MembersIntent {
    data object Opened : MembersIntent
    data class MemberClicked(val id: String) : MembersIntent
    data object SheetDismissed : MembersIntent
    data class PermissionToggled(val permission: MemberPermission, val on: Boolean) : MembersIntent
    data object RetryPermission : MembersIntent
    data object PermissionFailureShown : MembersIntent

    data object MoveClicked : MembersIntent
    data class DestinationPicked(val householdId: String) : MembersIntent
    data object MoveConfirmed : MembersIntent

    data object DeleteClicked : MembersIntent
    data class DeleteTyped(val text: String) : MembersIntent
    data object DeleteConfirmed : MembersIntent

    data object DialogDismissed : MembersIntent
    data object MessageShown : MembersIntent
}
