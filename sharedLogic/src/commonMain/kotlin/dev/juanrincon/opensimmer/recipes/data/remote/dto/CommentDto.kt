package dev.juanrincon.opensimmer.recipes.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class CommentDto(
    val recipeId: String,
    val text: String,
    val id: String,
    val createdAt: String,
    val updatedAt: String,
    val userId: String,
    val user: UserDto
)