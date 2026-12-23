package dev.juanrincon.simmerly.recipes.domain

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import dev.juanrincon.simmerly.core.presentation.StringKey
import dev.juanrincon.simmerly.core.presentation.UiText
import dev.juanrincon.simmerly.core.presentation.uiText
import dev.juanrincon.simmerly.recipes.domain.model.IngredientSubstitution
import dev.juanrincon.simmerly.recipes.domain.model.toText
import kotlin.test.Test

class IngredientSubstitutionTest {

    @Test
    fun foodsAndNotesReadAsOneLine() {
        val text = listOf(
            IngredientSubstitution("food-1", "Parsley", ""),
            IngredientSubstitution("food-2", "Basil", "torn"),
            IngredientSubstitution(null, null, " your favorite soft herb "),
        ).toText()
        assertThat(text).isEqualTo(
            UiText.Joined(
                listOf("parsley", "basil, torn", "your favorite soft herb").map { uiText(StringKey.SubstitutionOption, it) },
                ", ",
            )
        )
    }

    @Test
    fun nothingToShowIsNull() {
        assertThat(emptyList<IngredientSubstitution>().toText()).isNull()
        // A food that was deleted on the server leaves its id behind, without a name.
        assertThat(listOf(IngredientSubstitution("gone", null, "")).toText()).isNull()
    }
}
