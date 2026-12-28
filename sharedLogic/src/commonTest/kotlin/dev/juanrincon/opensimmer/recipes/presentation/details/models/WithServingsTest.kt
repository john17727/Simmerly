package dev.juanrincon.opensimmer.recipes.presentation.details.models

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.recipes.aRecipeDetailUi
import dev.juanrincon.opensimmer.recipes.anIngredientUi
import kotlin.test.Test

class WithServingsTest {

    @Test
    fun `scaling away and back returns the recipe own amounts`() {
        val recipe = aRecipeDetailUi(servings = 3.0, ingredients = listOf(anIngredientUi(quantity = 1.0 / 3)))

        val scaled = recipe.withServings(7.0)
        assertThat(scaled.ingredients[0].scaled).isTrue()

        val back = scaled.withServings(5.0).withServings(3.0)
        assertThat(back.ingredients[0].quantity).isEqualTo(1.0 / 3)
        assertThat(back.ingredients[0].scaled).isFalse()
    }

    @Test
    fun `scaling multiplies from the recipe servings`() {
        val recipe = aRecipeDetailUi(servings = 4.0, ingredients = listOf(anIngredientUi(quantity = 2.0)))
        val scaled = recipe.withServings(5.0).withServings(6.0)
        assertThat(scaled.ingredients[0].quantity).isEqualTo(3.0)
        assertThat(scaled.baseServings).isEqualTo(4.0)
    }
}
