package dev.juanrincon.opensimmer.recipes.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class SettingsDto(
    val public: Boolean,
    val showNutrition: Boolean,
    val showAssets: Boolean,
    val landscapeView: Boolean,
    val disableComments: Boolean,
    val locked: Boolean
)
