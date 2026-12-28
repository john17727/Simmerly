package dev.juanrincon.opensimmer.settings

import assertk.assertThat
import assertk.assertions.isEqualTo
import dev.juanrincon.opensimmer.settings.domain.AppTab
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.LastScreen
import dev.juanrincon.opensimmer.settings.domain.LaunchMemory
import dev.juanrincon.opensimmer.settings.domain.MealPlanStart
import dev.juanrincon.opensimmer.settings.domain.ResolveStartDestination
import dev.juanrincon.opensimmer.settings.domain.ShoppingStart
import dev.juanrincon.opensimmer.settings.domain.StartChecks
import dev.juanrincon.opensimmer.settings.domain.StartDestination
import dev.juanrincon.opensimmer.settings.domain.StartScreen
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class ResolveStartDestinationTest {

    private val zone = TimeZone.UTC
    private val today = LocalDate(2026, 12, 7)

    private fun at(hour: Int): Instant = LocalDateTime(2026, 12, 7, hour, 0).toInstant(zone)

    private fun resolve(
        settings: DeviceSettings,
        last: LastScreen = LastScreen(null, null, null, null, null),
        checks: FakeChecks = FakeChecks(),
        now: Instant = at(12),
    ) = ResolveStartDestination(
        settings = FakeSettingsRepository(settings),
        memory = FakeMemory(last),
        checks = checks,
        clock = object : Clock { override fun now() = now },
        zone = zone,
    )

    private fun lastSeen(
        tab: AppTab,
        ago: Duration = 1.hours,
        recipe: String? = null,
        list: String? = null,
    ) = LastScreen(tab, recipe, list, list, at(12) - ago)

    @Test
    fun `recipes is the default`() = runTest {
        assertThat(resolve(DeviceSettings())()).isEqualTo(StartDestination.Recipes)
    }

    @Test
    fun `meal plan today opens today`() = runTest {
        val settings = DeviceSettings(startScreen = StartScreen.MealPlan)
        assertThat(resolve(settings, now = at(21))()).isEqualTo(StartDestination.MealPlan(today))
    }

    @Test
    fun `next planned meal opens the first planned day from today`() = runTest {
        val settings = DeviceSettings(startScreen = StartScreen.MealPlan, mealPlanStart = MealPlanStart.NextPlannedMeal)
        val checks = FakeChecks(planned = listOf(LocalDate(2026, 12, 9)))
        assertThat(resolve(settings, checks = checks)()).isEqualTo(StartDestination.MealPlan(LocalDate(2026, 12, 9)))
    }

    @Test
    fun `next planned meal skips today after 8 PM`() = runTest {
        val settings = DeviceSettings(startScreen = StartScreen.MealPlan, mealPlanStart = MealPlanStart.NextPlannedMeal)
        val checks = FakeChecks(planned = listOf(today, LocalDate(2026, 12, 10)))
        assertThat(resolve(settings, checks = checks, now = at(19))()).isEqualTo(StartDestination.MealPlan(today))
        assertThat(resolve(settings, checks = checks, now = at(20))())
            .isEqualTo(StartDestination.MealPlan(LocalDate(2026, 12, 10)))
    }

    @Test
    fun `next planned meal with nothing planned opens the day it searched from`() = runTest {
        val settings = DeviceSettings(startScreen = StartScreen.MealPlan, mealPlanStart = MealPlanStart.NextPlannedMeal)
        assertThat(resolve(settings, now = at(22))()).isEqualTo(StartDestination.MealPlan(LocalDate(2026, 12, 8)))
    }

    @Test
    fun `most recent list opens it while it still exists`() = runTest {
        val settings = DeviceSettings(startScreen = StartScreen.ShoppingList)
        val last = LastScreen(AppTab.Recipes, null, null, "brunch", at(0))
        assertThat(resolve(settings, last, FakeChecks(lists = setOf("brunch")))())
            .isEqualTo(StartDestination.ShoppingList("brunch"))
        assertThat(resolve(settings, last, FakeChecks())()).isEqualTo(StartDestination.ShoppingLists)
    }

    @Test
    fun `all lists ignores the recent list`() = runTest {
        val settings = DeviceSettings(startScreen = StartScreen.ShoppingList, shoppingStart = ShoppingStart.AllLists)
        val last = LastScreen(AppTab.ShoppingList, null, "brunch", "brunch", at(11))
        assertThat(resolve(settings, last, FakeChecks(lists = setOf("brunch")))())
            .isEqualTo(StartDestination.ShoppingLists)
    }

    @Test
    fun `where I left off reopens the recipe`() = runTest {
        val settings = DeviceSettings(startScreen = StartScreen.LastScreen)
        val last = lastSeen(AppTab.Recipes, recipe = "soup")
        assertThat(resolve(settings, last, FakeChecks(recipes = setOf("soup")))())
            .isEqualTo(StartDestination.Recipe("soup"))
        // A recipe that's gone from the cache falls back to the list.
        assertThat(resolve(settings, last)()).isEqualTo(StartDestination.Recipes)
    }

    @Test
    fun `where I left off reopens the open list or the profile`() = runTest {
        val settings = DeviceSettings(startScreen = StartScreen.LastScreen)
        assertThat(resolve(settings, lastSeen(AppTab.ShoppingList, list = "brunch"), FakeChecks(lists = setOf("brunch")))())
            .isEqualTo(StartDestination.ShoppingList("brunch"))
        assertThat(resolve(settings, lastSeen(AppTab.Profile))()).isEqualTo(StartDestination.Profile)
    }

    @Test
    fun `where I left off opens the meal plan after more than a day`() = runTest {
        val settings = DeviceSettings(startScreen = StartScreen.LastScreen)
        val stale = lastSeen(AppTab.Recipes, ago = 25.hours, recipe = "soup")
        assertThat(resolve(settings, stale, FakeChecks(recipes = setOf("soup")))())
            .isEqualTo(StartDestination.MealPlan(today))
        val fresh = lastSeen(AppTab.Recipes, ago = 23.hours, recipe = "soup")
        assertThat(resolve(settings, fresh, FakeChecks(recipes = setOf("soup")))())
            .isEqualTo(StartDestination.Recipe("soup"))
    }

    @Test
    fun `where I left off with nothing remembered opens the meal plan`() = runTest {
        val settings = DeviceSettings(startScreen = StartScreen.LastScreen)
        assertThat(resolve(settings)()).isEqualTo(StartDestination.MealPlan(today))
    }
}

private class FakeChecks(
    val recipes: Set<String> = emptySet(),
    val lists: Set<String> = emptySet(),
    val planned: List<LocalDate> = emptyList(),
) : StartChecks {
    override suspend fun recipeExists(id: String) = id in recipes
    override suspend fun listExists(id: String) = id in lists
    override suspend fun firstPlannedDay(from: LocalDate, until: LocalDate) =
        planned.sorted().firstOrNull { it in from..until }
}

private class FakeMemory(var last: LastScreen) : LaunchMemory {
    override suspend fun get() = last
    override suspend fun setTab(tab: AppTab) { last = last.copy(tab = tab) }
    override suspend fun setOpenRecipe(recipeId: String?) { last = last.copy(recipeId = recipeId) }
    override suspend fun setOpenList(listId: String?) {
        last = last.copy(openListId = listId, recentListId = listId ?: last.recentListId)
    }
    override suspend fun touch() = Unit
}
