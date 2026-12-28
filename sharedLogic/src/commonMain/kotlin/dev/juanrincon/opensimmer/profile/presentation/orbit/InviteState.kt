package dev.juanrincon.opensimmer.profile.presentation.orbit

import dev.juanrincon.opensimmer.profile.domain.Household
import dev.juanrincon.opensimmer.profile.domain.Invite

sealed interface EmailStatus {
    data class Sent(val to: String) : EmailStatus

    /** [reason] is Mealie's message; null when it gave none or couldn't be reached. */
    data class Failed(val reason: String?) : EmailStatus
}

data class InviteState(
    val loading: Boolean = true,

    // Setup
    val ownHouseholdName: String = "",
    val households: List<Household> = emptyList(),
    /** Null for the user's own household. */
    val selectedHouseholdId: String? = null,
    val canPickHousehold: Boolean = false,
    val uses: Int = 1,
    val openInvites: List<Invite> = emptyList(),
    val creating: Boolean = false,
    val createFailed: Boolean = false,

    // Ready: the link being shared, new or one still open.
    val invite: Invite? = null,
    /** True when [invite] is an earlier link being shared again, so its uses read as "left". */
    val inviteIsExisting: Boolean = false,

    val canEmail: Boolean = false,
    val email: String = "",
    val sending: Boolean = false,
    val emailStatus: EmailStatus? = null,
) {
    /** The open link offered for sharing again: the newest one. */
    val latestOpenInvite: Invite? get() = openInvites.lastOrNull()

    val selectedHouseholdName: String
        get() = households.firstOrNull { it.id == selectedHouseholdId }?.name ?: ownHouseholdName

    /** Where [invite] puts people: its household's name, or the user's own when unknown. */
    val inviteHouseholdName: String
        get() = invite?.householdId?.let { id -> households.firstOrNull { it.id == id }?.name } ?: ownHouseholdName

    val canDecreaseUses: Boolean get() = uses > MIN_USES
    val canIncreaseUses: Boolean get() = uses < MAX_USES

    val canSendEmail: Boolean get() = invite != null && email.trim().looksLikeEmail() && !sending

    companion object {
        const val MIN_USES = 1
        /** The design's cap; Mealie itself sets none. */
        const val MAX_USES = 20
    }
}

sealed interface InviteIntent {
    /** The sheet or dialog opened: start over at setup and load from the server. */
    data object Opened : InviteIntent

    data class HouseholdSelected(val id: String?) : InviteIntent
    data object IncreaseUses : InviteIntent
    data object DecreaseUses : InviteIntent
    data object CreateClicked : InviteIntent
    data object OpenExistingClicked : InviteIntent

    data class EmailChanged(val value: String) : InviteIntent
    data object SendEmailClicked : InviteIntent
}

private fun String.looksLikeEmail(): Boolean {
    val at = indexOf('@')
    return at > 0 && at < length - 1 && none { it.isWhitespace() }
}
