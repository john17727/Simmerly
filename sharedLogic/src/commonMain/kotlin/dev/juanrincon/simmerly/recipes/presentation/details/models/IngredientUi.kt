package dev.juanrincon.simmerly.recipes.presentation.details.models

import dev.juanrincon.simmerly.core.utils.AmountUnit
import dev.juanrincon.simmerly.core.utils.capitalizeWords
import dev.juanrincon.simmerly.core.utils.formatAmount
import dev.juanrincon.simmerly.settings.domain.AmountFormat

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
) {
    val formattedDisplay: String = if (food != null) {
        if ((quantity ?: 2.0) > 1.0) {
            (food.pluralName ?: food.name).capitalizeWords()
        } else {
            (food.name).capitalizeWords()
        }
    } else {
        display
    }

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

fun UnitUi.toAmountUnit() = AmountUnit(
    name = name,
    pluralName = pluralName,
    abbreviation = abbreviation,
    pluralAbbreviation = pluralAbbreviation,
    useAbbreviation = useAbbreviation,
)
