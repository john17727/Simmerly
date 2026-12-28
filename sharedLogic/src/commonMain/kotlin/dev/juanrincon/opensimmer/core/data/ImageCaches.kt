package dev.juanrincon.opensimmer.core.data

import dev.juanrincon.opensimmer.core.domain.ResettableCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * The image loaders' caches, which keep the signed-in account's photos (and avatars) in memory and
 * on disk. The loaders live in the UI layer, so each one registers a way to empty its caches when
 * it is built, and sign-out empties them with the rest of the account's data.
 */
@OptIn(ExperimentalAtomicApi::class)
class ImageCaches : ResettableCache {
    private val clearers = AtomicReference(emptyList<() -> Unit>())

    /** [clear] may block (a disk cache), so it runs off the main thread. */
    fun register(clear: () -> Unit) {
        while (true) {
            val current = clearers.load()
            if (clearers.compareAndSet(current, current + clear)) return
        }
    }

    override suspend fun reset() {
        val current = clearers.load()
        if (current.isEmpty()) return
        withContext(Dispatchers.IO) { current.forEach { runCatching { it() } } }
    }
}
