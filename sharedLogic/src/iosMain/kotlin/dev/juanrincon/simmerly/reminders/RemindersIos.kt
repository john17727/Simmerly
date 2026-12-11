package dev.juanrincon.simmerly.reminders

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime

/** Small conversions the SwiftUI Reminders screen needs, kept on this side of the bridge. */
object RemindersIos {
    /** The week's seven days, starting on [firstDay]. */
    fun week(firstDay: DayOfWeek): List<DayOfWeek> = (0 until 7).map { DayOfWeek.entries[(firstDay.ordinal + it) % 7] }

    fun time(hour: Int, minute: Int): LocalTime = LocalTime(hour, minute)

    /** "Sunday": English, like the rest of the app's wording. */
    fun dayName(day: DayOfWeek): String = day.name.lowercase().replaceFirstChar { it.uppercase() }
}
