package dev.juanrincon.opensimmer.offline.domain

import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.reminders.domain.ReminderPlanner
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Which recipes a sync keeps. Pure, so each mode's rules are easy to test. */
object OfflineTargets {

    /** This week and next: from the start of the week holding [today] through 13 days later. */
    fun planWindow(today: LocalDate, firstDay: DayOfWeek): ClosedRange<LocalDate> {
        val start = ReminderPlanner.nextWeekStart(today, firstDay).minus(7, DateTimeUnit.DAY)
        return start..start.plus(13, DateTimeUnit.DAY)
    }

    /** Recipes planned in the window plus favorites, minus the ones removed by hand. */
    fun plannedAndFavorites(
        planned: List<MealPlanEntry>,
        favorites: Collection<String>,
        excluded: Collection<String>,
    ): Set<String> =
        (planned.mapNotNull { it.recipe?.id } + favorites).toSet() - excluded.toSet()

    /** Every recipe on the server, minus the ones removed by hand. */
    fun all(serverIds: Collection<String>, excluded: Collection<String>): Set<String> =
        serverIds.toSet() - excluded.toSet()
}
