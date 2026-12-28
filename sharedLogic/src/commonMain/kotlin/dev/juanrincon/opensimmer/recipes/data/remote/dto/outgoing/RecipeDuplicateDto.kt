package dev.juanrincon.opensimmer.recipes.data.remote.dto.outgoing

import kotlinx.serialization.Serializable

/** Body for `POST /api/recipes/{slug}/duplicate`. */
@Serializable
internal data class RecipeDuplicateDto(
    val name: String
)
