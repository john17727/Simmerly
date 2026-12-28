package dev.juanrincon.opensimmer.core.data.local

import androidx.room3.ColumnTypeConverter
import dev.juanrincon.opensimmer.recipes.data.local.recipe.entity.StoredSubstitution
import kotlinx.serialization.json.Json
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

    @ColumnTypeConverter
    fun fromSubstitutions(list: List<StoredSubstitution>?): String? = list?.let { Json.encodeToString(it) }

    @ColumnTypeConverter
    fun toSubstitutions(value: String?): List<StoredSubstitution>? = value?.let { Json.decodeFromString(it) }
}
