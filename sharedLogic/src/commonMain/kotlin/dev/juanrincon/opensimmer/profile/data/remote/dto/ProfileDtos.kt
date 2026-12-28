package dev.juanrincon.opensimmer.profile.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class HouseholdStatisticsDto(
    val totalRecipes: Int,
    val totalCategories: Int,
    val totalTags: Int,
    val totalTools: Int,
)

@Serializable
internal data class AppInfoDto(
    val version: String,
    // Blank when the server has no single sign-on, or leaves the name unset.
    val oidcProviderName: String = "",
)

@Serializable
internal data class ChangePasswordDto(val currentPassword: String, val newPassword: String)

@Serializable
internal data class CreateTokenDto(val name: String)

/** The only response that carries the token itself. */
@Serializable
internal data class CreatedTokenDto(val id: Int, val name: String, val token: String)

/** `GET /api/admin/about`; admin only. */
@Serializable
internal data class AdminAboutDto(val version: String, val versionLatest: String)
