package dev.juanrincon.opensimmer.recipes.share

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.english
import dev.juanrincon.opensimmer.recipes.aRecipeDetailUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.FoodUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.withServings
import dev.juanrincon.opensimmer.recipes.share.presentation.ShareParts
import dev.juanrincon.opensimmer.recipes.share.presentation.emailUri
import dev.juanrincon.opensimmer.recipes.share.presentation.shareText
import dev.juanrincon.opensimmer.settings.domain.AmountFormat
import kotlin.test.Test

class RecipeShareTextTest {

    private fun ingredient(
        name: String,
        quantity: Double? = null,
        note: String? = null,
        plural: String? = null,
        title: String? = null,
        substitution: String? = null,
    ) = IngredientUi(
        referenceId = name, quantity = quantity, display = name, food = FoodUi(name = name, pluralName = plural),
        unit = null, note = note, title = title, substitutionText = substitution?.let { UiText.Dynamic(it) },
    )

    private fun step(text: String, summary: String? = null, title: String? = null) = InstructionUi(
        id = text, title = title, summary = UiText.Dynamic(summary ?: "Step 1"), text = text, hasOwnSummary = summary != null,
    )

    private val recipe = aRecipeDetailUi(
        ingredients = listOf(
            ingredient("lemon", 1.0, note = "halved, *plus more*", plural = "lemons"),
            ingredient("milk", substitution = "or oat milk"),
        ),
    ).copy(
        title = UiText.Dynamic("Lemon chicken"),
        totalTime = "40 min",
        link = "https://example.com/lemon",
        instructions = listOf(
            step("Combine:\n- salt\n* pepper\nSet **aside**.", summary = "Make the rub"),
            step("Bake."),
        ),
    )

    @Test
    fun writesTheWholeRecipeWithoutMarkdown() {
        assertThat(recipe.shareText(ShareParts(), AmountFormat()).english()).isEqualTo(
            """
            Lemon chicken
            4 servings · 40 min

            INGREDIENTS
            • 1 lemon, halved, plus more
            • milk; or oat milk

            STEPS
            1. Make the rub. Combine:
            • salt
            • pepper
            Set aside.
            2. Bake.

            Original recipe: https://example.com/lemon
            """.trimIndent()
        )
    }

    @Test
    fun leavesOutWhatIsTurnedOff() {
        val text = recipe.shareText(ShareParts(ingredients = false, originalLink = false), AmountFormat()).english()
        assertThat(text).doesNotContain("INGREDIENTS")
        assertThat(text).doesNotContain("example.com")
        assertThat(text).contains("STEPS")
    }

    @Test
    fun usesTheServingsSetOnTheRecipe() {
        val text = recipe.withServings(8.0).shareText(ShareParts(), AmountFormat()).english()
        assertThat(text).contains("8 servings")
        assertThat(text).contains("• 2 lemons")
    }

    @Test
    fun keepsSectionHeadings() {
        val text = recipe.copy(
            ingredients = listOf(ingredient("rice"), ingredient("yogurt", title = "For the sauce")),
            instructions = listOf(step("Cook."), step("Stir.", title = "Sauce")),
        ).shareText(ShareParts(), AmountFormat()).english()
        assertThat(text).contains("• rice\n\nFor the sauce\n• yogurt")
        assertThat(text).contains("1. Cook.\n\nSauce\n2. Stir.")
    }

    @Test
    fun emailsEscapeWhatTheyCarry() {
        assertThat(emailUri("Mac & cheese", "https://a.b/c?d=e"))
            .isEqualTo("mailto:?subject=Mac%20%26%20cheese&body=https%3A%2F%2Fa.b%2Fc%3Fd%3De")
    }
}
