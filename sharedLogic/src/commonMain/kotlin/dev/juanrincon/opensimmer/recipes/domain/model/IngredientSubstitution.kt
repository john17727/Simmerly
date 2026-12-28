package dev.juanrincon.opensimmer.recipes.domain.model

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.joined
import dev.juanrincon.opensimmer.core.presentation.uiText

/**
 * What an ingredient may be replaced with: a food, a note ("your favorite soft herb"), or both.
 * Mealie keeps these apart from the ingredient's own text and gives them no amount.
 */
data class IngredientSubstitution(val foodId: String?, val foodName: String?, val note: String)

/** "or parsley, or your favorite soft herb", or null when there is nothing to show. */
fun List<IngredientSubstitution>.toText(): UiText? = this
    .map { sub ->
        listOfNotNull(sub.foodName?.trim()?.lowercase(), sub.note.trim()).filter { it.isNotEmpty() }.joinToString(", ")
    }
    .filter { it.isNotEmpty() }
    .takeIf { it.isNotEmpty() }
    ?.map { uiText(StringKey.SubstitutionOption, it) }
    ?.joined(", ")
