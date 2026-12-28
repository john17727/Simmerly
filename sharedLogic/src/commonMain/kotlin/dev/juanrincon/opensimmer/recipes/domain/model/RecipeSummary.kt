package dev.juanrincon.opensimmer.recipes.domain.model

import kotlin.time.Instant

data class RecipeSummary(
    val id: String,
    val name: String,
    val image: String,
    val tags: List<Tag>,
    val categories: List<Category> = emptyList(),
    val rating: Double?,
    val totalTime: String?,
    val prepTime: String?,
    val performTime: String?,
    val description: String,
    val isFavorite: Boolean = false,
    /** When it was last made; shown on the card while sorting by "Last made". Null: never. */
    val lastMade: Instant? = null,
)
