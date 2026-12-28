package dev.juanrincon.opensimmer.mealplan.presentation

import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.CartScope
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanAddArgs
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanCartArgs
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

/**
 * Swift-side bridge for the meal plan's kotlinx-datetime values, which Kotlin/Native exports as
 * opaque classes. Dates cross the boundary as days since 1970-01-01 (UTC), which Swift turns into
 * a `Date` for native, localized formatting.
 */
@Suppress("unused") // Used from Swift
object MealPlanIos {
    fun date(epochDay: Int): LocalDate = LocalDate.fromEpochDays(epochDay)

    fun epochDay(date: LocalDate): Int = date.toEpochDays().toInt()

    /** 1 = Monday ... 7 = Sunday. */
    fun isoDay(day: DayOfWeek): Int = day.isoDayNumber

    fun addArgs(epochDay: Int, type: MealType, entryId: Int?, recipeId: String?): MealPlanAddArgs =
        MealPlanAddArgs(date(epochDay), type, entryId, recipeId)

    fun cartArgs(epochDay: Int, scope: CartScope, entryId: Int?): MealPlanCartArgs =
        MealPlanCartArgs(date(epochDay), scope, entryId)
}
