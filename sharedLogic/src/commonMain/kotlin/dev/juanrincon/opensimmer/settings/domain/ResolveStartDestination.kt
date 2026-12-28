package dev.juanrincon.opensimmer.settings.domain

import kotlinx.coroutines.flow.first
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/** Works out where the app opens, from the Start screen setting and what was open last. */
class ResolveStartDestination(
    private val settings: SettingsRepository,
    private val memory: LaunchMemory,
    private val checks: StartChecks,
    private val clock: Clock = Clock.System,
    private val zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
) {
    suspend operator fun invoke(): StartDestination {
        val prefs = settings.observe().first()
        return when (prefs.startScreen) {
            StartScreen.Recipes -> StartDestination.Recipes
            StartScreen.MealPlan -> mealPlan(prefs.mealPlanStart)
            StartScreen.ShoppingList -> shopping(prefs.shoppingStart)
            StartScreen.LastScreen -> lastScreen()
        }
    }

    private suspend fun mealPlan(start: MealPlanStart): StartDestination.MealPlan {
        val now = clock.now().toLocalDateTime(zone)
        val today = now.date
        return when (start) {
            MealPlanStart.Today -> StartDestination.MealPlan(today)
            MealPlanStart.NextPlannedMeal -> {
                // In the evening tonight's meals are done; look from tomorrow.
                val from = if (now.hour >= EVENING_HOUR) today.plus(DatePeriod(days = 1)) else today
                val day = checks.firstPlannedDay(from, from.plus(DatePeriod(days = LOOKAHEAD_DAYS))) ?: from
                StartDestination.MealPlan(day)
            }
        }
    }

    private suspend fun shopping(start: ShoppingStart): StartDestination = when (start) {
        ShoppingStart.AllLists -> StartDestination.ShoppingLists
        ShoppingStart.RecentList -> memory.get().recentListId
            ?.takeIf { checks.listExists(it) }
            ?.let { StartDestination.ShoppingList(it) }
            ?: StartDestination.ShoppingLists
    }

    private suspend fun lastScreen(): StartDestination {
        val last = memory.get()
        val at = last.at
        // After a day away the last screen is stale; the meal plan is the useful place to land.
        if (last.tab == null || at == null || clock.now() - at > 1.days) return mealPlan(MealPlanStart.Today)
        return when (last.tab) {
            AppTab.Recipes -> last.recipeId?.takeIf { checks.recipeExists(it) }
                ?.let { StartDestination.Recipe(it) } ?: StartDestination.Recipes
            AppTab.MealPlan -> mealPlan(MealPlanStart.Today)
            AppTab.ShoppingList -> last.openListId?.takeIf { checks.listExists(it) }
                ?.let { StartDestination.ShoppingList(it) } ?: StartDestination.ShoppingLists
            AppTab.Profile -> StartDestination.Profile
        }
    }

    companion object {
        /** From 8 PM, "next planned meal" starts looking from tomorrow. */
        const val EVENING_HOUR = 20

        /** How far ahead "next planned meal" looks before settling on the first day. */
        const val LOOKAHEAD_DAYS = 14
    }
}
