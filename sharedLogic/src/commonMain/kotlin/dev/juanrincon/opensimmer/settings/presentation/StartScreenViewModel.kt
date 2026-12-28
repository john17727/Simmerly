package dev.juanrincon.opensimmer.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.LaunchMemory
import dev.juanrincon.opensimmer.settings.domain.MealPlanStart
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import dev.juanrincon.opensimmer.settings.domain.ShoppingStart
import dev.juanrincon.opensimmer.settings.domain.StartScreen
import dev.juanrincon.opensimmer.shoppinglists.domain.ShoppingListRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The Start screen setting. */
class StartScreenViewModel(
    private val repository: SettingsRepository,
    private val memory: LaunchMemory,
    private val shoppingLists: ShoppingListRepository,
) : ViewModel() {

    val settings: StateFlow<DeviceSettings> = repository.observe()
        .stateIn(viewModelScope, SharingStarted.Eagerly, DeviceSettings())

    private val _recentListName = MutableStateFlow<String?>(null)

    /** The list "Most recent list" would open right now, named in its description. */
    val recentListName: StateFlow<String?> = _recentListName.asStateFlow()

    init {
        viewModelScope.launch {
            _recentListName.value = memory.get().recentListId
                ?.let { shoppingLists.observeList(it).first()?.name }
        }
    }

    fun onStartScreenSelected(value: StartScreen) = launch { repository.setStartScreen(value) }
    fun onMealPlanStartSelected(value: MealPlanStart) = launch { repository.setMealPlanStart(value) }
    fun onShoppingStartSelected(value: ShoppingStart) = launch { repository.setShoppingStart(value) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
