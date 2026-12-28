package dev.juanrincon.opensimmer.recipes.data.local.recipe.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlin.time.Instant

@Entity(tableName = "foods")
internal data class FoodEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "plural_name") val pluralName: String?,
    val description: String,
    @ColumnInfo(name = "label_id") val labelId: String?,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant
)
