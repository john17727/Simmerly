package dev.juanrincon.opensimmer.offline.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** One recipe kept for offline use: its download state and what it takes up on this device. */
@Entity(tableName = "offline_recipes")
internal data class OfflineRecipeEntity(
    @PrimaryKey @ColumnInfo(name = "recipe_id") val recipeId: String,
    /** An [dev.juanrincon.opensimmer.offline.domain.OfflineRecipeStatus] name. */
    val status: String,
    /** Size of the recipe's details as served (JSON), an honest stand-in for its Room rows. */
    @ColumnInfo(name = "text_bytes") val textBytes: Long = 0,
    @ColumnInfo(name = "photo_bytes") val photoBytes: Long = 0,
    /** An [dev.juanrincon.opensimmer.settings.domain.OfflinePhotos] name, or null with no photo saved. */
    @ColumnInfo(name = "photo_variant") val photoVariant: String? = null,
    /** Epoch millis of the last successful download, or 0 before the first. */
    @ColumnInfo(name = "saved_at") val savedAt: Long = 0,
    val failure: String? = null,
)

/** A recipe the user removed by hand; syncs skip it until it is opened again. */
@Entity(tableName = "offline_exclusions")
internal data class OfflineExclusionEntity(
    @PrimaryKey @ColumnInfo(name = "recipe_id") val recipeId: String,
)

/** An offline row joined with the recipe it belongs to, for the saved list. */
internal data class OfflineRecipeRow(
    @ColumnInfo(name = "recipe_id") val recipeId: String,
    val status: String,
    @ColumnInfo(name = "text_bytes") val textBytes: Long,
    @ColumnInfo(name = "photo_bytes") val photoBytes: Long,
    val failure: String?,
    val name: String?,
    val image: String?,
)
