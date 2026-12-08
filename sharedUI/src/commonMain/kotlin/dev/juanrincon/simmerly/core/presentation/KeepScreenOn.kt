package dev.juanrincon.simmerly.core.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juanrincon.simmerly.settings.domain.SettingsRepository
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject

/**
 * Keeps the display awake for as long as the calling composable is in composition. Several
 * screens may hold it at once (recipe details stays composed under Cook Mode in two-pane
 * layouts), so the display only goes back to normal once every holder has left.
 */
@Composable
expect fun KeepScreenOn()

/**
 * [KeepScreenOn], but only while Profile's "Keep screen on while cooking" switch is on. Called by
 * recipe details and Cook Mode — a cook's hands are usually busy, so the screen shouldn't dim
 * or lock mid-recipe.
 */
@Composable
fun KeepScreenOnWhileCooking() {
    val enabled by koinInject<SettingsRepository>().observe()
        .map { it.keepScreenOn }
        .collectAsStateWithLifecycle(initialValue = true)
    if (enabled) KeepScreenOn()
}
