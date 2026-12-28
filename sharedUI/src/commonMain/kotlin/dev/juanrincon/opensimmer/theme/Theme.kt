package dev.juanrincon.opensimmer.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.juanrincon.opensimmer.core.presentation.LocalHapticsEnabled
import dev.juanrincon.opensimmer.settings.domain.AccentColor
import dev.juanrincon.opensimmer.settings.domain.AmountFormat


@Composable
fun OpenSimmerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    accent: AccentColor = AccentColor.Coral,
    pureBlack: Boolean = false,
    recipeTextScale: Float = 1f,
    amountFormat: AmountFormat = AmountFormat(),
    haptics: Boolean = true,
    content: @Composable () -> Unit
) {
    val base = if (darkTheme) OpenSimmerDarkColorScheme else OpenSimmerLightColorScheme
    val colorScheme = (if (dynamicColor) {
        rememberDynamicColorScheme(darkTheme)
    } else {
        null
    } ?: base.withAccent(accent, darkTheme)).let {
        if (darkTheme && pureBlack) it.withPureBlack() else it
    }

    CompositionLocalProvider(
        LocalRecipeTextScale provides recipeTextScale,
        LocalAmountFormat provides amountFormat,
        LocalHapticsEnabled provides haptics,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = openSimmerTypography(),
            shapes = OpenSimmerShapes,
            content = content
        )
    }
}
