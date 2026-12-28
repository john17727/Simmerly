package dev.juanrincon.opensimmer.recipes.edit

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import dev.juanrincon.opensimmer.recipes.edit.domain.EditFood
import dev.juanrincon.opensimmer.recipes.edit.domain.EditIngredient
import dev.juanrincon.opensimmer.recipes.edit.domain.EditUnit
import dev.juanrincon.opensimmer.recipes.edit.domain.displayText
import dev.juanrincon.opensimmer.recipes.edit.domain.formatQuantity
import dev.juanrincon.opensimmer.recipes.edit.domain.parseQuantity
import kotlin.test.Test

class IngredientTextTest {

    @Test
    fun amountsAreReadTheWayPeopleTypeThem() {
        assertThat(parseQuantity("2")).isEqualTo(2.0)
        assertThat(parseQuantity("0.5")).isEqualTo(0.5)
        assertThat(parseQuantity("2,5")).isEqualTo(2.5)
        assertThat(parseQuantity("½")).isEqualTo(0.5)
        assertThat(parseQuantity("1½")).isEqualTo(1.5)
        assertThat(parseQuantity("1 ½")).isEqualTo(1.5)
        assertThat(parseQuantity("1/2")).isEqualTo(0.5)
        assertThat(parseQuantity("1 1/2")).isEqualTo(1.5)
        assertThat(parseQuantity(" ")).isNull()
        assertThat(parseQuantity("a splash")).isNull()
        assertThat(parseQuantity("1/0")).isNull()
    }

    @Test
    fun serverAmountsShowAsFractions() {
        assertThat(formatQuantity(1.5)).isEqualTo("1½")
        assertThat(formatQuantity(2.0)).isEqualTo("2")
        assertThat(formatQuantity(0.0)).isEqualTo("")
        assertThat(formatQuantity(null)).isEqualTo("")
    }

    @Test
    fun showsAsSpellsOutTheUnitAndAddsTheNote() {
        val pepper = EditIngredient.Item(
            key = "k",
            quantity = "¾",
            unit = EditUnit(id = "tsp", name = "teaspoon", pluralName = "teaspoons", abbreviation = "tsp"),
            food = EditFood(id = "f", name = "Black pepper"),
            note = "freshly ground",
        )
        assertThat(pepper.displayText()).isEqualTo("¾ teaspoon black pepper, freshly ground")
        assertThat(pepper.copy(quantity = "2").displayText()).isEqualTo("2 teaspoons black pepper, freshly ground")
    }

    @Test
    fun countedFoodsUseTheirPluralAndPlainTextShowsAsTyped() {
        val lemons = EditIngredient.Item(key = "k", quantity = "2", food = EditFood("f", "Lemon", pluralName = "Lemons"), note = "halved")
        assertThat(lemons.displayText()).isEqualTo("2 lemons, halved")
        assertThat(EditIngredient.Item(key = "k", raw = "3 cups cooked rice").displayText()).isEqualTo("3 cups cooked rice")
    }
}
