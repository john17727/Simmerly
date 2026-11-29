package dev.juanrincon.simmerly.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.juanrincon.simmerly.settings.domain.AccentColor


@Composable
fun SimmerlyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    accent: AccentColor = AccentColor.Coral,
    pureBlack: Boolean = false,
    recipeTextScale: Float = 1f,
    content: @Composable () -> Unit
) {
    val base = if (darkTheme) SimmerlyDarkColorScheme else SimmerlyLightColorScheme
    val colorScheme = (if (dynamicColor) {
        rememberDynamicColorScheme(darkTheme)
    } else {
        null
    } ?: base.withAccent(accent, darkTheme)).let {
        if (darkTheme && pureBlack) it.withPureBlack() else it
    }

    CompositionLocalProvider(LocalRecipeTextScale provides recipeTextScale) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = simmerlyTypography(),
            shapes = SimmerlyShapes,
            content = content
        )
    }
}
