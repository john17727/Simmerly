package dev.juanrincon.opensimmer.recipes.data.local.metadata

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "recipe_remote_keys")
internal data class RecipeRemoteKey(
    @PrimaryKey
    val id: String,
    val nextKey: String?,
)
