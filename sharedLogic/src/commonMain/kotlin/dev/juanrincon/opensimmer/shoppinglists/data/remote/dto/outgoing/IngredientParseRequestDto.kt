package dev.juanrincon.opensimmer.shoppinglists.data.remote.dto.outgoing

import kotlinx.serialization.Serializable

/** Leaves `parser` out, so the server uses its default (`nlp`). */
@Serializable
internal data class IngredientParseRequestDto(val ingredient: String)
