package dev.juanrincon.opensimmer.core.presentation

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.currentLocale
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeZoneForSecondsFromGMT

// The current locale is already the app's language with the device's region.
internal actual fun datePattern(skeleton: String): String =
    NSDateFormatter.dateFormatFromTemplate(skeleton, options = 0u, locale = NSLocale.currentLocale) ?: skeleton

internal actual fun formatDateTime(at: LocalDateTime, pattern: String): String {
    val seconds = at.toInstant(TimeZone.UTC).epochSeconds
    return NSDateFormatter().apply {
        timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0)
        dateFormat = pattern
    }.stringFromDate(NSDate.dateWithTimeIntervalSince1970(seconds.toDouble()))
}
