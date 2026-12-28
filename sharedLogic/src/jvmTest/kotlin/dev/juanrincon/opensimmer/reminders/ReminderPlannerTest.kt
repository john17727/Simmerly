package dev.juanrincon.opensimmer.reminders

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.presentation.english
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.mealplan.domain.PlannedRecipe
import dev.juanrincon.opensimmer.reminders.domain.ReminderKind
import dev.juanrincon.opensimmer.reminders.domain.ReminderPlanner
import dev.juanrincon.opensimmer.reminders.domain.totalMinutes
import dev.juanrincon.opensimmer.settings.domain.CookReminder
import dev.juanrincon.opensimmer.settings.domain.MealReminder
import dev.juanrincon.opensimmer.settings.domain.PlanReminder
import dev.juanrincon.opensimmer.settings.domain.ReminderSettings
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.time.Instant

class ReminderPlannerTest {

    private val zone = TimeZone.UTC

    /** Thursday 2026-12-10. */
    private val today = LocalDate(2026, 12, 10)

    private fun at(hour: Int, minute: Int = 0, date: LocalDate = today) =
        LocalDateTime(date, LocalTime(hour, minute)).toInstant(zone)

    private fun entry(
        id: Int,
        name: String,
        totalTime: String? = null,
        date: LocalDate = today,
        type: MealType = MealType.Dinner,
        servings: Double = 4.0,
        endDate: LocalDate? = null,
    ) = MealPlanEntry(
        id = id, groupId = "g", userId = "u", date = date, endDate = endDate, type = type,
        title = "", text = "",
        recipe = PlannedRecipe("r$id", name, servings, "https://mealie/r$id.webp", totalTime),
        recipeScale = 1.0,
    )

    @Test
    fun `total minutes adds every part and takes a range's top`() {
        assertThat(totalMinutes("1 hr 30 min")).isEqualTo(90)
        assertThat(totalMinutes("40 minutes")).isEqualTo(40)
        assertThat(totalMinutes("20-25 min")).isEqualTo(25)
        assertThat(totalMinutes("overnight")).isNull()
        assertThat(totalMinutes(null)).isNull()
    }

    @Test
    fun `daily reminder rolls to tomorrow once today's time has passed`() {
        assertThat(ReminderPlanner.nextDaily(at(15), zone, LocalTime(16, 0))).isEqualTo(at(16))
        assertThat(ReminderPlanner.nextDaily(at(16), zone, LocalTime(16, 0)))
            .isEqualTo(at(16, date = LocalDate(2026, 12, 11)))
    }

    @Test
    fun `weekly reminder lands on the chosen day`() {
        // Thursday -> the coming Sunday.
        assertThat(ReminderPlanner.nextWeekly(at(9), zone, DayOfWeek.SUNDAY, LocalTime(10, 0)))
            .isEqualTo(at(10, date = LocalDate(2026, 12, 13)))
        // Thursday 11:00 with a Thursday 10:00 reminder -> next Thursday.
        assertThat(ReminderPlanner.nextWeekly(at(11), zone, DayOfWeek.THURSDAY, LocalTime(10, 0)))
            .isEqualTo(at(10, date = LocalDate(2026, 12, 17)))
    }

    @Test
    fun `cooking nudge works back from the longest dinner and skips recipes without a time`() {
        val entries = listOf(
            entry(1, "Caesar Salad", totalTime = "15 min"),
            entry(2, "Sheet Pan Chicken", totalTime = "40 min"),
            entry(3, "Bread", totalTime = null),
            entry(4, "Oatmeal", totalTime = "2 hours", type = MealType.Breakfast),
        )
        val plan = ReminderPlanner.cookFor(today, zone, LocalTime(18, 30), entries)!!
        assertThat(plan.recipeName).isEqualTo("Sheet Pan Chicken")
        assertThat(plan.fireAt).isEqualTo(at(17, 50))
    }

    @Test
    fun `cooking nudge already past today moves to the next day with a timed dinner`() {
        val entries = listOf(
            entry(1, "Tonight", totalTime = "40 min"),
            entry(2, "Tomorrow", totalTime = "1 hr", date = LocalDate(2026, 12, 11)),
        )
        val next = ReminderPlanner.nextCook(at(18), zone, CookReminder(true, LocalTime(18, 30)), entries)!!
        assertThat(next.recipeName).isEqualTo("Tomorrow")
        assertThat(next.fireAt).isEqualTo(at(17, 30, date = LocalDate(2026, 12, 11)))
    }

    @Test
    fun `no cooking nudge without a timed dinner`() {
        val entries = listOf(entry(1, "Bread"))
        assertThat(ReminderPlanner.nextCook(at(9), zone, CookReminder(true), entries)).isNull()
    }

    @Test
    fun `meal content names two recipes and counts the rest`() {
        val entries = listOf(
            entry(1, "Sheet Pan Chicken", totalTime = "40 min"),
            entry(2, "Roasted Carrots"),
            entry(3, "Caesar Salad"),
        )
        val content = ReminderPlanner.mealContent(today, MealReminder(enabled = true), entries)!!
        assertThat(content.title.english()).isEqualTo("Tonight: Sheet Pan Chicken and Roasted Carrots +1 more")
        assertThat(content.body.english()).isEqualTo("Ready in 40 min. Serves 4. Also planned: Caesar Salad.")
        assertThat(content.recipeId).isEqualTo("r1")
        assertThat(content.addToList).isTrue()
    }

    @Test
    fun `meal content for one breakfast`() {
        val entries = listOf(entry(1, "Pancakes", totalTime = "25 min", type = MealType.Breakfast))
        val content = ReminderPlanner.mealContent(
            today, MealReminder(enabled = true, meal = MealType.Breakfast), entries,
        )!!
        assertThat(content.title.english()).isEqualTo("This morning: Pancakes")
        assertThat(content.body.english()).isEqualTo("Ready in 25 min. Serves 4.")
    }

    @Test
    fun `empty day nudges only when asked to`() {
        val week = listOf(entry(1, "Any day soup", endDate = LocalDate(2026, 12, 13)))
        val nudge = ReminderPlanner.mealContent(today, MealReminder(enabled = true, nudgeWhenEmpty = true), week)
        assertThat(nudge).isNotNull()
        assertThat(nudge!!.title.english()).isEqualTo("Nothing planned for dinner yet")
        assertThat(nudge.addToList).isFalse()
        assertThat(ReminderPlanner.mealContent(today, MealReminder(enabled = true, nudgeWhenEmpty = false), week))
            .isNull()
    }

    @Test
    fun `plan content counts planned days in the household's next week`() {
        // Next week starts Monday 2026-12-14.
        val entries = listOf(
            entry(1, "A", date = LocalDate(2026, 12, 14)),
            entry(2, "B", date = LocalDate(2026, 12, 14)),
            entry(3, "C", date = LocalDate(2026, 12, 16)),
            entry(4, "Not next week", date = LocalDate(2026, 12, 12)),
        )
        val content = ReminderPlanner.planContent(today, DayOfWeek.MONDAY, entries)
        assertThat(content.date).isEqualTo(LocalDate(2026, 12, 14))
        assertThat(content.body.english()).isEqualTo("2 of 7 days planned so far.")
    }

    @Test
    fun `schedule leaves off reminders empty`() {
        val schedule = ReminderPlanner.schedule(
            now = at(9), zone = zone,
            meal = MealReminder(enabled = false), cook = CookReminder(enabled = false),
            plan = PlanReminder(enabled = true, day = DayOfWeek.SUNDAY),
            entries = emptyList(),
        )
        assertThat(schedule.meal).isNull()
        assertThat(schedule.cook).isNull()
        assertThat(schedule.plan).isEqualTo(at(10, date = LocalDate(2026, 12, 13)))
    }

    @Test
    fun `upcoming words a week of meal reminders and skips quiet days and today's past one`() {
        val tomorrow = LocalDate(2026, 12, 11)
        val entries = listOf(entry(1, "Sheet Pan Chicken", totalTime = "40 min", date = tomorrow))
        val upcoming = ReminderPlanner.upcoming(
            now = at(17), zone = zone,
            reminders = ReminderSettings(meal = MealReminder(enabled = true, nudgeWhenEmpty = false)),
            entries = entries, firstDay = DayOfWeek.MONDAY, formatTime = { it.toString() },
        )
        // Today's 16:00 has passed and the other days have nothing planned.
        assertThat(upcoming.map { it.id }).containsExactly(ReminderPlanner.idFor(ReminderKind.Meal, tomorrow))
        assertThat(upcoming.single().at).isEqualTo(at(16, date = tomorrow))
        assertThat(upcoming.single().content.title.english()).isEqualTo("Tonight: Sheet Pan Chicken")

        val nudging = ReminderPlanner.upcoming(
            now = at(9), zone = zone,
            reminders = ReminderSettings(meal = MealReminder(enabled = true, nudgeWhenEmpty = true)),
            entries = emptyList(), firstDay = DayOfWeek.MONDAY, formatTime = { it.toString() },
        )
        assertThat(nudging.size).isEqualTo(8)
    }

    @Test
    fun `upcoming words cooking nudges and the next plan reminder in time order`() {
        val entries = listOf(entry(1, "Sheet Pan Chicken", totalTime = "40 min"))
        val upcoming = ReminderPlanner.upcoming(
            now = at(9), zone = zone,
            reminders = ReminderSettings(
                cook = CookReminder(enabled = true, readyBy = LocalTime(18, 30)),
                plan = PlanReminder(enabled = true, day = DayOfWeek.SUNDAY, time = LocalTime(10, 0)),
            ),
            entries = entries, firstDay = DayOfWeek.MONDAY, formatTime = { "6:30 PM" },
        )
        assertThat(upcoming.map { it.at }).containsExactly(at(17, 50), at(10, date = LocalDate(2026, 12, 13)))
        assertThat(upcoming[0].content.body.english())
            .isEqualTo("Sheet Pan Chicken takes 40 min. Start now to eat by 6:30 PM.")
        assertThat(upcoming[1].content.title.english()).isEqualTo("Plan next week")
    }

    @Test
    fun `upcoming is empty with every reminder off`() {
        val upcoming = ReminderPlanner.upcoming(
            now = at(9), zone = zone, reminders = ReminderSettings(),
            entries = listOf(entry(1, "Soup", totalTime = "1 hr")),
            firstDay = DayOfWeek.MONDAY, formatTime = { it.toString() },
        )
        assertThat(upcoming).isEmpty()
    }

    @Test
    fun `a time skipped by the clocks going forward fires an hour later on the clock`() {
        val newYork = TimeZoneContext.System.get("America/New_York")
        // 2027-03-14: 02:00 EST jumps to 03:00 EDT, so 02:30 doesn't exist and becomes 03:30 EDT.
        val now = Instant.parse("2027-03-14T05:00:00Z")
        assertThat(ReminderPlanner.nextDaily(now, newYork, LocalTime(2, 30)))
            .isEqualTo(Instant.parse("2027-03-14T07:30:00Z"))
    }
}
