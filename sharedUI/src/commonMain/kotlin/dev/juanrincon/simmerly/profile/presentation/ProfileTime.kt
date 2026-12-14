package dev.juanrincon.simmerly.profile.presentation

import androidx.compose.runtime.Composable
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.profile_date_at
import simmerly.shared.generated.resources.profile_today_at
import kotlin.time.Clock
import kotlin.time.Instant

/** "9:41 AM". */
fun formatSyncTime(instant: Instant): String {
    val time = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val hour12 = (time.hour % 12).let { if (it == 0) 12 else it }
    val minute = time.minute.toString().padStart(2, '0')
    return "$hour12:$minute ${if (time.hour < 12) "AM" else "PM"}"
}

/** "today at 9:41 AM", or "Nov 28 at 9:41 AM" for an older sync. */
@Composable
fun formatSyncMoment(instant: Instant): String {
    val zone = TimeZone.currentSystemDefault()
    val date = instant.toLocalDateTime(zone)
    val today = Clock.System.now().toLocalDateTime(zone)
    val clock = formatSyncTime(instant)
    return if (date.date == today.date) {
        stringResource(Res.string.profile_today_at, clock)
    } else {
        val month = date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
        stringResource(Res.string.profile_date_at, "$month ${date.day}", clock)
    }
}

/** "Oct 3, 2026". */
fun formatShortDate(instant: Instant): String {
    val date = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val month = date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
    return "$month ${date.day}, ${date.year}"
}

/** "Monday". */
internal fun DayOfWeek.fullName(): String = name.lowercase().replaceFirstChar { it.uppercase() }
