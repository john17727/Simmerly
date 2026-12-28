package dev.juanrincon.opensimmer.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.opensimmer.offline.domain.OfflineEstimate
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipe
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipeStatus
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipes
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncStatus
import dev.juanrincon.opensimmer.offline.domain.offlineWifiSettingSupported
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import dev.juanrincon.opensimmer.settings.domain.OfflineSettings
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Instant

data class OfflineRecipesState(
    val settings: OfflineSettings = OfflineSettings(),
    val saved: List<OfflineRecipe> = emptyList(),
    val status: OfflineSyncStatus = OfflineSyncStatus.Idle,
    val lastSynced: Instant? = null,
    /** Recipes on the server, or null until known (or when it can't be reached). */
    val serverCount: Int? = null,
    /** Recipes "Planned and favorites" would keep, from what is cached. */
    val plannedCount: Int = 0,
    val wifiSettingSupported: Boolean = true,
    val confirmingAll: Boolean = false,
    val showingAll: Boolean = false,
    /** "Remove offline copies" was tapped; it happens once its Undo snackbar goes away. */
    val removingAll: Boolean = false,
) {
    /** What the screen shows: while a removal is pending, everything already looks removed. */
    val keep: OfflineKeep get() = if (removingAll) OfflineKeep.OnlyOpened else settings.keep
    val shown: List<OfflineRecipe> get() = if (removingAll) emptyList() else saved
    val savedCount: Int get() = shown.count { it.status == OfflineRecipeStatus.Saved }
    val failedCount: Int get() = shown.count { it.status == OfflineRecipeStatus.Failed && !it.deviceFull }
    val deviceFull: Boolean get() = shown.any { it.deviceFull }
    val photoBytes: Long get() = shown.sumOf { it.photoBytes }
    val textBytes: Long get() = shown.sumOf { it.textBytes }
    val totalBytes: Long get() = photoBytes + textBytes
    val syncing: Boolean get() = status is OfflineSyncStatus.Syncing

    /** Recipes "All recipes" would download: the server's count, or what's saved if that's unknown. */
    val allCount: Int? get() = serverCount ?: saved.size.takeIf { settings.keep == OfflineKeep.All && it > 0 }

    val estimate: OfflineEstimate
        get() = OfflineRecipes.estimate(allCount ?: 0, saved, settings.photos)

    val canSyncNow: Boolean get() = !syncing && (keep != OfflineKeep.OnlyOpened || shown.isNotEmpty())
}

sealed interface OfflineRecipesIntent {
    data class KeepPicked(val keep: OfflineKeep) : OfflineRecipesIntent
    data object DownloadAllConfirmed : OfflineRecipesIntent
    data object DownloadAllDismissed : OfflineRecipesIntent
    data class PhotosPicked(val photos: OfflinePhotos) : OfflineRecipesIntent
    data class WifiOnlyChanged(val value: Boolean) : OfflineRecipesIntent
    data object SyncNow : OfflineRecipesIntent
    data object UseSmallerPhotos : OfflineRecipesIntent
    data class RemoveOne(val recipeId: String) : OfflineRecipesIntent
    data object RemoveAll : OfflineRecipesIntent
    data object RemoveAllUndone : OfflineRecipesIntent
    /** The Undo snackbar went away without Undo: the removal happens now. */
    data object RemoveAllCommitted : OfflineRecipesIntent
    data object SeeAllOpened : OfflineRecipesIntent
    data object SeeAllClosed : OfflineRecipesIntent
}

/** The Offline recipes setting. */
class OfflineRecipesViewModel(
    private val settings: SettingsRepository,
    private val offline: OfflineRecipes,
) : ViewModel() {

    private val ui = MutableStateFlow(OfflineRecipesState(wifiSettingSupported = offlineWifiSettingSupported))

    val state: StateFlow<OfflineRecipesState> = combine(
        ui,
        settings.observe().map { it.offline }.distinctUntilChanged(),
        offline.observeSaved(),
        offline.status,
        offline.observeLastSynced(),
    ) { ui, settings, saved, status, lastSynced ->
        ui.copy(settings = settings, saved = saved, status = status, lastSynced = lastSynced)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ui.value)

    init {
        viewModelScope.launch {
            val count = offline.serverRecipeCount()
            ui.update { it.copy(serverCount = count) }
        }
        // The planned count follows the setting (and the exclusions it changes).
        offline.observeSaved().onEach {
            val planned = offline.plannedCount()
            ui.update { it.copy(plannedCount = planned) }
        }.launchIn(viewModelScope)
    }

    fun onIntent(intent: OfflineRecipesIntent) {
        when (intent) {
            is OfflineRecipesIntent.KeepPicked -> when {
                intent.keep == state.value.keep && !state.value.removingAll -> Unit
                // Everything can be a lot: it asks first.
                intent.keep == OfflineKeep.All -> ui.update { it.copy(confirmingAll = true) }
                else -> setKeep(intent.keep)
            }

            OfflineRecipesIntent.DownloadAllConfirmed -> {
                ui.update { it.copy(confirmingAll = false) }
                setKeep(OfflineKeep.All)
            }

            OfflineRecipesIntent.DownloadAllDismissed -> ui.update { it.copy(confirmingAll = false) }
            is OfflineRecipesIntent.PhotosPicked -> launch { settings.setOfflinePhotos(intent.photos) }
            is OfflineRecipesIntent.WifiOnlyChanged -> launch { settings.setOfflineWifiOnly(intent.value) }
            OfflineRecipesIntent.SyncNow -> if (state.value.canSyncNow) offline.syncNow()
            OfflineRecipesIntent.UseSmallerPhotos -> launch { settings.setOfflinePhotos(OfflinePhotos.Smaller) }
            is OfflineRecipesIntent.RemoveOne -> launch { offline.remove(intent.recipeId) }
            OfflineRecipesIntent.RemoveAll -> ui.update { it.copy(removingAll = true, showingAll = false) }
            OfflineRecipesIntent.RemoveAllUndone -> ui.update { it.copy(removingAll = false) }
            OfflineRecipesIntent.RemoveAllCommitted -> commitRemoveAll()
            OfflineRecipesIntent.SeeAllOpened -> ui.update { it.copy(showingAll = true) }
            OfflineRecipesIntent.SeeAllClosed -> ui.update { it.copy(showingAll = false) }
        }
    }

    private fun setKeep(keep: OfflineKeep) {
        // Picking a mode while a removal is pending replaces the removal.
        ui.update { it.copy(removingAll = false) }
        launch { settings.setOfflineKeep(keep) }
    }

    private fun commitRemoveAll() {
        if (!ui.value.removingAll) return
        ui.update { it.copy(removingAll = false) }
        offline.removeAllInBackground()
    }

    /** Leaving the screen before the snackbar goes away still removes the copies. */
    override fun onCleared() {
        commitRemoveAll()
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
