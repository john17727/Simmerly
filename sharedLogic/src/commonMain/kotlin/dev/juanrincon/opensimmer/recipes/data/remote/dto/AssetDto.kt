package dev.juanrincon.opensimmer.recipes.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class AssetDto(
    val name: String,
    val icon: String,
    val fileName: String
)
