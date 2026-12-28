package dev.juanrincon.opensimmer.recipes.domain.model

import kotlin.time.Instant

data class Unit(
    val id: String,
    val name: String,
    val pluralName: String?,
    val description: String,
    val fraction: Boolean,
    val abbreviation: String,
    val pluralAbbreviation: String?,
    val useAbbreviation: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant
)
