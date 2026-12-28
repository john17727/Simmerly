package dev.juanrincon.opensimmer.core.presentation

import android.text.format.DateFormat
import kotlinx.datetime.LocalDateTime
import java.text.SimpleDateFormat
import java.util.GregorianCalendar
import java.util.Locale

internal actual fun datePattern(skeleton: String): String =
    DateFormat.getBestDateTimePattern(appLocale(), skeleton)

// java.time needs API 26. The calendar only carries the fields, so its time zone doesn't matter.
internal actual fun formatDateTime(at: LocalDateTime, pattern: String): String {
    val calendar = GregorianCalendar(at.year, at.month.ordinal, at.day, at.hour, at.minute)
    return SimpleDateFormat(pattern, appLocale()).format(calendar.time)
}

/** The app's language with the device's region, which is also what iOS formats dates with. */
private fun appLocale(): Locale = Locale.getDefault().let { device ->
    Locale(device.language.takeIf { it in APP_LANGUAGES } ?: APP_LANGUAGES.first(), device.country)
}
