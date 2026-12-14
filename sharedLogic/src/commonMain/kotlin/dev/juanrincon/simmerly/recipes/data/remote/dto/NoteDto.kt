package dev.juanrincon.simmerly.recipes.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class NoteDto(
    val title: String,
    val text: String
)
