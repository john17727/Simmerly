package dev.juanrincon.opensimmer.recipes.presentation.details.orbit

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.uiText

enum class RecipeTab {
    Overview,
    Ingredients,
    Instructions,
    Notes,
    Nutrition,
}

val RecipeTab.label: UiText
    get() = when (this) {
        RecipeTab.Overview -> uiText(StringKey.RecipeTabOverview)
        RecipeTab.Ingredients -> uiText(StringKey.RecipeTabIngredients)
        RecipeTab.Instructions -> uiText(StringKey.RecipeTabInstructions)
        RecipeTab.Notes -> uiText(StringKey.RecipeTabNotes)
        RecipeTab.Nutrition -> uiText(StringKey.RecipeTabNutrition)
    }
