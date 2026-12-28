package dev.juanrincon.opensimmer.auth.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.juanrincon.opensimmer.auth.domain.ServerInfo
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A single sign-on that has sent the user to the browser and not yet heard back. */
@Serializable
internal data class PendingSso(
    val server: ServerInfo,
    val redirectUri: String,
    val codeVerifier: String,
    val state: String,
    val nonce: String,
    /** Started from Switch server, so finishing it replaces the session that is still signed in. */
    val switching: Boolean = false,
)

internal interface PendingSsoStore {
    suspend fun get(): PendingSso?
    suspend fun set(pending: PendingSso)
    suspend fun clear()
}

internal class DataStorePendingSsoStore(
    private val preferences: DataStore<Preferences>,
) : PendingSsoStore, ResettableCache {
    private val key = stringPreferencesKey("pending_sso")

    override suspend fun get(): PendingSso? = preferences.data.first()[key]?.let { stored ->
        runCatching { Json.decodeFromString<PendingSso>(stored) }.getOrNull()
    }

    override suspend fun set(pending: PendingSso) {
        preferences.edit { it[key] = Json.encodeToString(pending) }
    }

    override suspend fun clear() {
        preferences.edit { it.remove(key) }
    }

    /** Sign-out: a sign-on left waiting in the browser must not finish into a signed-out app. */
    override suspend fun reset() = clear()
}
