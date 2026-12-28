package dev.juanrincon.opensimmer.recipes.domain.model

import kotlin.time.Instant

data class Food(
    val id: String,
    val name: String,
    val pluralName: String?,
    val description: String,
    val labelId: String?,
//    val label: Label, // TODO: Maybe add label, might not need it
    val createdAt: Instant,
    val updatedAt: Instant
)
