package dev.juanrincon.opensimmer.core.domain

/** Wipes everything cached on this device for the signed-in account. */
interface LocalDataCleaner {
    suspend fun clearAll()
}

/**
 * State kept for the signed-in account outside the database: an in-memory cache that outlives any
 * screen (e.g. a repository-scoped paging cache), files, or preferences that name the account's
 * data. Registered with Koin so [LocalDataCleaner] can drop it together with the database.
 */
interface ResettableCache {
    suspend fun reset()
}
