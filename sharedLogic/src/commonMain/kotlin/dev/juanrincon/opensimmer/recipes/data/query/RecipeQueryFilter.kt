package dev.juanrincon.opensimmer.recipes.data.query

import dev.juanrincon.opensimmer.recipes.data.remote.dto.QueryFilterPartDto
import dev.juanrincon.opensimmer.recipes.domain.query.LastMadeFilter
import dev.juanrincon.opensimmer.recipes.domain.query.MinRating
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerFilter
import dev.juanrincon.opensimmer.recipes.domain.query.ReadyIn
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Turns [RecipeFilters] into a Mealie `queryFilter` string and back. The same string serves a
 * live query on `GET /api/recipes` and a cookbook's saved `queryFilterString`, so what Save as
 * cookbook stores is exactly what the list was showing.
 */
internal object RecipeQueryFilter {

    const val FAVORITED_BY = "favorited_by.id"
    const val TOTAL_TIME = "total_time_seconds"
    const val RATING = "rating"
    const val LAST_MADE = "last_made"
    const val CATEGORIES = "recipe_category.id"
    const val FOODS = "recipe_ingredient.food.id"
    const val TAGS = "tags.id"
    const val TOOLS = "tools.id"
    const val ADDED_BY = "user_id"

    /** Mealie's relative date, for a saved cookbook whose "not made lately" should keep moving. */
    const val RELATIVE_MONTH_AGO = $$"$NOW-30d"

    /**
     * The `queryFilter` for [filters], or null when they filter nothing.
     *
     * @param userId the signed-in user, for "Only my favorites".
     * @param lastMadeCutoff the date "not in the last month" compares with: an ISO instant for a
     * live query, or [RELATIVE_MONTH_AGO] for a saved cookbook.
     */
    fun build(filters: RecipeFilters, userId: String?, lastMadeCutoff: String): String? {
        val clauses = buildList {
            if (filters.favoritesOnly && userId != null) add("$FAVORITED_BY = ${quote(userId)}")
            when (val readyIn = filters.readyIn) {
                ReadyIn.Any -> Unit
                ReadyIn.OverAnHour -> add("$TOTAL_TIME > 3600")
                else -> add("$TOTAL_TIME <= ${readyIn.maxMinutes!! * 60}")
            }
            filters.minRating.stars?.let { add("$RATING >= $it") }
            when (filters.lastMade) {
                LastMadeFilter.Any -> Unit
                LastMadeFilter.Never -> add("$LAST_MADE IS NULL")
                LastMadeFilter.NotInTheLastMonth ->
                    add("($LAST_MADE <= ${quote(lastMadeCutoff)} OR $LAST_MADE IS NULL)")
            }
            group(CATEGORIES, filters.categories)?.let(::add)
            group(FOODS, filters.foods)?.let(::add)
            group(TAGS, filters.tags)?.let(::add)
            group(TOOLS, filters.tools)?.let(::add)
            if (filters.addedBy.isNotEmpty()) add("$ADDED_BY IN ${list(filters.addedBy)}")
        }
        return clauses.takeIf { it.isNotEmpty() }?.joinToString(" AND ")
    }

    private fun group(attribute: String, group: OrganizerFilter): String? {
        if (!group.isActive) return null
        val operator = if (group.matchAll) "CONTAINS ALL" else "IN"
        return "$attribute $operator ${list(group.ids)}"
    }

    private fun list(ids: Set<String>) = ids.sorted().joinToString(", ", "[", "]") { quote(it) }

    private fun quote(value: String) = "\"" + value.replace("\"", "\\\"") + "\""

    /**
     * Reads a cookbook's parsed filter back into [RecipeFilters]. Returns null when it uses
     * anything OpenSimmer can't show and edit (an OR across different filters, a field or operator
     * the Filters sheet doesn't have, someone else's favorites): such a cookbook is read-only
     * here, with "Edit filters in Mealie".
     */
    fun parse(parts: List<QueryFilterPartDto>, userId: String?): RecipeFilters? {
        if (parts.isEmpty()) return RecipeFilters()
        val clauses = clauses(parts) ?: return null
        var filters = RecipeFilters()
        val seen = mutableSetOf<String>()
        clauses.forEachIndexed { index, clause ->
            // Only AND may join clauses; the first one has no operator (Mealie may send AND).
            val joiner = clause.first().logicalOperator?.uppercase()
            if (index > 0 && joiner != "AND") return null
            val parsed = if (clause.size == 1) {
                single(clause.first(), filters, userId)
            } else {
                lastMadeGroup(clause, filters)
            } ?: return null
            val [attribute, updated] = parsed
            if (!seen.add(attribute)) return null
            filters = updated
        }
        return filters
    }

    /** Splits the parts into top-level clauses: single parts, or one parenthesized run. */
    private fun clauses(parts: List<QueryFilterPartDto>): List<List<QueryFilterPartDto>>? {
        val result = mutableListOf<List<QueryFilterPartDto>>()
        var current = mutableListOf<QueryFilterPartDto>()
        var depth = 0
        for (part in parts) {
            val opens = part.leftParenthesis.orEmpty().count { it == '(' }
            val closes = part.rightParenthesis.orEmpty().count { it == ')' }
            depth += opens
            current += part
            depth -= closes
            if (depth < 0) return null
            // Nesting deeper than one group is beyond what the sheet can express.
            if (depth > 1) return null
            if (depth == 0) {
                result += current
                current = mutableListOf()
            }
        }
        return if (depth == 0 && current.isEmpty()) result else null
    }

    private fun single(
        part: QueryFilterPartDto,
        filters: RecipeFilters,
        userId: String?,
    ): Pair<String, RecipeFilters>? {
        val attribute = part.attributeName ?: return null
        val operator = part.relationalOperator?.uppercase() ?: return null
        val updated = when (attribute) {
            FAVORITED_BY -> {
                val id = part.stringValue() ?: return null
                if (operator != "=" || userId == null || id != userId) return null
                filters.copy(favoritesOnly = true)
            }
            TOTAL_TIME -> {
                val seconds = part.stringValue()?.toDoubleOrNull()?.toInt() ?: return null
                val readyIn = when (operator) {
                    ">" if seconds == 3600 -> ReadyIn.OverAnHour
                    "<=" -> ReadyIn.entries.firstOrNull { it.maxMinutes?.times(60) == seconds }
                    else -> null
                } ?: return null
                filters.copy(readyIn = readyIn)
            }
            RATING -> {
                val stars = part.stringValue()?.toDoubleOrNull() ?: return null
                if (operator != ">=" || stars % 1.0 != 0.0) return null
                val rating = MinRating.entries.firstOrNull { it.stars == stars.toInt() } ?: return null
                filters.copy(minRating = rating)
            }
            LAST_MADE -> {
                if (operator != "IS" || part.stringValue()?.uppercase() != "NULL") return null
                filters.copy(lastMade = LastMadeFilter.Never)
            }
            CATEGORIES -> filters.copy(categories = organizer(part, operator) ?: return null)
            FOODS -> filters.copy(foods = organizer(part, operator) ?: return null)
            TAGS -> filters.copy(tags = organizer(part, operator) ?: return null)
            TOOLS -> filters.copy(tools = organizer(part, operator) ?: return null)
            ADDED_BY -> {
                if (operator != "IN") return null
                val ids = part.listValue() ?: return null
                filters.copy(addedBy = ids.toSet())
            }
            else -> return null
        }
        return attribute to updated
    }

    /** `(last_made <= <date> OR last_made IS NULL)`, in either order. */
    private fun lastMadeGroup(
        clause: List<QueryFilterPartDto>,
        filters: RecipeFilters,
    ): Pair<String, RecipeFilters>? {
        if (clause.size != 2) return null
        if (clause.any { it.attributeName != LAST_MADE }) return null
        if (clause[1].logicalOperator?.uppercase() != "OR") return null
        val operators = clause.map { it.relationalOperator?.uppercase() to it.stringValue()?.uppercase() }
        val hasBefore = operators.any { [op, value] -> op == "<=" && value != null && value != "NULL" }
        val hasNull = operators.any { [op, value] -> op == "IS" && value == "NULL" }
        if (!hasBefore || !hasNull) return null
        return LAST_MADE to filters.copy(lastMade = LastMadeFilter.NotInTheLastMonth)
    }

    private fun organizer(part: QueryFilterPartDto, operator: String): OrganizerFilter? {
        val ids = part.listValue()?.takeIf { it.isNotEmpty() } ?: return null
        return when (operator) {
            "IN" -> OrganizerFilter(ids.toSet(), matchAll = false)
            "CONTAINS ALL" -> OrganizerFilter(ids.toSet(), matchAll = true)
            else -> null
        }
    }

    private fun QueryFilterPartDto.stringValue(): String? = when (val v = value) {
        is JsonPrimitive -> v.contentOrNull
        is JsonArray -> v.singleOrNull()?.jsonPrimitive?.contentOrNull
        else -> null
    }

    private fun QueryFilterPartDto.listValue(): List<String>? = when (val v = value) {
        is JsonArray -> v.map { it.jsonPrimitive.contentOrNull ?: return null }
        is JsonPrimitive -> v.contentOrNull?.let(::listOf)
        else -> null
    }
}
