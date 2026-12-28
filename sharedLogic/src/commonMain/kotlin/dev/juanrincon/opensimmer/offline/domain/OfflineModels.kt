package dev.juanrincon.opensimmer.offline.domain

import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import dev.juanrincon.opensimmer.settings.domain.OfflineSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration.Companion.days

/** How long a recipe that was opened stays cached under "Only what I open". */
val OPENED_RECIPES_KEPT_FOR = 30.days

enum class OfflineRecipeStatus { Queued, Downloading, Saved, Failed }

/** One saved recipe, as the Offline recipes screen lists it. */
data class OfflineRecipe(
    val id: String,
    val name: String,
    val status: OfflineRecipeStatus,
    val textBytes: Long,
    val photoBytes: Long,
    /** The recipe's thumbnail URL (served from the offline copy when there is one). */
    val image: String,
    /** This recipe's download stopped because the device ran out of space. */
    val deviceFull: Boolean = false,
) {
    val totalBytes: Long get() = textBytes + photoBytes
}

/** What the current or last sync run did. */
sealed interface OfflineSyncStatus {
    data object Idle : OfflineSyncStatus
    data class Syncing(val done: Int, val total: Int) : OfflineSyncStatus
    /** The last run finished but [count] recipes couldn't download. */
    data class Failed(val count: Int) : OfflineSyncStatus
    /** The last run stopped because the device ran out of space. */
    data class DeviceFull(val saved: Int, val total: Int) : OfflineSyncStatus
}

/** The space a full download would take, as estimated before it happens. */
data class OfflineEstimate(
    val recipeCount: Int,
    val textBytesPerRecipe: Long,
    val photoBytesPerRecipe: Map<OfflinePhotos, Long>,
) {
    fun bytesFor(count: Int, photos: OfflinePhotos): Long =
        count * (textBytesPerRecipe + (photoBytesPerRecipe[photos] ?: 0))

    companion object {
        const val DEFAULT_TEXT_BYTES = 40_000L
        const val DEFAULT_FULL_PHOTO_BYTES = 2_300_000L
        const val DEFAULT_SMALL_PHOTO_BYTES = 700_000L
    }
}

/** Runs offline syncs in the background. Android uses WorkManager; desktop runs them in-process. */
interface OfflineSyncScheduler {
    /**
     * Sets up the daily background run for [settings] (none while signed out or keeping only what
     * is opened) and queues one run soon, which also applies a change such as dropping photos.
     */
    fun apply(settings: OfflineSettings, signedIn: Boolean)

    /** Runs a sync now on any network, ignoring Wi-Fi only: the user asked for it. */
    fun syncNow()
}

object NoOpOfflineSyncScheduler : OfflineSyncScheduler {
    override fun apply(settings: OfflineSettings, signedIn: Boolean) = Unit
    override fun syncNow() = Unit
}

/** Keeps the status of the run in progress, shared by the sync and the screen. */
class OfflineSyncState {
    private val _status = MutableStateFlow<OfflineSyncStatus>(OfflineSyncStatus.Idle)
    val status: StateFlow<OfflineSyncStatus> = _status
    fun set(value: OfflineSyncStatus) {
        _status.value = value
    }
}

/** Whether this platform can tell Wi-Fi from mobile data, so the Wi-Fi-only switch is shown. */
expect val offlineWifiSettingSupported: Boolean
