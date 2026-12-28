package dev.juanrincon.opensimmer.recipes.data.local.recipe.entity

import androidx.room3.ColumnInfo

internal data class SettingsEntity(
    val public: Boolean?,
    @ColumnInfo(name = "show_nutrition") val showNutrition: Boolean?,
    @ColumnInfo(name = "show_assets") val showAssets: Boolean?,
    @ColumnInfo(name = "landscape_view") val landscapeView: Boolean?,
    @ColumnInfo("disable_comments") val disableComments: Boolean?,
    val locked: Boolean?
) {
    companion object {
        fun empty() = SettingsEntity(
            public = null,
            showNutrition = null,
            showAssets = null,
            landscapeView = null,
            disableComments = null,
            locked = null
        )
    }
}
