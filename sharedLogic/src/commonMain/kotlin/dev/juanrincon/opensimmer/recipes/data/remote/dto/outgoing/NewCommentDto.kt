package dev.juanrincon.opensimmer.recipes.data.remote.dto.outgoing

import kotlinx.serialization.Serializable

@Serializable
internal data class NewCommentDto(
    val recipeId: String,
    val text: String
)
