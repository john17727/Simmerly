package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.runtime.Composable
import dev.juanrincon.opensimmer.core.presentation.clockLabel
import dev.juanrincon.opensimmer.core.presentation.monthDayLabel
import dev.juanrincon.opensimmer.core.presentation.monthDayYearLabel
import dev.juanrincon.opensimmer.core.presentation.rememberIs24HourClock
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.profile_date_at
import opensimmer.shared.generated.resources.profile_today_at
import kotlin.time.Clock
import kotlin.time.Instant

/** "9:41 AM" or "09:41". */
@Composable
fun formatSyncTime(instant: Instant): String =
    instant.toLocalDateTime(TimeZoneContext.System.currentTimeZone()).time.clockLabel(rememberIs24HourClock())

/** "today at 9:41 AM", or "Nov 28 at 9:41 AM" for an older sync. */
@Composable
fun formatSyncMoment(instant: Instant): String {
    val zone = TimeZoneContext.System.currentTimeZone()
    val date = instant.toLocalDateTime(zone).date
    val clock = formatSyncTime(instant)
    return if (date == Clock.System.now().toLocalDateTime(zone).date) {
        stringResource(Res.string.profile_today_at, clock)
    } else {
        stringResource(Res.string.profile_date_at, date.monthDayLabel(), clock)
    }
}

/** "Oct 3, 2026". */
fun formatShortDate(instant: Instant): String =
    instant.toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date.monthDayYearLabel()
