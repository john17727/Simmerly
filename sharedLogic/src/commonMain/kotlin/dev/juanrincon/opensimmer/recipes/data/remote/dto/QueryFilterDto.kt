package dev.juanrincon.opensimmer.recipes.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** Mealie's parsed form of a `queryFilterString` (`QueryFilterJSON`), as cookbooks return it. */
@Serializable
internal data class QueryFilterDto(
    val parts: List<QueryFilterPartDto> = emptyList(),
)

/** One comparison. [value] is a string or a list of strings. */
@Serializable
internal data class QueryFilterPartDto(
    val leftParenthesis: String? = null,
    val rightParenthesis: String? = null,
    val logicalOperator: String? = null,
    val attributeName: String? = null,
    val relationalOperator: String? = null,
    val value: JsonElement? = null,
)
