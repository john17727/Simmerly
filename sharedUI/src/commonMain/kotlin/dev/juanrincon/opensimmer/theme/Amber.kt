package dev.juanrincon.opensimmer.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** The design's amber, container then content, for "look at this": there's no warning colour in the scheme. */
@Composable
internal fun amber(): Pair<Color, Color> {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color(0xFF4A3800) to Color(0xFFFFDEA6) else Color(0xFFFFF3D6) to Color(0xFF5C3D00)
}
