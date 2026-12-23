package dev.juanrincon.simmerly.recipes.domain.model

/**
 * What an ingredient may be replaced with: a food, a note ("your favorite soft herb"), or both.
 * Mealie keeps these apart from the ingredient's own text and gives them no amount.
 */
data class IngredientSubstitution(val foodId: String?, val foodName: String?, val note: String)

/** "or parsley, or your favorite soft herb", or null when there is nothing to show. */
fun List<IngredientSubstitution>.toText(): String? = this
    .map { sub ->
        listOfNotNull(sub.foodName?.trim()?.lowercase(), sub.note.trim()).filter { it.isNotEmpty() }.joinToString(", ")
    }
    .filter { it.isNotEmpty() }
    .takeIf { it.isNotEmpty() }
    ?.joinToString(prefix = "or ", separator = ", or ")
