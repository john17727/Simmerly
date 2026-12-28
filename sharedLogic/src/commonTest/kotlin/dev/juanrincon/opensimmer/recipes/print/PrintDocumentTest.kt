package dev.juanrincon.opensimmer.recipes.print

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.recipes.domain.model.Note
import dev.juanrincon.opensimmer.recipes.presentation.details.models.FoodUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.settings.domain.AmountFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PrintDocumentTest {
    private fun ingredient(name: String, quantity: Double?, title: String? = null, note: String? = null) =
        IngredientUi(name, quantity, name, FoodUi(name, null), null, note, title = title)

    private val recipe = RecipeDetailUi.emptyRecipe.copy(title = UiText.Dynamic("Pie"))

    @Test
    fun `amounts are apart from the rest of the line`() {
        val sections = recipe.copy(
            ingredients = listOf(
                ingredient("flour", 2.5, title = "Crust"),
                ingredient("salt", null, note = "*to taste*"),
                IngredientUi("x", null, "1 cup of love", null, null, null),
            ),
        ).printDocument(AmountFormat()).ingredients
        assertEquals("Crust", sections.single().title)
        assertEquals(
            listOf(
                PrintIngredient("2½", UiText.Dynamic("flour")),
                PrintIngredient(null, UiText.Dynamic("salt, to taste")),
                PrintIngredient(null, UiText.Dynamic("1 cup of love")),
            ),
            sections.single().items,
        )
    }

    @Test
    fun `steps are numbered across sections and only show their own summary`() {
        val steps = recipe.copy(
            instructions = listOf(
                InstructionUi("a", "Crust", UiText.Dynamic("Mix"), "Mix **well**.", hasOwnSummary = true),
                InstructionUi("b", " ", UiText.Dynamic("Step 2"), "Rest:\n- covered"),
            ),
        ).printDocument(AmountFormat()).steps
        assertEquals(PrintStep(1, "Crust", "Mix.", "Mix well."), steps[0])
        assertEquals(PrintStep(2, null, null, "Rest:\n• covered"), steps[1])
    }

    @Test
    fun `facts and notes that are missing are left out`() {
        val document = recipe.copy(
            servings = 4.0, prepTime = "10 min", totalTime = " ",
            notes = listOf(Note(1, "Make ahead", "Keeps."), Note(2, "", "")),
        ).printDocument(AmountFormat())
        assertEquals(listOf(PrintFact(uiText(StringKey.PrintServes), "4"), PrintFact(uiText(StringKey.PrintPrep), "10 min")), document.facts)
        assertEquals(listOf(PrintNote("Make ahead.", "Keeps.")), document.notes)
        assertNull(document.source)
    }

    @Test
    fun `the source is short`() {
        assertEquals("example.com/pie", recipe.copy(link = "https://www.example.com/pie/").printDocument(AmountFormat()).source)
    }
}
