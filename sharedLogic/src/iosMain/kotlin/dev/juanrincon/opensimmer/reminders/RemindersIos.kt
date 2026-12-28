package dev.juanrincon.opensimmer.reminders

import dev.juanrincon.opensimmer.core.presentation.displayName
import dev.juanrincon.opensimmer.core.presentation.narrowName
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime

/** Small conversions the SwiftUI Reminders screen needs, kept on this side of the bridge. */
@Suppress("unused") // Used from Swift
object RemindersIos {
    /** The week's seven days, starting on [firstDay]. */
    fun week(firstDay: DayOfWeek): List<DayOfWeek> = (0 until 7).map { DayOfWeek.entries[(firstDay.ordinal + it) % 7] }

    fun time(hour: Int, minute: Int): LocalTime = LocalTime(hour, minute)

    /** "Sunday" */
    fun dayName(day: DayOfWeek): String = day.displayName()

    /** "S" */
    fun dayLetter(day: DayOfWeek): String = day.narrowName()
}
