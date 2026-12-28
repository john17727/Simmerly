package dev.juanrincon.opensimmer.recipes.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class LabelDto(
    val id: String,
    val name: String,
    val color: String,
    val groupId: String
)
