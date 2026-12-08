package dev.juanrincon.simmerly.profile.data.remote.dto

import kotlinx.serialization.Serializable

/** `POST /api/households/invitations`. No [householdId] means the inviter's own household. */
@Serializable
data class CreateInviteDto(
    val uses: Int,
    val householdId: String? = null,
)

/** Mealie's `InviteTokenOut`: no creation date, and no way to cancel one. */
@Serializable
data class InviteTokenDto(
    val token: String,
    val usesLeft: Int,
    val groupId: String = "",
    val householdId: String = "",
)

@Serializable
data class EmailInvitationDto(
    val email: String,
    val token: String,
)

/** Mealie answers 200 even when the email fails; [error] then carries its reason. */
@Serializable
data class EmailInvitationResultDto(
    val success: Boolean,
    val error: String? = null,
)

@Serializable
data class HouseholdSummaryDto(
    val id: String,
    val name: String,
)

@Serializable
data class HouseholdPageDto(
    val items: List<HouseholdSummaryDto> = emptyList(),
)

/** `GET /api/admin/email`: whether the server has SMTP set up. */
@Serializable
data class EmailReadyDto(
    val ready: Boolean = false,
)
