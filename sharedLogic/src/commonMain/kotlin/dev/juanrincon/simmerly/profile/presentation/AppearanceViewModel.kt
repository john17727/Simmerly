package dev.juanrincon.simmerly.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.simmerly.settings.domain.AccentColor
import dev.juanrincon.simmerly.settings.domain.DeviceSettings
import dev.juanrincon.simmerly.settings.domain.RecipeTextSize
import dev.juanrincon.simmerly.settings.domain.SettingsRepository
import dev.juanrincon.simmerly.settings.domain.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppearanceViewModel(private val repository: SettingsRepository) : ViewModel() {

    val settings: StateFlow<DeviceSettings> = repository.observe()
        .stateIn(viewModelScope, SharingStarted.Eagerly, DeviceSettings())

    fun onThemeModeSelected(value: ThemeMode) = launch { repository.setThemeMode(value) }
    fun onPureBlackChanged(value: Boolean) = launch { repository.setPureBlack(value) }
    fun onDynamicColorChanged(value: Boolean) = launch { repository.setDynamicColor(value) }
    fun onAccentSelected(value: AccentColor) = launch { repository.setAccent(value) }
    fun onRecipeTextSizeSelected(value: RecipeTextSize) = launch { repository.setRecipeTextSize(value) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
