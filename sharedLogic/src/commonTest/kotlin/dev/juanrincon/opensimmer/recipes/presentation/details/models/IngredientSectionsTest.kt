package dev.juanrincon.opensimmer.recipes.presentation.details.models

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import dev.juanrincon.opensimmer.recipes.anIngredientUi
import kotlin.test.Test

class IngredientSectionsTest {

    private fun ingredient(id: String, title: String? = null) = anIngredientUi(referenceId = id).copy(title = title)

    private fun List<IngredientSection>.shape() = map { it.title to it.ingredients.map { i -> i.referenceId } }

    @Test
    fun `a list without titles is one untitled section`() {
        val sections = listOf(ingredient("a"), ingredient("b")).sections()

        assertThat(sections.shape()).containsExactly(null to listOf("a", "b"))
    }

    @Test
    fun `each title starts a new section with that ingredient in it`() {
        val sections = listOf(
            ingredient("a", "Dough"), ingredient("b"),
            ingredient("c", "Sauce"), ingredient("d"),
        ).sections()

        assertThat(sections.shape()).containsExactly(
            "Dough" to listOf("a", "b"),
            "Sauce" to listOf("c", "d"),
        )
    }

    @Test
    fun `ingredients before the first title stay untitled and blank titles are ignored`() {
        val sections = listOf(
            ingredient("a"), ingredient("b", "  "),
            ingredient("c", " Topping "),
        ).sections()

        assertThat(sections.shape()).containsExactly(
            null to listOf("a", "b"),
            "Topping" to listOf("c"),
        )
    }

    @Test
    fun `no ingredients means no sections`() {
        assertThat(emptyList<IngredientUi>().sections()).isEmpty()
    }
}
