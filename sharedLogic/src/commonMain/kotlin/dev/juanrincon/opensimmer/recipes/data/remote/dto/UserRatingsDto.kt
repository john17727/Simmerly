package dev.juanrincon.opensimmer.recipes.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /api/users/self/ratings`: the signed-in user's own rating and favorite flag per recipe. */
@Serializable
internal data class UserRatingsDto(val ratings: List<UserRatingSummaryDto>)

@Serializable
internal data class UserRatingSummaryDto(
    val recipeId: String,
    val rating: Double? = null,
    val isFavorite: Boolean = false,
)
