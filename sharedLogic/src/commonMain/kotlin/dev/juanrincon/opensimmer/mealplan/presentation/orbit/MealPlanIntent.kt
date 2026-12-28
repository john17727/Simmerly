package dev.juanrincon.opensimmer.mealplan.presentation.orbit

import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import kotlinx.datetime.LocalDate

sealed interface MealPlanIntent {
    data class SelectDate(val date: LocalDate) : MealPlanIntent
    data object GoToToday : MealPlanIntent

    /** [weeks] is -1 or +1; keeps the same weekday. */
    data class StepWeeks(val weeks: Int) : MealPlanIntent
    data object Refresh : MealPlanIntent

    /** Servings stepper: [delta] servings (usually +/-1). */
    data class ChangeServings(val entryId: Int, val delta: Int) : MealPlanIntent

    /** "Cook today": moves an any-day entry onto the selected day. */
    data class CookOnSelectedDay(val entryId: Int) : MealPlanIntent

    /** A card dropped on another day or meal of the desktop board. */
    data class Move(val entryId: Int, val date: LocalDate, val type: MealType) : MealPlanIntent
    data class Remove(val entryId: Int) : MealPlanIntent

    /** Undo actions carry the entry as it was. */
    data class UndoRemove(val entry: MealPlanEntry) : MealPlanIntent
    data class UndoMove(val entry: MealPlanEntry) : MealPlanIntent
}
