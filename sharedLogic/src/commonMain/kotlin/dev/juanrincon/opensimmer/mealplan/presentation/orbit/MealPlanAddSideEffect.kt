package dev.juanrincon.opensimmer.mealplan.presentation.orbit

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry

sealed interface MealPlanAddSideEffect {
    data class ShowMessage(val message: UiText) : MealPlanAddSideEffect

    /** Saved: close the screen; callers show "View plan" when opened from a recipe. */
    data class Saved(val entry: MealPlanEntry, val wasEdit: Boolean) : MealPlanAddSideEffect
}
