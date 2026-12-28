package dev.juanrincon.opensimmer.recipes.domain.model

import kotlin.time.Instant

data class Comment(
    val text: String,
    val id: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    val user: User
)
