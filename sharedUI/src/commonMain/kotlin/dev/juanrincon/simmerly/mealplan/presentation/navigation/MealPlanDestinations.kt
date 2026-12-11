package dev.juanrincon.simmerly.mealplan.presentation.navigation

import androidx.navigation3.runtime.NavKey
import dev.juanrincon.simmerly.mealplan.presentation.orbit.CartScope
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
sealed interface MealPlanDestinations : NavKey {
    /** The plan, opened on [date] (today when null), e.g. from "View plan" or a reminder. */
    @Serializable
    data class Plan(val date: LocalDate? = null) : MealPlanDestinations

    /**
     * "Add to shopping list" for [date]'s day or week, or just [entryId] when set (a card's menu).
     * A sheet on a phone and a dialog on wider windows.
     */
    @Serializable
    data class Cart(
        val date: LocalDate,
        val scope: CartScope = CartScope.Day,
        val entryId: Int? = null,
    ) : MealPlanDestinations
}

/** The Meal plan back stack showing [date], with that day's "Add to shopping list" open if [openCart]. */
fun mealPlanStack(date: LocalDate, openCart: Boolean = false): List<NavKey> = buildList {
    add(MealPlanDestinations.Plan(date))
    if (openCart) add(MealPlanDestinations.Cart(date))
}
