package dev.juanrincon.opensimmer.core.presentation

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus

/*
 * Dates and times the way the device's region writes them. The examples are for the US; the UK gets
 * "Thu, 26 Nov". They are in the language the app is shown in, so they match the text around them.
 */

/** The languages the app is translated to. Dates in any other would stand out in English text. */
internal val APP_LANGUAGES = setOf("en")

/** "Thursday" */
fun DayOfWeek.displayName(): String = weekday("cccc")

/** "Thu" */
fun DayOfWeek.shortName(): String = weekday("ccc")

/** "T", for the top of a calendar. */
fun DayOfWeek.narrowName(): String = weekday("ccccc")

/** "Nov 26" */
fun LocalDate.monthDayLabel(): String = label("MMMd")

/** "November 26" */
fun LocalDate.longMonthDayLabel(): String = label("MMMMd")

/** "Nov 26, 2026" */
fun LocalDate.monthDayYearLabel(): String = label("yMMMd")

/** "November 2026" */
fun LocalDate.monthYearLabel(): String = label("yMMMM")

/** "Thu, Nov 26" */
fun LocalDate.shortDayLabel(): String = label("MMMEd")

/** "Thu, Nov 26, 2026" */
fun LocalDate.shortDayYearLabel(): String = label("yMMMEd")

/** "Thursday, Nov 26" */
fun LocalDate.dayTitle(): String = label("MMMEEEEd")

/** "Thursday, November 26" */
fun LocalDate.longDayLabel(): String = label("MMMMEEEEd")

/** "Thursday, November 26, 2026" */
fun LocalDate.longDayYearLabel(): String = label("yMMMMEEEEd")

/** "6:30 PM" or "18:30". Null for [is24Hour] follows the region. */
fun LocalTime.clockLabel(is24Hour: Boolean? = null): String {
    val skeleton = when (is24Hour) {
        null -> "jm"
        true -> "Hm"
        false -> "hm"
    }
    return formatDateTime(LocalDateTime(ANY_MONDAY, this), datePattern(skeleton))
}

/** "Nov 23 – 29", or "Nov 30 – Dec 6" across months. */
fun weekRangeLabel(start: LocalDate, end: LocalDate): String =
    rangeLabel(start, end, start.monthDayLabel(), end.monthDayLabel())

/** "Nov 23 – 29, 2026", or "Nov 30 – Dec 6, 2026" across months. */
fun weekRangeYearLabel(start: LocalDate, end: LocalDate): String =
    if (start.month == end.month) rangeLabel(start, end, start.monthDayYearLabel(), end.monthDayYearLabel())
    else "${start.monthDayLabel()} – ${end.monthDayYearLabel()}"

/** Joins two dates, writing what they share once: "Nov 23 – 29" or "23 – 29 Nov". */
private fun rangeLabel(start: LocalDate, end: LocalDate, from: String, to: String): String {
    if (start.month == end.month) {
        val [first, last] = "${start.day}" to "${end.day}"
        // The day is where swapping one number for the other turns the first date into the second.
        val at = from.indices.firstOrNull {
            from.startsWith(first, it) && from.replaceRange(it, it + first.length, last) == to
        }
        if (at != null) return from.replaceRange(at, at + first.length, "$first – $last")
    }
    return "$from – $to"
}

private val ANY_MONDAY = LocalDate(2024, 1, 1)
private val MIDNIGHT = LocalTime(0, 0)

private fun DayOfWeek.weekday(pattern: String): String =
    formatDateTime(LocalDateTime(ANY_MONDAY.plus(ordinal, DateTimeUnit.DAY), MIDNIGHT), pattern)

private fun LocalDate.label(skeleton: String): String =
    formatDateTime(LocalDateTime(this, MIDNIGHT), datePattern(skeleton))

/**
 * The region's own pattern for the fields in [skeleton], such as "MMM d" for "MMMd". The fields go
 * in the order y, M, E, d, then the hour (j for the region's own clock) and m.
 */
internal expect fun datePattern(skeleton: String): String

/** [at] written with a Unicode date [pattern]. */
internal expect fun formatDateTime(at: LocalDateTime, pattern: String): String
