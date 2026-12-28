package dev.juanrincon.opensimmer.recipes.data.remote.dto.outgoing

import kotlinx.serialization.Serializable

/**
 * Body for `PATCH /api/recipes/{slug}/last-made`. [timestamp] is an ISO-8601 instant string, or
 * null for "never made". It has no default on purpose: defaults aren't sent, and Mealie rejects a
 * body without the field.
 */
@Serializable
internal data class RecipeLastMadeDto(
    val timestamp: String?
)
