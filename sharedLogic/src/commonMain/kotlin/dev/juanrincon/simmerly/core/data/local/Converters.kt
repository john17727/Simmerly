package dev.juanrincon.simmerly.core.data.local

import androidx.room3.ColumnTypeConverter
import kotlin.time.Instant

internal class Converters {
    @ColumnTypeConverter
    fun fromInstant(instant: Instant?): String? {
        // Converts our Instant into a String that SQLite can store
        return instant?.toString()
    }

    @ColumnTypeConverter
    fun toInstant(value: String?): Instant? {
        // Converts the String from the database back into our Instant
        return value?.let { Instant.parse(it) }
    }
}