package dev.juanrincon.opensimmer.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.times
import dev.juanrincon.opensimmer.settings.domain.AccentColor
import dev.juanrincon.opensimmer.settings.domain.AmountFormat

/** An accent's seed colors, as drawn in the Appearance design. */
data class AccentPalette(val primary: Color, val container: Color, val onContainer: Color)

fun AccentColor.palette(): AccentPalette = when (this) {
    AccentColor.Coral -> AccentPalette(OpenSimmer.Coral400, OpenSimmer.Coral100, OpenSimmer.Coral900)
    AccentColor.Sage -> AccentPalette(Color(0xFF5E9E74), Color(0xFFD4E8DA), Color(0xFF1C3D2A))
    AccentColor.Ocean -> AccentPalette(Color(0xFF3D7EA6), Color(0xFFCFE4F2), Color(0xFF0B3550))
    AccentColor.Plum -> AccentPalette(Color(0xFF9B5C8F), Color(0xFFF1D9EC), Color(0xFF4A1D43))
    AccentColor.Saffron -> AccentPalette(Color(0xFFD99A1E), Color(0xFFFBE8C0), Color(0xFF5A3B00))
}

/** Recolors the primary and secondary roles of [this] with [accent]; Coral is the base scheme. */
fun ColorScheme.withAccent(accent: AccentColor, darkTheme: Boolean): ColorScheme {
    if (accent == AccentColor.Coral) return this
    val p = accent.palette()
    return if (darkTheme) {
        copy(
            primary = p.primary,
            onPrimary = p.onContainer,
            primaryContainer = p.onContainer,
            onPrimaryContainer = p.container,
            secondary = p.container,
            onSecondary = p.onContainer,
            secondaryContainer = p.onContainer,
            onSecondaryContainer = p.container,
            inversePrimary = p.primary,
        )
    } else {
        copy(
            primary = p.primary,
            onPrimary = Color.White,
            primaryContainer = p.container,
            onPrimaryContainer = p.onContainer,
            secondary = p.primary,
            onSecondary = Color.White,
            secondaryContainer = p.container,
            onSecondaryContainer = p.onContainer,
            inversePrimary = p.container,
        )
    }
}

/** The dark scheme on true black, for OLED screens. */
fun ColorScheme.withPureBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF121314),
    surfaceContainer = Color(0xFF1B1D20),
)

/** How amounts are written, from the Profile "Amounts" setting. */
val LocalAmountFormat = staticCompositionLocalOf { AmountFormat() }

/** Scale for ingredient and step text, from the Appearance "Recipe text" setting. */
val LocalRecipeTextScale = compositionLocalOf { 1f }

/** This style scaled by the user's recipe text size; use it for ingredient and step text only. */
@Composable
fun TextStyle.scaledForRecipe(): TextStyle {
    val scale = LocalRecipeTextScale.current
    if (scale == 1f) return this
    return copy(
        fontSize = fontSize * scale,
        lineHeight = if (lineHeight.isSpecified) lineHeight * scale else lineHeight,
    )
}
