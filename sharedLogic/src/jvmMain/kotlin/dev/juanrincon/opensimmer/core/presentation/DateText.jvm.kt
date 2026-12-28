package dev.juanrincon.opensimmer.core.presentation

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toJavaLocalDateTime
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

/** Java picks the order but not the widths: "MMMMEEEEd" comes back as "E, MMM d". */
internal actual fun datePattern(skeleton: String): String =
    DateTimeFormatterBuilder.getLocalizedDateTimePattern(skeleton, IsoChronology.INSTANCE, appLocale())
        .withWidthOf('E', skeleton)
        .withWidthOf('M', skeleton)
        // The app's font has no narrow no-break space, which newer CLDR data puts before AM and PM.
        .replace('\u202F', ' ')

private fun String.withWidthOf(field: Char, skeleton: String): String {
    val wanted = skeleton.filter { it == field }
    return if (wanted.length < 3) this else replace(Regex("$field+"), wanted)
}

internal actual fun formatDateTime(at: LocalDateTime, pattern: String): String =
    DateTimeFormatter.ofPattern(pattern, appLocale()).format(at.toJavaLocalDateTime())

/** The app's language with the device's region, which is also what iOS formats dates with. */
private fun appLocale(): Locale = Locale.getDefault().let { device ->
    Locale(device.language.takeIf { it in APP_LANGUAGES } ?: APP_LANGUAGES.first(), device.country)
}
