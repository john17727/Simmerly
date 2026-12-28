package dev.juanrincon.opensimmer.offline.data

import dev.juanrincon.opensimmer.core.data.remote.parseRecipeImageUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/** The device ran out of space while writing an offline file. */
internal class DeviceFullException(cause: Throwable) : IOException("Device is full", cause)

/**
 * Offline recipe photos, one file per recipe. Kept apart from the image loader's cache, which may
 * evict anything at any time.
 *
 * A file is named after the recipe and its photo's key (`<recipeId>~<key>.webp`), so a replaced
 * photo is never taken for the current one. Files saved before keys were kept are `<recipeId>.webp`.
 *
 * What is saved is kept in memory so the image loader can ask "is there an offline photo for this
 * recipe?" without touching the disk on the main thread.
 */
open class OfflinePhotoStore(directory: String) {
    private val dir = Path(directory)

    /** The key each saved recipe's photo was downloaded for; null for a file without one. */
    private val saved = MutableStateFlow<Map<String, String?>>(emptyMap())
    private var loaded = false

    /** Reads which photos are on disk. Cheap; done once before the first use. */
    suspend fun load() = withContext(Dispatchers.IO) {
        if (loaded) return@withContext
        loaded = true
        saved.value = files().associate { idOf(it) to keyOf(it) }
    }

    operator fun contains(recipeId: String): Boolean = recipeId in saved.value

    /** The key [recipeId]'s saved photo was downloaded for, if known. */
    fun keyFor(recipeId: String): String? = saved.value[recipeId]

    /** The absolute path of [recipeId]'s photo, or null when none is saved. */
    fun pathFor(recipeId: String): String? =
        if (recipeId in this) fileOf(recipeId, keyFor(recipeId)).toString() else null

    /**
     * The saved photo to show for a recipe image [url], whichever size it asks for. Null when there
     * is none, when the recipe has a newer photo than the saved one, or for any other URL.
     */
    fun pathForUrl(url: String): String? {
        val [recipeId, key] = parseRecipeImageUrl(url) ?: return null
        val savedKey = keyFor(recipeId)
        return if (key == null || savedKey == null || key == savedKey) pathFor(recipeId) else null
    }

    /** Writes [bytes] as [recipeId]'s photo, replacing any older one. Returns the size written. */
    open suspend fun write(recipeId: String, bytes: ByteArray, key: String? = null): Long = withContext(Dispatchers.IO) {
        SystemFileSystem.createDirectories(dir)
        val target = fileOf(recipeId, key)
        val temp = Path(dir, "$recipeId.tmp")
        try {
            SystemFileSystem.sink(temp).buffered().use { it.write(bytes) }
            SystemFileSystem.atomicMove(temp, target)
        } catch (e: IOException) {
            runCatching { SystemFileSystem.delete(temp, mustExist = false) }
            if (e.isOutOfSpace()) throw DeviceFullException(e) else throw e
        }
        saved.update { it + (recipeId to key) }
        files().filter { idOf(it) == recipeId && it.name != target.name }
            .forEach { SystemFileSystem.delete(it, mustExist = false) }
        bytes.size.toLong()
    }

    suspend fun delete(recipeIds: Collection<String>) = withContext(Dispatchers.IO) {
        val ids = recipeIds.toSet()
        if (ids.isEmpty()) return@withContext
        saved.update { it - ids }
        files().filter { idOf(it) in ids }.forEach { SystemFileSystem.delete(it, mustExist = false) }
    }

    /** Deletes photo files no row points at any more (e.g. after the database was rebuilt). */
    suspend fun deleteAllExcept(keep: Collection<String>) {
        load()
        delete(saved.value.keys - keep.toSet())
    }

    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        if (SystemFileSystem.exists(dir)) {
            SystemFileSystem.list(dir).forEach { SystemFileSystem.delete(it, mustExist = false) }
        }
        saved.value = emptyMap()
    }

    private fun files(): List<Path> =
        if (SystemFileSystem.exists(dir)) SystemFileSystem.list(dir).filter { it.name.endsWith(SUFFIX) } else emptyList()

    private fun fileOf(recipeId: String, key: String?) =
        Path(dir, if (key == null) "$recipeId$SUFFIX" else "$recipeId$KEY_SEPARATOR$key$SUFFIX")

    private fun idOf(file: Path): String = file.name.removeSuffix(SUFFIX).substringBefore(KEY_SEPARATOR)

    private fun keyOf(file: Path): String? =
        file.name.removeSuffix(SUFFIX).substringAfter(KEY_SEPARATOR, "").ifEmpty { null }

    private companion object {
        const val SUFFIX = ".webp"
        const val KEY_SEPARATOR = '~'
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
