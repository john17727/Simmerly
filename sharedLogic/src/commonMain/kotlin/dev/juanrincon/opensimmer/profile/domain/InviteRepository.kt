package dev.juanrincon.opensimmer.profile.domain

import app.tracktion.core.domain.util.DataError
import arrow.core.Either

/** Invite links for new Mealie accounts. Nothing here is cached: inviting needs the server. */
interface InviteRepository {

    /** What the invite form starts from. Fails only when the server can't be reached at all. */
    suspend fun load(): Either<DataError.NetworkError<Unit>, InviteSetup>

    /** A new link usable [uses] times; a null [householdId] means the user's own household. */
    suspend fun create(uses: Int, householdId: String?): Either<DataError.NetworkError<Unit>, Invite>

    /** Has Mealie email the link to [email]. */
    suspend fun sendEmail(email: String, token: String): Either<DataError.NetworkError<Unit>, EmailOutcome>
}

data class Household(val id: String, val name: String)

data class Invite(
    val token: String,
    val usesLeft: Int,
    /** Blank when Mealie didn't say. */
    val householdId: String,
    /** Mealie's sign-up page with the token, ready to share. */
    val link: String,
)

data class InviteSetup(
    /** The user's own household name, as cached. */
    val ownHouseholdName: String,
    /** Every household in the group; empty if Mealie didn't list them. */
    val households: List<Household>,
    /** Links that still have uses left, newest last. */
    val openInvites: List<Invite>,
    /** Admins only: inviting into another household is refused for everyone else. */
    val isAdmin: Boolean,
    /** Admins only, and only when the server has email set up. */
    val canEmail: Boolean,
)

sealed interface EmailOutcome {
    data object Sent : EmailOutcome

    /** [reason] is Mealie's own message, when it gives one. */
    data class Failed(val reason: String?) : EmailOutcome
}
