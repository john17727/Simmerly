package dev.juanrincon.opensimmer.core.data

import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.domain.LocalDataCleaner
import dev.juanrincon.opensimmer.core.domain.ResettableCache

internal class DefaultLocalDataCleaner(
    private val database: OpenSimmerDatabase,
    private val caches: List<ResettableCache>,
) : LocalDataCleaner {
    override suspend fun clearAll() {
        caches.forEach { it.reset() }
        database.clearAllTables()
    }
}
