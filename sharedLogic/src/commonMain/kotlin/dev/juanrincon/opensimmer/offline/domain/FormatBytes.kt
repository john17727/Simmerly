package dev.juanrincon.opensimmer.offline.domain

import kotlin.math.roundToLong

/** "40 KB", "2.6 MB", "42 MB", "1.3 GB": decimal units, as phones report storage. */
fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> "0 MB"
    bytes < 1_000_000 -> "${maxOf(1, (bytes / 1_000.0).roundToLong())} KB"
    bytes < 1_000_000_000 -> "${oneDecimal(bytes / 1_000_000.0)} MB"
    else -> "${oneDecimal(bytes / 1_000_000_000.0)} GB"
}

/** One decimal under 100, none from there, and never a trailing ".0". */
private fun oneDecimal(value: Double): String {
    if (value >= 100) return value.roundToLong().toString()
    val tenths = (value * 10).roundToLong()
    return if (tenths % 10 == 0L) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
}
