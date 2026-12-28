package dev.juanrincon.opensimmer.timeline.presentation

import dev.juanrincon.opensimmer.core.presentation.monthDayLabel
import dev.juanrincon.opensimmer.core.presentation.monthDayYearLabel
import dev.juanrincon.opensimmer.core.presentation.shortDayYearLabel
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** "Sun, Nov 22, 2026", as drawn in the designs. */
fun formatTimelineDate(instant: Instant, zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String =
    instant.toLocalDateTime(zone).date.shortDayYearLabel()

/** "Nov 21" for the desktop timeline's date column. */
fun formatMonthDay(instant: Instant, zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String =
    instant.toLocalDateTime(zone).date.monthDayLabel()

/** "Nov 22, 2026" for the "Last made" card. */
fun formatShortDate(instant: Instant, zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String =
    instant.toLocalDateTime(zone).date.monthDayYearLabel()
