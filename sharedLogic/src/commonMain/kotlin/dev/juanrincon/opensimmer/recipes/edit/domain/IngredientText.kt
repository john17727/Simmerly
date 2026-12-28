package dev.juanrincon.opensimmer.recipes.edit.domain

import dev.juanrincon.opensimmer.core.utils.AmountUnit
import dev.juanrincon.opensimmer.core.utils.formatNumber
import dev.juanrincon.opensimmer.core.utils.unitText
import dev.juanrincon.opensimmer.settings.domain.AmountFormat
import dev.juanrincon.opensimmer.settings.domain.NumberStyle
import dev.juanrincon.opensimmer.settings.domain.UnitStyle

private val VULGAR = mapOf(
    '½' to 0.5, '⅓' to 1.0 / 3, '⅔' to 2.0 / 3, '¼' to 0.25, '¾' to 0.75,
    '⅕' to 0.2, '⅖' to 0.4, '⅗' to 0.6, '⅘' to 0.8, '⅙' to 1.0 / 6, '⅚' to 5.0 / 6,
    '⅛' to 0.125, '⅜' to 0.375, '⅝' to 0.625, '⅞' to 0.875,
)

/**
 * Reads an amount the way people type it: "2", "0.5", "2,5", "1½", "1 ½", "1/2", "1 1/2".
 * Blank is null (no amount). Anything else that isn't a number is null too; the editor keeps
 * the text and shows it, but Mealie only stores numbers.
 */
fun parseQuantity(text: String): Double? {
    val t = text.trim().replace(',', '.')
    if (t.isEmpty()) return null
    t.toDoubleOrNull()?.let { return it }
    val parts = t.split(Regex("\\s+"))
    var total = 0.0
    for (part in parts) {
        total += parsePart(part) ?: return null
    }
    return total
}

private fun parsePart(part: String): Double? {
    part.toDoubleOrNull()?.let { return it }
    if ('/' in part) {
        val [n, d] = part.split('/', limit = 2)
        val num = n.toDoubleOrNull() ?: return null
        val den = d.toDoubleOrNull()?.takeIf { it != 0.0 } ?: return null
        return num / den
    }
    val last = part.last()
    val frac = VULGAR[last] ?: return null
    val whole = part.dropLast(1)
    return if (whole.isEmpty()) frac else whole.toDoubleOrNull()?.plus(frac)
}

private val EDIT_FORMAT = AmountFormat(numbers = NumberStyle.Fractions, units = UnitStyle.SpelledOut)

/** How an amount from the server is shown in the Amount field: "1½", "2", "" for none. */
fun formatQuantity(quantity: Double?): String =
    if (quantity == null || quantity == 0.0) "" else formatNumber(quantity, EDIT_FORMAT, scaled = false)

fun EditUnit.toAmountUnit() = AmountUnit(
    name = name,
    pluralName = pluralName,
    abbreviation = abbreviation,
    pluralAbbreviation = pluralAbbreviation,
    useAbbreviation = useAbbreviation,
)

/** "2 tablespoons" or "4": the amount and unit, spelled out as the design writes them. */
fun EditIngredient.Item.amountText(): String {
    val q = parseQuantity(quantity)
    val unitWord = unit?.let { unitText(it.toAmountUnit(), q ?: 1.0, UnitStyle.SpelledOut) }.orEmpty()
    return listOf(quantity.trim(), unitWord).filter { it.isNotBlank() }.joinToString(" ")
}

/**
 * The line the recipe shows, the "Shows as" preview: "¾ teaspoon black pepper, freshly ground".
 * Plain text shows as typed. May contain markdown from the note.
 */
fun EditIngredient.Item.displayText(): String {
    if (food == null && raw.isNotBlank()) return raw
    val foodName = food?.let { f ->
        val q = parseQuantity(quantity)
        val plural = q != null && q > 1.0 && unit == null
        val pluralName = if (plural) f.pluralName?.takeIf { it.isNotBlank() } else null
        (pluralName ?: f.name).lowercase()
    }.orEmpty()
    val head = listOf(amountText(), foodName).filter { it.isNotBlank() }.joinToString(" ")
    return when {
        note.isBlank() -> head
        head.isBlank() -> note
        else -> "$head, $note"
    }
}
