package dev.juanrincon.opensimmer.recipes.presentation.details.models

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.joined
import dev.juanrincon.opensimmer.core.utils.AmountUnit
import dev.juanrincon.opensimmer.core.utils.capitalizeWords
import dev.juanrincon.opensimmer.core.utils.formatAmount
import dev.juanrincon.opensimmer.recipes.domain.markdownToPlainText
import dev.juanrincon.opensimmer.settings.domain.AmountFormat

data class IngredientUi(
    val referenceId: String,
    val quantity: Double?,
    val display: String,
    val food: FoodUi?,
    val unit: UnitUi?,
    val note: String?,
    /** The amount the recipe itself asks for, before any change of servings. */
    val baseQuantity: Double? = quantity,
    /** Whether [quantity] was scaled away from [baseQuantity] for a different number of servings. */
    val scaled: Boolean = false,
    /** The heading of the section this ingredient starts, as Mealie stores it on its first ingredient. */
    val title: String? = null,
    /** "or parsley, or your favorite soft herb": what else would do. Shown apart from the amount. */
    val substitutionText: UiText? = null,
    /** The name of the recipe this line stands for, when it is one. */
    val linkedRecipe: String? = null,
) {
    val formattedDisplay: String = if (food != null) {
        if ((quantity ?: 2.0) > 1.0) {
            (food.pluralName ?: food.name).capitalizeWords()
        } else {
            (food.name).capitalizeWords()
        }
    } else {
        // Mealie leaves a linked recipe's name out of the line it writes.
        display.ifBlank { linkedRecipe.orEmpty() }
    }

    /** A whole line as text, which the editor offers to match: a line with an amount but no food isn't one, nor is a linked recipe. */
    val isPlainText: Boolean
        get() = food == null && linkedRecipe == null && unit == null && (baseQuantity ?: 0.0) == 0.0 && display.isNotBlank()

    /** [formattedDisplay] without the markdown an unparsed line may carry, for chips and checklists. */
    val plainDisplay: String get() = formattedDisplay.markdownToPlainText()

    /** [plainDisplay] with its substitutions, for chips, which have no second line. */
    val chipLabel: UiText get() = listOfNotNull(plainDisplay.asUiText(), substitutionText).joined(" ")

    /** [note] without its markdown, for the same places. */
    val plainNote: String? get() = note?.markdownToPlainText()

    /**
     * "1½ tbsp" written the way the Amounts setting asks, or null for an unparsed line (shown
     * as Mealie's own [display] text instead) or a line without an amount.
     */
    fun formattedQuantity(format: AmountFormat): String? {
        if (food == null) return null
        val quantity = quantity ?: return null
        return formatAmount(quantity, unit?.toAmountUnit(), format, scaled)
    }
}

/** A run of ingredients under one heading. The first section has no [title] when the list doesn't open with one. */
data class IngredientSection(val title: String?, val ingredients: List<IngredientUi>)

/** Splits the flat list into sections, starting a new one at each ingredient that carries a title. */
fun List<IngredientUi>.sections(): List<IngredientSection> {
    val sections = mutableListOf<IngredientSection>()
    var title: String? = null
    var current = mutableListOf<IngredientUi>()
    forEach { ingredient ->
        val heading = ingredient.title?.trim()?.takeIf { it.isNotEmpty() }
        if (heading != null) {
            if (current.isNotEmpty() || title != null) sections += IngredientSection(title, current)
            title = heading
            current = mutableListOf()
        }
        current += ingredient
    }
    if (current.isNotEmpty() || title != null) sections += IngredientSection(title, current)
    return sections
}

fun UnitUi.toAmountUnit() = AmountUnit(
    name = name,
    pluralName = pluralName,
    abbreviation = abbreviation,
    pluralAbbreviation = pluralAbbreviation,
    useAbbreviation = useAbbreviation,
)
