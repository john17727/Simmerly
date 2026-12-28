package dev.juanrincon.opensimmer.recipes.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class InstructionDto(
    val id: String,
    val title: String,
    val summary: String,
    val text: String,
    val ingredientReferences: List<ReferenceDto>,
    /** The step's cook-mode timer, when one was set. */
    val durationSeconds: Int? = null,
)
