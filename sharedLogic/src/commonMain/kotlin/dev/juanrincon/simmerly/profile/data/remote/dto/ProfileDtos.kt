package dev.juanrincon.simmerly.profile.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class HouseholdStatisticsDto(
    val totalRecipes: Int,
    val totalCategories: Int,
    val totalTags: Int,
    val totalTools: Int,
)

@Serializable
data class AppInfoDto(val version: String)

/** `GET /api/admin/about`; admin only. */
@Serializable
data class AdminAboutDto(val version: String, val versionLatest: String)
