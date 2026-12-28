package dev.juanrincon.opensimmer.share

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Preferences for the share extension: a copy of the app's, never written to a file. */
internal class MemoryPreferences(
    private val onUpdate: suspend (Preferences) -> Unit = {},
) : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    private val updating = Mutex()

    override val data: Flow<Preferences> = state.asStateFlow()

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        updating.withLock {
            transform(state.value).also {
                state.value = it
                onUpdate(it)
            }
        }

    /** Starts over from what the app shared last. */
    suspend fun replace(preferences: Preferences) = updating.withLock { state.value = preferences }
}
