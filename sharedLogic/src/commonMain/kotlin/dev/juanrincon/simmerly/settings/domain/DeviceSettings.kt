package dev.juanrincon.simmerly.settings.domain

enum class ThemeMode { System, Light, Dark }

enum class AccentColor { Coral, Sage, Ocean, Plum, Saffron }

/** Scale applied to ingredient and step text only; the rest of the app follows system font size. */
enum class RecipeTextSize(val scale: Float) {
    Small(0.9f),
    Default(1f),
    Large(1.15f),
    ExtraLarge(1.3f),
}

/** Settings saved on this device only; the Mealie server is never changed by these. */
data class DeviceSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val pureBlack: Boolean = false,
    val dynamicColor: Boolean = true,
    val accent: AccentColor = AccentColor.Coral,
    val recipeTextSize: RecipeTextSize = RecipeTextSize.Default,
    val keepScreenOn: Boolean = true,
    val checkedToBottom: Boolean = true,
    val wifiOnlyPhotos: Boolean = true,
    val haptics: Boolean = true,
    /** The server version whose "update available" prompt was dismissed, so it stays dismissed. */
    val dismissedUpdateVersion: String? = null,
)
