package dev.juanrincon.simmerly.offline.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/** The device ran out of space while writing an offline file. */
internal class DeviceFullException(cause: Throwable) : IOException("Device is full", cause)

/**
 * Offline recipe photos, one file per recipe (`<directory>/<recipeId>.webp`). Kept apart from the
 * image loader's cache, which may evict anything at any time.
 *
 * [savedIds] is kept in memory so the image loader can ask "is there an offline photo for this
 * recipe?" without touching the disk on the main thread.
 */
open class OfflinePhotoStore(directory: String) {
    private val dir = Path(directory)
    private val _savedIds = MutableStateFlow<Set<String>>(emptySet())
    val savedIds: StateFlow<Set<String>> = _savedIds
    private var loaded = false

    /** Reads which photos are on disk. Cheap; done once before the first use. */
    suspend fun load() = withContext(Dispatchers.IO) {
        if (loaded) return@withContext
        loaded = true
        _savedIds.value = if (SystemFileSystem.exists(dir)) {
            SystemFileSystem.list(dir)
                .mapNotNull { file -> file.name.takeIf { it.endsWith(SUFFIX) }?.removeSuffix(SUFFIX) }
                .toSet()
        } else emptySet()
    }

    /** The absolute path of [recipeId]'s photo, or null when none is saved. */
    fun pathFor(recipeId: String): String? =
        if (recipeId in _savedIds.value) fileOf(recipeId).toString() else null

    /** Writes [bytes] as [recipeId]'s photo, replacing any older one. Returns the size written. */
    open suspend fun write(recipeId: String, bytes: ByteArray): Long = withContext(Dispatchers.IO) {
        SystemFileSystem.createDirectories(dir)
        val target = fileOf(recipeId)
        val temp = Path(dir, "$recipeId.tmp")
        try {
            SystemFileSystem.sink(temp).buffered().use { it.write(bytes) }
            SystemFileSystem.atomicMove(temp, target)
        } catch (e: IOException) {
            runCatching { SystemFileSystem.delete(temp, mustExist = false) }
            if (e.isOutOfSpace()) throw DeviceFullException(e) else throw e
        }
        _savedIds.update { it + recipeId }
        bytes.size.toLong()
    }

    suspend fun delete(recipeIds: Collection<String>) = withContext(Dispatchers.IO) {
        recipeIds.forEach { SystemFileSystem.delete(fileOf(it), mustExist = false) }
        _savedIds.update { it - recipeIds.toSet() }
    }

    /** Deletes photo files no row points at any more (e.g. after the database was rebuilt). */
    suspend fun deleteAllExcept(keep: Collection<String>) {
        load()
        delete(_savedIds.value - keep.toSet())
    }

    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        if (SystemFileSystem.exists(dir)) {
            SystemFileSystem.list(dir).forEach { SystemFileSystem.delete(it, mustExist = false) }
        }
        _savedIds.value = emptySet()
    }

    private fun fileOf(recipeId: String) = Path(dir, "$recipeId$SUFFIX")

    private companion object {
        const val SUFFIX = ".webp"
    }
}

private fun Throwable.isOutOfSpace(): Boolean {
    var e: Throwable? = this
    while (e != null) {
        val message = e.message.orEmpty()
        if ("ENOSPC" in message || "No space left" in message || "not enough space" in message.lowercase()) {
            return true
        }
        e = e.cause
    }
    return false
}
