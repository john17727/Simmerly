package dev.juanrincon.opensimmer.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.opensimmer.settings.domain.AppTab
import dev.juanrincon.opensimmer.settings.domain.LaunchMemory
import dev.juanrincon.opensimmer.settings.domain.ResolveStartDestination
import dev.juanrincon.opensimmer.settings.domain.StartDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * Works out the start screen once per launch, and remembers what's open so "Where I left off" and
 * "Most recent list" have something to go back to.
 */
class AppStartViewModel(
    resolve: ResolveStartDestination,
    private val memory: LaunchMemory,
) : ViewModel() {

    private val _start = MutableStateFlow<StartDestination?>(null)

    /** Null until worked out; only local data is read, so that's well under a frame or two. */
    val start: StateFlow<StartDestination?> = _start.asStateFlow()

    init {
        viewModelScope.launch {
            // Should the cache ever stall, open as the app always has rather than on a blank screen.
            _start.value = withTimeoutOrNull(2.seconds) { runCatching { resolve() }.getOrNull() }
                ?: StartDestination.Recipes
        }
    }

    fun onTabChanged(tab: AppTab) = record { memory.setTab(tab) }

    fun onOpenRecipeChanged(recipeId: String?) = record { memory.setOpenRecipe(recipeId) }

    fun onOpenListChanged(listId: String?) = record { memory.setOpenList(listId) }

    /** The app went to the background: that's when the user was last here. */
    fun onBackgrounded() = record { memory.touch() }

    // Nothing is recorded until the start screen is applied, so launching doesn't overwrite what
    // was open last time with the tab the app happens to compose first.
    private fun record(block: suspend () -> Unit) {
        if (_start.value == null) return
        viewModelScope.launch { block() }
    }
}
