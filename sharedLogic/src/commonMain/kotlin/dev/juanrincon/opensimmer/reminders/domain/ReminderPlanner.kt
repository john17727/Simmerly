package dev.juanrincon.opensimmer.reminders.domain

import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.joined
import dev.juanrincon.opensimmer.core.presentation.joinedWords
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.recipes.domain.parseDurations
import dev.juanrincon.opensimmer.settings.domain.CookReminder
import dev.juanrincon.opensimmer.settings.domain.MealReminder
import dev.juanrincon.opensimmer.settings.domain.PlanReminder
import dev.juanrincon.opensimmer.settings.domain.ReminderSettings
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class ReminderKind { Meal, Cook, Plan }

/** What a reminder notification says and where its taps go. */
data class ReminderContent(
    val kind: ReminderKind,
    val title: UiText,
    val body: UiText,
    /** The day it's about: tapping opens the meal plan here, "Add to list" opens this day's cart. */
    val date: LocalDate,
    /** "View recipe" target; null hides the action. */
    val recipeId: String? = null,
    val imageUrl: String? = null,
    /** Whether "Add to list" is offered (only when the day has recipes). */
    val addToList: Boolean = false,
)

/** When each reminder fires next; null = not scheduled. */
data class ReminderSchedule(
    val meal: Instant? = null,
    val cook: Instant? = null,
    val plan: Instant? = null,
) {
    val isEmpty: Boolean get() = meal == null && cook == null && plan == null
}

/** The cooking nudge for one day: start [recipeName] at [fireAt], [minutes] before ready-by. */
data class CookPlan(
    val date: LocalDate,
    val fireAt: Instant,
    val recipeId: String,
    val recipeName: String,
    val imageUrl: String,
    val minutes: Int,
)

/** How far ahead the cooking reminder looks for a planned dinner with a total time. */
const val REMINDER_HORIZON_DAYS = 8

/**
 * Pure scheduling and wording for reminders. The text is a [UiText]; whoever posts the notification
 * resolves it, in the background too.
 */
object ReminderPlanner {

    /** A time skipped by the clocks going forward lands after the gap; a repeated one is its first pass. */
    private fun LocalDateTime.instantIn(zone: TimeZone): Instant =
        toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE)

    /** The first [time] strictly after [now]: today's if it hasn't passed, else tomorrow's. */
    fun nextDaily(now: Instant, zone: TimeZone, time: LocalTime): Instant {
        val today = now.toLocalDateTime(zone).date
        val todays = today.atTime(time).instantIn(zone)
        return if (todays > now) todays else today.plus(1, DateTimeUnit.DAY).atTime(time).instantIn(zone)
    }

    /** The first [day] at [time] strictly after [now]. */
    fun nextWeekly(now: Instant, zone: TimeZone, day: DayOfWeek, time: LocalTime): Instant {
        val today = now.toLocalDateTime(zone).date
        val ahead = (day.ordinal - today.dayOfWeek.ordinal + 7) % 7
        val candidate = today.plus(ahead, DateTimeUnit.DAY).atTime(time).instantIn(zone)
        return if (candidate > now) candidate else today.plus(ahead + 7, DateTimeUnit.DAY).atTime(time).instantIn(zone)
    }

    /**
     * The next cooking nudge strictly after [now], looking at today and the following days. Each
     * day works back from the longest total time among its dinner recipes; days without one skip.
     */
    fun nextCook(
        now: Instant,
        zone: TimeZone,
        reminder: CookReminder,
        entries: List<MealPlanEntry>,
    ): CookPlan? {
        val today = now.toLocalDateTime(zone).date
        return (0 until REMINDER_HORIZON_DAYS).firstNotNullOfOrNull { offset ->
            cookFor(today.plus(offset, DateTimeUnit.DAY), zone, reminder.readyBy, entries)
                ?.takeIf { it.fireAt > now }
        }
    }

    /** The cooking nudge for [date], whether or not it has passed. */
    fun cookFor(date: LocalDate, zone: TimeZone, readyBy: LocalTime, entries: List<MealPlanEntry>): CookPlan? {
        val longest = mealsOn(date, MealType.Dinner, entries)
            .mapNotNull { entry ->
                val recipe = entry.recipe ?: return@mapNotNull null
                totalMinutes(recipe.totalTime)?.let { recipe to it }
            }
            .maxByOrNull { it.second } ?: return null
        val [recipe, minutes] = longest
        return CookPlan(
            date = date,
            fireAt = date.atTime(readyBy).instantIn(zone) - minutes.minutes,
            recipeId = recipe.id,
            recipeName = recipe.name,
            imageUrl = recipe.image,
            minutes = minutes,
        )
    }

    /** All three, from the settings and the plan saved on this device. */
    fun schedule(
        now: Instant,
        zone: TimeZone,
        meal: MealReminder,
        cook: CookReminder,
        plan: PlanReminder,
        entries: List<MealPlanEntry>,
    ) = ReminderSchedule(
        meal = if (meal.enabled) nextDaily(now, zone, meal.time) else null,
        cook = if (cook.enabled) nextCook(now, zone, cook, entries)?.fireAt else null,
        plan = if (plan.enabled) nextWeekly(now, zone, plan.day, plan.time) else null,
    )

    /**
     * Every notification due after [now] through the horizon, worded from [entries] as they stand,
     * for platforms that schedule them ahead ([ReminderAlarms.wordsAhead]): each day's meal
     * reminder (quiet empty days left out), each timed dinner's cooking nudge, and the next "Plan
     * next week". Only the next weekly one, since the plan it counts isn't saved further out.
     */
    fun upcoming(
        now: Instant,
        zone: TimeZone,
        reminders: ReminderSettings,
        entries: List<MealPlanEntry>,
        firstDay: DayOfWeek,
        formatTime: (LocalTime) -> String,
    ): List<WordedReminder> {
        val today = now.toLocalDateTime(zone).date
        val days = (0 until REMINDER_HORIZON_DAYS).map { today.plus(it, DateTimeUnit.DAY) }
        val meal = reminders.meal.takeIf { it.enabled }?.let { reminder ->
            days.mapNotNull { day ->
                val at = day.atTime(reminder.time).instantIn(zone)
                if (at <= now) return@mapNotNull null
                mealContent(day, reminder, entries)?.let { WordedReminder(idFor(ReminderKind.Meal, day), at, it) }
            }
        }.orEmpty()
        val cook = reminders.cook.takeIf { it.enabled }?.let { reminder ->
            days.mapNotNull { day ->
                cookFor(day, zone, reminder.readyBy, entries)
                    ?.takeIf { it.fireAt > now }
                    ?.let { WordedReminder(idFor(ReminderKind.Cook, day), it.fireAt, cookContent(it, formatTime(reminder.readyBy))) }
            }
        }.orEmpty()
        val plan = reminders.plan.takeIf { it.enabled }?.let { reminder ->
            val at = nextWeekly(now, zone, reminder.day, reminder.time)
            val day = at.toLocalDateTime(zone).date
            WordedReminder(idFor(ReminderKind.Plan, day), at, planContent(day, firstDay, entries))
        }
        return (meal + cook + listOfNotNull(plan)).sortedBy { it.at }
    }

    /** `reminder.meal.2026-12-10`: one per kind and day, so scheduling again replaces it. */
    fun idFor(kind: ReminderKind, date: LocalDate): String = "$ID_PREFIX${kind.name.lowercase()}.$date"

    const val ID_PREFIX = "reminder."

    /**
     * "What's for dinner" for [date]. Null when nothing's planned and [MealReminder.nudgeWhenEmpty]
     * is off: those days stay quiet.
     */
    fun mealContent(date: LocalDate, reminder: MealReminder, entries: List<MealPlanEntry>): ReminderContent? {
        val meals = mealsOn(date, reminder.meal, entries)
        if (meals.isEmpty()) {
            if (!reminder.nudgeWhenEmpty) return null
            return ReminderContent(
                kind = ReminderKind.Meal,
                title = uiText(reminder.meal.pick(StringKey.ReminderEmptyBreakfastTitle, StringKey.ReminderEmptyLunchTitle, StringKey.ReminderEmptyDinnerTitle)),
                body = uiText(reminder.meal.pick(StringKey.ReminderEmptyBreakfastBody, StringKey.ReminderEmptyLunchBody, StringKey.ReminderEmptyDinnerBody)),
                date = date,
            )
        }
        val names = meals.map { it.displayName() }
        val shown = names.take(2).joinedWords(all = true)
        val title = uiText(
            reminder.meal.pick(StringKey.ReminderBreakfastTitle, StringKey.ReminderLunchTitle, StringKey.ReminderDinnerTitle),
            if (names.size > 2) uiText(StringKey.ReminderMoreMeals, shown, names.size - 2) else shown,
        )
        val first = meals.first()
        val details = buildList {
            first.recipe?.let { totalMinutes(it.totalTime) }?.let { add(uiText(StringKey.ReminderReadyIn, formatMinutes(it))) }
            first.servings?.let { add(uiText(StringKey.ReminderServes, formatServings(it))) }
            if (names.size > 2) add(uiText(StringKey.ReminderAlsoPlanned, names.drop(2).joinToString(", ")))
        }
        val body = when {
            details.isNotEmpty() -> details.joined(" ")
            first.text.isNotBlank() -> first.text.asUiText()
            else -> uiText(
                reminder.meal.pick(StringKey.ReminderPlannedBreakfast, StringKey.ReminderPlannedLunch, StringKey.ReminderPlannedDinner)
            )
        }
        return ReminderContent(
            kind = ReminderKind.Meal,
            title = title,
            body = body,
            date = date,
            recipeId = first.recipe?.id,
            imageUrl = first.recipe?.image?.takeIf { it.isNotBlank() },
            addToList = meals.any { it.recipe != null },
        )
    }

    fun cookContent(plan: CookPlan, readyBy: String) = ReminderContent(
        kind = ReminderKind.Cook,
        title = uiText(StringKey.ReminderCookTitle),
        body = uiText(StringKey.ReminderCookBody, plan.recipeName, formatMinutes(plan.minutes), readyBy),
        date = plan.date,
        recipeId = plan.recipeId,
        imageUrl = plan.imageUrl.takeIf { it.isNotBlank() },
        addToList = false,
    )

    /**
     * "Plan next week" for the week starting on the household's [firstDay] after [today]; counts
     * the days already planned in it.
     */
    fun planContent(today: LocalDate, firstDay: DayOfWeek, entries: List<MealPlanEntry>): ReminderContent {
        val start = nextWeekStart(today, firstDay)
        val days = (0 until 7).map { start.plus(it, DateTimeUnit.DAY) }
        val planned = days.count { day -> entries.any { !it.isWholeWeek && it.date == day } }
        return ReminderContent(
            kind = ReminderKind.Plan,
            title = uiText(StringKey.ReminderPlanTitle),
            body = when (planned) {
                0 -> uiText(StringKey.ReminderPlanEmpty)
                7 -> uiText(StringKey.ReminderPlanFull)
                else -> uiText(StringKey.ReminderPlanSoFar, planned)
            },
            date = start,
        )
    }

    /** The first [firstDay] strictly after [today]. */
    fun nextWeekStart(today: LocalDate, firstDay: DayOfWeek): LocalDate {
        val ahead = (firstDay.ordinal - today.dayOfWeek.ordinal + 7) % 7
        return today.plus(if (ahead == 0) 7 else ahead, DateTimeUnit.DAY)
    }

    /** Single-day [type] entries on [date], in plan order. Week-long entries aren't meals. */
    fun mealsOn(date: LocalDate, type: MealType, entries: List<MealPlanEntry>): List<MealPlanEntry> =
        entries.filter { !it.isWholeWeek && it.date == date && it.type == type }

    /** The days the cooking caption and schedule need: today through the horizon. */
    fun horizon(today: LocalDate): ClosedRange<LocalDate> =
        today..today.plus(REMINDER_HORIZON_DAYS, DateTimeUnit.DAY)
}

/**
 * Minutes in a free-text total time: "1 hr 30 min" is 90. Every duration in the text is added up;
 * a range counts its upper bound. Null when nothing parses.
 */
fun totalMinutes(text: String?): Int? {
    if (text.isNullOrBlank()) return null
    val parts = parseDurations(text)
    if (parts.isEmpty()) return null
    val minutes = parts.sumOf { (it.upperBound ?: it.duration).inWholeMinutes }
    return minutes.toInt().takeIf { it > 0 }
}

fun formatMinutes(minutes: Int): UiText {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> uiText(StringKey.DurationMinutes, m)
        m == 0 -> uiText(StringKey.DurationHours, h)
        else -> uiText(StringKey.DurationHoursMinutes, h, m)
    }
}

private fun formatServings(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else ((value * 10).toLong() / 10.0).toString()

private fun MealPlanEntry.displayName(): String = recipe?.name?.takeIf { it.isNotBlank() } ?: title

private fun MealType.pick(breakfast: StringKey, lunch: StringKey, dinner: StringKey): StringKey = when (this) {
    MealType.Breakfast -> breakfast
    MealType.Lunch -> lunch
    else -> dinner
}
