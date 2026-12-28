package dev.juanrincon.opensimmer.recipes.presentation.details.models

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class IngredientPlainTextTest {

    private fun line(quantity: Double?) = IngredientUi(
        referenceId = "1",
        quantity = quantity,
        display = "Limes and cilantro for topping",
        food = null,
        unit = null,
        note = "Limes and cilantro for topping",
    )

    @Test
    fun `a line without an amount unit or food is plain text`() {
        assertThat(line(quantity = null).isPlainText).isTrue()
        // Mealie stores "no amount" as zero.
        assertThat(line(quantity = 0.0).isPlainText).isTrue()
    }

    @Test
    fun `a line with an amount is not even without a food`() {
        assertThat(line(quantity = 2.0).isPlainText).isFalse()
    }

    @Test
    fun `a linked recipe is not and shows its name when Mealie sends no text`() {
        val linked = line(quantity = 0.0).copy(display = "", linkedRecipe = "Pizza Dough")
        assertThat(linked.isPlainText).isFalse()
        assertThat(linked.formattedDisplay).isEqualTo("Pizza Dough")
    }
}
