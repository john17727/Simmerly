package dev.juanrincon.opensimmer.profile.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.raise.either
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.profile.data.remote.InviteNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.dto.CreateInviteDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.EmailInvitationDto
import dev.juanrincon.opensimmer.profile.data.remote.dto.InviteTokenDto
import dev.juanrincon.opensimmer.profile.domain.EmailOutcome
import dev.juanrincon.opensimmer.profile.domain.Household
import dev.juanrincon.opensimmer.profile.domain.Invite
import dev.juanrincon.opensimmer.profile.domain.InviteRepository
import dev.juanrincon.opensimmer.profile.domain.InviteSetup
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import kotlinx.coroutines.flow.first

internal class DefaultInviteRepository(
    private val client: InviteNetworkClient,
    private val profileRepository: ProfileRepository,
    private val sessionDataStore: SessionDataStore,
) : InviteRepository {

    override suspend fun load(): Either<DataError.NetworkError<Unit>, InviteSetup> = either {
        val user = profileRepository.observeUser().first()
        val isAdmin = user?.admin == true
        val invites = client.getInvites().bind()
        // The rest only adds options, so a failure just leaves them out.
        val households = client.getHouseholds().getOrNull()?.items.orEmpty().map { Household(it.id, it.name) }
        val canEmail = isAdmin && client.getEmailReady().getOrNull()?.ready == true
        val base = baseUrl()
        InviteSetup(
            ownHouseholdName = user?.householdName.orEmpty(),
            households = households,
            openInvites = invites.filter { it.usesLeft > 0 }.map { it.toInvite(base) },
            isAdmin = isAdmin,
            canEmail = canEmail,
        )
    }

    override suspend fun create(uses: Int, householdId: String?): Either<DataError.NetworkError<Unit>, Invite> =
        client.createInvite(CreateInviteDto(uses = uses, householdId = householdId)).map { it.toInvite(baseUrl()) }

    override suspend fun sendEmail(email: String, token: String): Either<DataError.NetworkError<Unit>, EmailOutcome> =
        client.emailInvite(EmailInvitationDto(email = email.trim(), token = token)).map { result ->
            if (result.success) EmailOutcome.Sent else EmailOutcome.Failed(result.error?.takeIf { it.isNotBlank() })
        }

    private suspend fun baseUrl(): String = sessionDataStore.getServerAddress().orEmpty().trimEnd('/')
}

/** Mealie's web app signs people up at `/register?token=…`. */
internal fun InviteTokenDto.toInvite(baseUrl: String) = Invite(
    token = token,
    usesLeft = usesLeft,
    householdId = householdId,
    link = "$baseUrl/register?token=$token",
)
