package dev.juanrincon.opensimmer.recipes.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class TagDto(
    val id: String,
    val groupId: String,
    val name: String,
    val slug: String
)
