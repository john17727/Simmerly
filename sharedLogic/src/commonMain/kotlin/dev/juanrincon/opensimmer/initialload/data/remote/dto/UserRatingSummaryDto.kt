package dev.juanrincon.opensimmer.initialload.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class UserRatingSummaryDto(
    val recipeId: String,
    val rating: Double?,
    val isFavorite: Boolean,
)

@Serializable
internal data class UserRatingsDto(
    val ratings: List<UserRatingSummaryDto>
)
