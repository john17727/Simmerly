package dev.juanrincon.opensimmer.offline.domain

import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.auth.domain.observeSignedIn
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.local.CacheMetadataDao
import dev.juanrincon.opensimmer.core.data.remote.RecipeImageSize
import dev.juanrincon.opensimmer.core.data.remote.recipeImageUrl
import dev.juanrincon.opensimmer.offline.data.OfflineRecipeSync
import dev.juanrincon.opensimmer.offline.data.local.OfflineRecipeDao
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlin.time.Instant

/** The offline copies on this device, as the Offline recipes screen shows and changes them. */
class OfflineRecipes internal constructor(
    private val settings: SettingsRepository,
    private val dao: OfflineRecipeDao,
    private val metadata: CacheMetadataDao,
    private val session: SessionDataStore,
    private val sync: OfflineRecipeSync,
    private val source: OfflineSource,
    private val scheduler: OfflineSyncScheduler,
    state: OfflineSyncState,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : OfflineUsage {
    val status: StateFlow<OfflineSyncStatus> = state.status

    /** Keeps background syncs in step with the setting and the sign-in, for as long as [scope] lives. */
    fun start(scope: CoroutineScope) {
        combine(
            settings.observe().map { it.offline }.distinctUntilChanged(),
            session.observeSignedIn(),
        ) { offline, signedIn -> offline to signedIn }
            .onEach { [offline, signedIn] -> scheduler.apply(offline, signedIn) }
            .launchIn(scope)
    }

    /** Saved recipes, largest first. */
    fun observeSaved(): Flow<List<OfflineRecipe>> =
        combine(dao.observeRows(), session.observeServerAddress()) { rows, host ->
            rows.map { row ->
                OfflineRecipe(
                    id = row.recipeId,
                    name = row.name.orEmpty(),
                    status = OfflineRecipeStatus.entries.firstOrNull { it.name == row.status }
                        ?: OfflineRecipeStatus.Queued,
                    textBytes = row.textBytes,
                    photoBytes = row.photoBytes,
                    image = recipeImageUrl(host, row.recipeId, row.image, RecipeImageSize.Thumbnail),
                    deviceFull = row.failure == OfflineRecipeSync.FAILURE_DEVICE_FULL,
                )
            }
        }

    override suspend fun footprint(): OfflineFootprint {
        val saved = observeSaved().first().filter { it.status == OfflineRecipeStatus.Saved }
        return OfflineFootprint(saved.size, saved.sumOf { it.totalBytes })
    }

    fun observeLastSynced(): Flow<Instant?> =
        metadata.observe(CacheKeys.OFFLINE_SYNC).map { it?.lastSyncedAt }

    /** How many recipes the server has; null when it can't be reached. */
    suspend fun serverRecipeCount(): Int? = source.serverRecipeCount().getOrNull()

    /** How many recipes "Planned and favorites" would keep, from what's cached (no network). */
    suspend fun plannedCount(): Int =
        (source.plannedAndFavorites(refresh = false) - dao.exclusions().toSet()).size

    fun syncNow() = scheduler.syncNow()

    suspend fun remove(recipeId: String) = sync.remove(recipeId)

    /**
     * "Remove offline copies": switches to keeping only what is opened and deletes every copy. It
     * runs in [scope], not the screen's, so it finishes even when the screen goes away.
     */
    fun removeAllInBackground() {
        scope.launch {
            settings.setOfflineKeep(OfflineKeep.OnlyOpened)
            sync.removeAll()
        }
    }

    companion object {
        /**
         * Per-recipe sizes, measured from [saved] when there is something to measure, or the
         * defaults before that. Saved photos are all in the [current] size; the other size is
         * scaled from them by the defaults' ratio.
         */
        fun estimate(recipeCount: Int, saved: List<OfflineRecipe>, current: OfflinePhotos): OfflineEstimate {
            val done = saved.filter { it.status == OfflineRecipeStatus.Saved }
            val text = done.map { it.textBytes }.filter { it > 0 }.averageOrNull()
                ?: OfflineEstimate.DEFAULT_TEXT_BYTES
            val photo = done.map { it.photoBytes }.filter { it > 0 }.averageOrNull()
            val full = OfflineEstimate.DEFAULT_FULL_PHOTO_BYTES
            val small = OfflineEstimate.DEFAULT_SMALL_PHOTO_BYTES
            val measuredFull = when {
                photo == null -> full
                current == OfflinePhotos.Full -> photo
                current == OfflinePhotos.Smaller -> photo * full / small
                else -> full
            }
            val measuredSmall = when {
                photo == null -> small
                current == OfflinePhotos.Smaller -> photo
                current == OfflinePhotos.Full -> photo * small / full
                else -> small
            }
            return OfflineEstimate(
                recipeCount = recipeCount,
                textBytesPerRecipe = text,
                photoBytesPerRecipe = mapOf(
                    OfflinePhotos.Full to measuredFull,
                    OfflinePhotos.Smaller to measuredSmall,
                    OfflinePhotos.None to 0L,
                ),
            )
        }

        private fun List<Long>.averageOrNull(): Long? = if (isEmpty()) null else sum() / size
    }
}
