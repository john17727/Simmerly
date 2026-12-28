package dev.juanrincon.opensimmer.core.utils

import assertk.assertThat
import assertk.assertions.isEqualTo
import dev.juanrincon.opensimmer.settings.domain.AmountFormat
import dev.juanrincon.opensimmer.settings.domain.NumberStyle
import dev.juanrincon.opensimmer.settings.domain.UnitStyle
import kotlin.test.Test

class AmountFormatterTest {

    private val fractions = AmountFormat(NumberStyle.Fractions, UnitStyle.Short, roundWhenScaled = true)
    private val exactFractions = fractions.copy(roundWhenScaled = false)
    private val decimals = AmountFormat(NumberStyle.Decimals, UnitStyle.Short, roundWhenScaled = true)
    private val exactDecimals = decimals.copy(roundWhenScaled = false)

    private val tbsp = AmountUnit("tablespoon", "tablespoons", "tbsp", pluralAbbreviation = null, useAbbreviation = true)
    private val cup = AmountUnit("cup", "cups", "cup", useAbbreviation = false)

    @Test
    fun `scaled amounts snap to easy fractions`() {
        assertThat(formatNumber(1.875, fractions, scaled = true)).isEqualTo("1⅞")
        assertThat(formatNumber(0.3125, fractions, scaled = true)).isEqualTo("⅓")
        assertThat(formatNumber(3.75, fractions, scaled = true)).isEqualTo("3¾")
        assertThat(formatNumber(0.95, fractions, scaled = true)).isEqualTo("1")
        assertThat(formatNumber(2.0, fractions, scaled = true)).isEqualTo("2")
    }

    @Test
    fun `a tiny scaled amount never rounds to nothing`() {
        assertThat(formatNumber(0.02, fractions, scaled = true)).isEqualTo("⅛")
    }

    @Test
    fun `scaled amounts without rounding show exact sixteenths`() {
        assertThat(formatNumber(0.3125, exactFractions, scaled = true)).isEqualTo("5/16")
        assertThat(formatNumber(1.3125, exactFractions, scaled = true)).isEqualTo("1 5/16")
        assertThat(formatNumber(1.5, exactFractions, scaled = true)).isEqualTo("1½")
        assertThat(formatNumber(1.0 / 3, exactFractions, scaled = true)).isEqualTo("5/16")
    }

    @Test
    fun `unscaled amounts are shown as stored`() {
        assertThat(formatNumber(0.5, fractions, scaled = false)).isEqualTo("½")
        assertThat(formatNumber(1.0 / 3, fractions, scaled = false)).isEqualTo("⅓")
        assertThat(formatNumber(0.3, fractions, scaled = false)).isEqualTo("0.3")
        assertThat(formatNumber(0.0625, fractions, scaled = false)).isEqualTo("1/16")
        assertThat(formatNumber(3.0, fractions, scaled = false)).isEqualTo("3")
        assertThat(formatNumber(0.3, decimals, scaled = false)).isEqualTo("0.3")
    }

    @Test
    fun `decimals keep two places when rounding and three otherwise`() {
        assertThat(formatNumber(1.875, decimals, scaled = true)).isEqualTo("1.88")
        assertThat(formatNumber(1.875, exactDecimals, scaled = true)).isEqualTo("1.875")
        assertThat(formatNumber(0.3125, decimals, scaled = false)).isEqualTo("0.313")
        assertThat(formatNumber(1.5, decimals, scaled = false)).isEqualTo("1.5")
    }

    @Test
    fun `short units use the abbreviation and fall back to the name`() {
        assertThat(formatAmount(2.0, tbsp, fractions, scaled = false)).isEqualTo("2 tbsp")
        assertThat(formatAmount(2.0, tbsp.copy(pluralAbbreviation = "tbsps"), fractions, false)).isEqualTo("2 tbsps")
        assertThat(formatAmount(2.0, tbsp.copy(abbreviation = ""), fractions, false)).isEqualTo("2 tablespoons")
    }

    @Test
    fun `spelled out units use singular or plural names`() {
        val spelled = fractions.copy(units = UnitStyle.SpelledOut)
        assertThat(formatAmount(0.25, tbsp, spelled, scaled = false)).isEqualTo("¼ tablespoon")
        assertThat(formatAmount(1.0, tbsp, spelled, scaled = false)).isEqualTo("1 tablespoon")
        assertThat(formatAmount(1.5, tbsp, spelled, scaled = false)).isEqualTo("1½ tablespoons")
        assertThat(formatAmount(2.0, tbsp.copy(pluralName = null), spelled, false)).isEqualTo("2 tablespoon")
    }

    @Test
    fun `same as Mealie follows each unit abbreviation flag`() {
        val mealie = fractions.copy(units = UnitStyle.SameAsMealie)
        assertThat(formatAmount(2.0, tbsp, mealie, scaled = false)).isEqualTo("2 tbsp")
        assertThat(formatAmount(1.5, cup, mealie, scaled = false)).isEqualTo("1½ cups")
    }

    @Test
    fun `amounts without a unit are just the number`() {
        assertThat(formatAmount(3.75, null, fractions, scaled = true)).isEqualTo("3¾")
    }
}
