package dev.juanrincon.opensimmer.offline.data

import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.offline.data.local.OfflineExclusionEntity
import dev.juanrincon.opensimmer.offline.data.local.OfflineRecipeDao
import dev.juanrincon.opensimmer.offline.data.local.OfflineRecipeEntity
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipeStatus
import dev.juanrincon.opensimmer.offline.domain.OfflineSource
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncState
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncStatus
import dev.juanrincon.opensimmer.offline.domain.OfflineTargets
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * Brings the offline copies on this device in line with the Offline recipes setting. Downloads go
 * through the normal recipe cache (Room), so an offline recipe reads exactly like a cached one;
 * photos go to [OfflinePhotoStore]. Runs one at a time.
 */
class OfflineRecipeSync internal constructor(
    private val source: OfflineSource,
    private val dao: OfflineRecipeDao,
    private val photos: OfflinePhotoStore,
    private val settings: SettingsRepository,
    private val freshness: Freshness,
    private val state: OfflineSyncState,
    private val clock: Clock = Clock.System,
) : ResettableCache {
    private val mutex = Mutex()
    private val resetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Returns false when the list of recipes to keep couldn't be fetched (e.g. offline). */
    suspend fun sync(): Boolean = mutex.withLock {
        try {
            run()
        } finally {
            state.set(OfflineSyncStatus.Idle)
        }
    }

    private suspend fun run(): Boolean {
        if (!source.signedIn()) return false
        val setting = settings.observe().first().offline
        photos.load()
        val excluded = dao.exclusions().toSet()

        // What to keep, and for "All", when each recipe last changed on the server.
        var serverUpdated: Map<String, Instant> = emptyMap()
        val targets: Set<String> = when (setting.keep) {
            OfflineKeep.OnlyOpened -> emptySet()
            OfflineKeep.PlannedAndFavorites -> source.plannedAndFavorites(refresh = true) - excluded
            OfflineKeep.All -> {
                val server = source.serverRecipes().getOrNull() ?: return false
                serverUpdated = server.associate { it.id to it.updatedAt }
                OfflineTargets.all(server.map { it.id }, excluded)
            }
        }

        val existing = dao.getAll().associateBy { it.recipeId }
        val dropped = existing.keys - targets
        if (dropped.isNotEmpty()) {
            dao.delete(dropped.toList())
            photos.delete(dropped)
        }
        if (setting.photos == OfflinePhotos.None) dropPhotos(existing.values.filter { it.recipeId in targets })

        val now = clock.now()
        val work = targets.mapNotNull { id ->
            val row = existing[id]
            val textStale = row == null || row.status != OfflineRecipeStatus.Saved.name ||
                isStale(row, serverUpdated[id], now)
            // A saved photo whose file went missing, or that was replaced since, counts as stale;
            // a recipe without one doesn't.
            val photoStale = setting.photos != OfflinePhotos.None &&
                (row?.photoVariant != setting.photos.name ||
                    (row.photoBytes > 0 && (id !in photos || photos.keyFor(id) != source.photoKey(id))))
            if (!textStale && !photoStale) null else Work(id, textStale, photoStale)
        }
            // Photo-only changes first: going to smaller photos frees space for the rest.
            .sortedBy { it.text }
        work.forEach { w ->
            if (existing[w.id] == null) dao.upsert(OfflineRecipeEntity(w.id, OfflineRecipeStatus.Queued.name))
        }

        for ([index, w] in work.withIndex()) {
            state.set(OfflineSyncStatus.Syncing(done = index, total = work.size))
            val stopped = download(w, existing[w.id], setting.photos)
            if (stopped) break
        }

        photos.deleteAllExcept(dao.getAll().filter { it.photoVariant != null }.map { it.recipeId })
        freshness.markSynced(CacheKeys.OFFLINE_SYNC)
        return true
    }

    /** Downloads one recipe. Returns true when the device is full and the run has to stop. */
    private suspend fun download(w: Work, before: OfflineRecipeEntity?, photoSetting: OfflinePhotos): Boolean {
        val base = before ?: OfflineRecipeEntity(w.id, OfflineRecipeStatus.Queued.name)
        dao.upsert(base.copy(status = OfflineRecipeStatus.Downloading.name, failure = null))

        val textBytes = if (w.text) {
            source.downloadDetails(w.id).getOrNull() ?: return fail(base, FAILURE_NETWORK)
        } else base.textBytes

        var photoBytes = if (photoSetting == OfflinePhotos.None) 0 else base.photoBytes
        var variant = base.photoVariant.takeIf { photoSetting != OfflinePhotos.None }
        // The fresh details can bring a new photo with them.
        val photoKey = source.photoKey(w.id)
        val photoChanged = w.text && photoSetting != OfflinePhotos.None && photos.keyFor(w.id) != photoKey
        if (w.photo || photoChanged) {
            val bytes = source.downloadPhoto(w.id, photoSetting).fold({ return fail(base, FAILURE_NETWORK) }, { it })
            if (bytes == null) {
                // No photo on the server: nothing to keep, and nothing failed.
                photos.delete(listOf(w.id))
                photoBytes = 0
                variant = photoSetting.name
            } else {
                photoBytes = try {
                    photos.write(w.id, bytes, photoKey)
                } catch (_: DeviceFullException) {
                    fail(base, FAILURE_DEVICE_FULL)
                    return true
                } catch (_: Exception) {
                    return fail(base, FAILURE_STORAGE)
                }
                variant = photoSetting.name
            }
        }

        dao.upsert(
            base.copy(
                status = OfflineRecipeStatus.Saved.name,
                textBytes = textBytes,
                photoBytes = photoBytes,
                photoVariant = variant,
                savedAt = clock.now().toEpochMilliseconds(),
                failure = null,
            )
        )
        return false
    }

    /**
     * Records a failed download. A recipe saved before keeps its old copy and stays Saved; it only
     * carries the failure when the device is full, which the screen has to show either way.
     */
    private suspend fun fail(base: OfflineRecipeEntity, reason: String): Boolean {
        val keptOld = base.status == OfflineRecipeStatus.Saved.name
        dao.upsert(
            base.copy(
                status = if (keptOld) OfflineRecipeStatus.Saved.name else OfflineRecipeStatus.Failed.name,
                failure = if (keptOld && reason != FAILURE_DEVICE_FULL) null else reason,
            )
        )
        return false
    }

    private suspend fun dropPhotos(rows: List<OfflineRecipeEntity>) {
        val withPhotos = rows.filter { it.photoVariant != null || it.photoBytes > 0 }
        if (withPhotos.isEmpty()) return
        photos.delete(withPhotos.map { it.recipeId })
        withPhotos.forEach { dao.upsert(it.copy(photoBytes = 0, photoVariant = null)) }
    }

    private fun isStale(row: OfflineRecipeEntity, serverUpdatedAt: Instant?, now: Instant): Boolean {
        val savedAt = Instant.fromEpochMilliseconds(row.savedAt)
        return if (serverUpdatedAt != null) serverUpdatedAt > savedAt else now - savedAt >= REFRESH_AFTER
    }

    /** Removes one recipe and keeps later syncs from downloading it again until it is opened. */
    suspend fun remove(recipeId: String) = mutex.withLock {
        dao.exclude(OfflineExclusionEntity(recipeId))
        dao.delete(listOf(recipeId))
        photos.delete(listOf(recipeId))
    }

    /** Deletes every offline copy (the recipes stay in the normal cache until it evicts them). */
    suspend fun removeAll() = mutex.withLock {
        dao.deleteAll()
        photos.deleteAll()
    }

    /** Sign-out: the database is cleared separately; the photo files are ours to delete. */
    override suspend fun reset() {
        resetScope.launch { photos.deleteAll() }
    }

    private data class Work(val id: String, val text: Boolean, val photo: Boolean)

    companion object {
        /** Without a server timestamp, a saved recipe's details are refreshed about daily. */
        val REFRESH_AFTER = 20.hours
        const val FAILURE_NETWORK = "network"
        const val FAILURE_STORAGE = "storage"
        const val FAILURE_DEVICE_FULL = "device_full"
    }
}
