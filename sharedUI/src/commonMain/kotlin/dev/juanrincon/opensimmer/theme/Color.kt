package dev.juanrincon.opensimmer.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

object OpenSimmer {
    // ── Coral — coral salmon ────────────────────────────────────────────────
    val Coral50 = Color(0xFFFFF0EE)  // --color-primary-50
    val Coral100 = Color(0xFFFFD8D3)  // --color-primary-100
    val Coral200 = Color(0xFFFFB3A7)  // --color-primary-200
    val Coral300 = Color(0xFFFF9587)  // --color-primary-300
    val Coral400 = Color(0xFFFF7C6A)  // --color-primary-400 (seed)
    val Coral500 = Color(0xFFF5624E)  // --color-primary-500
    val Coral600 = Color(0xFFE04437)  // --color-primary-600
    val Coral700 = Color(0xFFC42E22)  // --color-primary-700
    val Coral800 = Color(0xFF9E1E14)  // --color-primary-800
    val Coral900 = Color(0xFF75130D)  // --color-primary-900

    // ── Neutral — steel cool ──────────────────────────────────────────────────
    val Neutral0 = Color(0xFFFFFFFF)  // --color-neutral-0   (--surface-1 / --bg-base)
    val Neutral50 = Color(0xFFF9F9FA)  // --color-neutral-50  (--surface-2 / --bg-subtle)
    val Neutral100 = Color(0xFFF2F2F4)  // --color-neutral-100 (--surface-3 / --bg-muted)
    val Neutral200 = Color(0xFFE2E3E6)  // --color-neutral-200 (--border-default)
    val Neutral300 = Color(0xFFC8C9CE)  // --color-neutral-300 (--fg-disabled)
    val Neutral400 = Color(0xFFA8AAB0)  // --color-neutral-400 (--border-strong)
    val Neutral500 = Color(0xFF828590)  // --color-neutral-500 (--fg-muted)
    val Neutral600 = Color(0xFF5F6269)  // --color-neutral-600 (--fg-secondary)
    val Neutral700 = Color(0xFF404347)  // --color-neutral-700
    val Neutral800 = Color(0xFF282A2E)  // --color-neutral-800 (--bg-emphasis)
    val Neutral900 = Color(0xFF17191C)  // --color-neutral-900 (--fg-primary)
    val Black = Color(0xFF000000)

    // ── Tertiary — Herb Sage ──────────────────────────────────────────────────
    val HerbSageSubtle = Color(0xFFEDF3EF)  // --color-tertiary-50
    val HerbSageLight = Color(0xFFAECDB7)  // --color-tertiary-200
    val HerbSage = Color(0xFF5E9E74)  // --color-tertiary-400
    val HerbSage500 = Color(0xFF4C8C63)  // --color-tertiary-500
    val HerbSageDark = Color(0xFF366B4A)  // --color-tertiary-600
    val HerbSageDeep = Color(0xFF1C3D2A)  // --color-tertiary-800

    // ── Error ─────────────────────────────────────────────────────────────────
    val ErrorSubtle = Color(0xFFFDECEA)  // --color-error-100
    val ErrorRed = Color(0xFFD93025)  // --color-error-500
    val ErrorDark = Color(0xFF9B1C14)  // --color-error-700
    val ErrorDarkPrimary = Color(0xFFFFB4AB)  // M3 dark-theme error
    val ErrorDarkOn = Color(0xFF690005)  // M3 dark-theme on-error
    val ErrorDarkContainer = Color(0xFF93000A)  // M3 dark-theme error-container
}

// LIGHT THEME
val OpenSimmerLightColorScheme = lightColorScheme(
    primary = OpenSimmer.Coral400,
    onPrimary = OpenSimmer.Neutral0,
    primaryContainer = OpenSimmer.Coral100,
    onPrimaryContainer = OpenSimmer.Coral900,

    secondary = OpenSimmer.Coral600,
    onSecondary = OpenSimmer.Neutral0,
    secondaryContainer = OpenSimmer.Coral100,
    onSecondaryContainer = OpenSimmer.Coral600,

    tertiary = OpenSimmer.HerbSage,
    onTertiary = OpenSimmer.Neutral0,
    tertiaryContainer = OpenSimmer.HerbSageSubtle,
    onTertiaryContainer = OpenSimmer.HerbSageDeep,

    error = OpenSimmer.ErrorRed,
    onError = OpenSimmer.Neutral0,
    errorContainer = OpenSimmer.ErrorSubtle,
    onErrorContainer = OpenSimmer.ErrorDark,

    background = OpenSimmer.Neutral0,
    onBackground = OpenSimmer.Neutral900,

    surface = OpenSimmer.Neutral0,
    onSurface = OpenSimmer.Neutral900,
    surfaceVariant = OpenSimmer.Neutral100,
    onSurfaceVariant = OpenSimmer.Neutral600,
    surfaceContainerLowest = OpenSimmer.Neutral0,
    surfaceContainerLow = OpenSimmer.Neutral50,
    surfaceContainer = OpenSimmer.Neutral100,
    surfaceContainerHigh = OpenSimmer.Neutral200,
    surfaceContainerHighest = OpenSimmer.Neutral300,

    outline = OpenSimmer.Neutral400,
    outlineVariant = OpenSimmer.Neutral200,

    inverseSurface = OpenSimmer.Neutral800,
    inverseOnSurface = OpenSimmer.Neutral50,
    inversePrimary = OpenSimmer.Coral200,

    scrim = OpenSimmer.Black,
    surfaceTint = OpenSimmer.Coral400
)

// DARK THEME
val OpenSimmerDarkColorScheme = darkColorScheme(
    primary = OpenSimmer.Coral200,
    onPrimary = OpenSimmer.Coral900,
    primaryContainer = OpenSimmer.Coral600,
    onPrimaryContainer = OpenSimmer.Coral100,

    secondary = OpenSimmer.Coral100,
    onSecondary = OpenSimmer.Coral900,
    secondaryContainer = OpenSimmer.Coral700,
    onSecondaryContainer = OpenSimmer.Coral200,

    tertiary = OpenSimmer.HerbSageLight,
    onTertiary = OpenSimmer.HerbSageDeep,
    tertiaryContainer = OpenSimmer.HerbSageDark,
    onTertiaryContainer = OpenSimmer.HerbSageSubtle,

    error = OpenSimmer.ErrorDarkPrimary,
    onError = OpenSimmer.ErrorDarkOn,
    errorContainer = OpenSimmer.ErrorDarkContainer,
    onErrorContainer = OpenSimmer.ErrorSubtle,

    background = OpenSimmer.Neutral900,
    onBackground = OpenSimmer.Neutral100,

    surface = OpenSimmer.Neutral900,
    onSurface = OpenSimmer.Neutral100,
    surfaceVariant = OpenSimmer.Neutral700,
    onSurfaceVariant = OpenSimmer.Neutral300,
    surfaceContainerLowest = OpenSimmer.Neutral900,
    surfaceContainerLow = OpenSimmer.Neutral800,
    surfaceContainer = OpenSimmer.Neutral700,
    surfaceContainerHigh = OpenSimmer.Neutral600,
    surfaceContainerHighest = OpenSimmer.Neutral500,

    // Must differ from surfaceContainerHighest (Neutral500): M3 Switch uses outline for the
    // unchecked thumb and surfaceContainerHighest for its track.
    outline = OpenSimmer.Neutral400,
    outlineVariant = OpenSimmer.Neutral700,

    inverseSurface = OpenSimmer.Neutral100,
    inverseOnSurface = OpenSimmer.Neutral900,
    inversePrimary = OpenSimmer.Coral400,

    scrim = OpenSimmer.Black,
    surfaceTint = OpenSimmer.Coral200
)
