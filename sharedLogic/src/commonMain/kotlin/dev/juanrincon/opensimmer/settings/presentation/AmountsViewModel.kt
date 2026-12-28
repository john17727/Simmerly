package dev.juanrincon.opensimmer.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.opensimmer.settings.domain.AmountFormat
import dev.juanrincon.opensimmer.settings.domain.NumberStyle
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import dev.juanrincon.opensimmer.settings.domain.UnitStyle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The Amounts setting. */
class AmountsViewModel(private val repository: SettingsRepository) : ViewModel() {

    val format: StateFlow<AmountFormat> = repository.observe()
        .map { it.amountFormat }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AmountFormat())

    fun onNumberStyleSelected(value: NumberStyle) = launch { repository.setNumberStyle(value) }
    fun onUnitStyleSelected(value: UnitStyle) = launch { repository.setUnitStyle(value) }
    fun onRoundWhenScaledChanged(value: Boolean) = launch { repository.setRoundWhenScaled(value) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
