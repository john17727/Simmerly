package dev.juanrincon.opensimmer.recipes.domain.model

import kotlin.time.Instant

/** What was changed by recording that a recipe was made, so it can be undone. */
data class RecipeMade(
    /** The timeline entry that was added. */
    val eventId: String,
    /** When the recipe was last made before this; null if it never was. */
    val previousLastMade: Instant?,
)
