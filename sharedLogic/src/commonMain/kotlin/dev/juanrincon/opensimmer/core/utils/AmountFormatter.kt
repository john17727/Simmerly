package dev.juanrincon.opensimmer.core.utils

import dev.juanrincon.opensimmer.settings.domain.AmountFormat
import dev.juanrincon.opensimmer.settings.domain.NumberStyle
import dev.juanrincon.opensimmer.settings.domain.UnitStyle
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToLong

/** The parts of a Mealie unit that decide how it is written. */
data class AmountUnit(
    val name: String,
    val pluralName: String? = null,
    val abbreviation: String = "",
    val pluralAbbreviation: String? = null,
    val useAbbreviation: Boolean = false,
)

/**
 * "1½ tbsp", "1.5 tablespoons" or just "3": [quantity] and [unit] written the way [format] asks.
 * [scaled] is true when the amount was multiplied for a different number of servings; only then
 * does [AmountFormat.roundWhenScaled] snap it to an easy measure.
 */
fun formatAmount(quantity: Double, unit: AmountUnit?, format: AmountFormat, scaled: Boolean): String {
    val number = formatNumber(quantity, format, scaled)
    val unitText = unit?.let { unitText(it, quantity, format.units) }?.takeIf { it.isNotBlank() }
    return if (unitText == null) number else "$number $unitText"
}

/** Just the number part of [formatAmount]. */
fun formatNumber(quantity: Double, format: AmountFormat, scaled: Boolean): String {
    val round = scaled && format.roundWhenScaled
    return when (format.numbers) {
        NumberStyle.Decimals -> decimals(quantity, if (round) 2 else 3)
        NumberStyle.Fractions -> when {
            round -> easyFraction(quantity)
            scaled -> sixteenths(quantity)
            else -> exactFraction(quantity)
        }
    }
}

/** The unit's name for [quantity] in the given [style]. */
fun unitText(unit: AmountUnit, quantity: Double, style: UnitStyle): String {
    val plural = quantity > 1.0
    val short = when (style) {
        UnitStyle.Short -> unit.abbreviation.isNotBlank()
        UnitStyle.SpelledOut -> false
        UnitStyle.SameAsMealie -> unit.useAbbreviation && unit.abbreviation.isNotBlank()
    }
    return if (short) {
        unit.pluralAbbreviation?.takeIf { plural && it.isNotBlank() } ?: unit.abbreviation
    } else {
        unit.pluralName?.takeIf { plural && it.isNotBlank() } ?: unit.name
    }
}

private val EASY_FRACTIONS = listOf(
    0.0 to "",
    1.0 / 8 to "⅛",
    1.0 / 4 to "¼",
    1.0 / 3 to "⅓",
    3.0 / 8 to "⅜",
    1.0 / 2 to "½",
    5.0 / 8 to "⅝",
    2.0 / 3 to "⅔",
    3.0 / 4 to "¾",
    7.0 / 8 to "⅞",
    1.0 to "",
)

/** Snaps to the nearest easy measure; anything above zero shows as at least ⅛. */
private fun easyFraction(quantity: Double): String {
    if (quantity <= 0.0) return "0"
    var whole = floor(quantity).toLong()
    val [value, glyph] = EASY_FRACTIONS.minBy { abs(it.first - (quantity - whole)) }
    if (value == 1.0) whole += 1
    return when {
        whole == 0L && glyph.isEmpty() -> "⅛"
        whole == 0L -> glyph
        else -> "$whole$glyph"
    }
}

/** The nearest 16th, reduced: "1 5/16", "⅜" stays a glyph when it is one. */
private fun sixteenths(quantity: Double): String {
    var whole = floor(quantity).toLong()
    var n = ((quantity - whole) * 16).roundToLong()
    if (n == 16L) {
        whole += 1
        n = 0
    }
    if (n == 0L) return if (whole == 0L && quantity > 0.0) "1/16" else whole.toString()
    EASY_FRACTIONS.firstOrNull { it.second.isNotEmpty() && abs(it.first - n / 16.0) < 1e-9 }?.let { [_, glyph] ->
        return if (whole == 0L) glyph else "$whole$glyph"
    }
    var d = 16L
    val g = gcd(n, d)
    n /= g
    d /= g
    return if (whole == 0L) "$n/$d" else "$whole $n/$d"
}

/** As stored: a fraction only when the value really is one, otherwise up to two decimals. */
private fun exactFraction(quantity: Double): String {
    val whole = floor(quantity).toLong()
    val frac = quantity - whole
    if (frac < 0.01) return whole.toString()
    if (frac > 0.99) return (whole + 1).toString()
    EASY_FRACTIONS.firstOrNull { it.second.isNotEmpty() && abs(it.first - frac) < 0.01 }?.let { [_, glyph] ->
        return if (whole == 0L) glyph else "$whole$glyph"
    }
    val n = (frac * 16).roundToLong()
    if (abs(n / 16.0 - frac) < 0.005) return sixteenths(quantity)
    return decimals(quantity, 2)
}

/** Up to [places] decimals, halves rounded up as a cook would ("0.313", not "0.312"). */
private fun decimals(quantity: Double, places: Int): String =
    (floor(quantity * 10.0.pow(places) + 0.5) / 10.0.pow(places)).format(places)

private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
