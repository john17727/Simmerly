package dev.juanrincon.opensimmer.recipes.data.local.recipe.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlin.time.Instant

@Entity(tableName = "units")
internal data class UnitEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "plural_name") val pluralName: String?,
    val description: String,
    val fraction: Boolean,
    val abbreviation: String,
    @ColumnInfo(name = "plural_abbreviation") val pluralAbbreviation: String?,
    @ColumnInfo(name = "use_abbreviation") val useAbbreviation: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant
)
