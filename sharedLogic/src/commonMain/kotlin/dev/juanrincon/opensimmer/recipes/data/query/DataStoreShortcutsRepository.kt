package dev.juanrincon.opensimmer.recipes.data.query

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcutSettings
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeShortcutsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/**
 * The shortcut row as JSON in the shared preferences DataStore, under a key for the server and
 * user, so each account keeps its own row and it survives signing out and back in.
 */
internal class DataStoreShortcutsRepository(
    private val store: DataStore<Preferences>,
    private val session: SessionDataStore,
) : RecipeShortcutsRepository {

    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun key(): Preferences.Key<String> {
        val account = "${session.getServerAddress().orEmpty()}|${session.getUserId().orEmpty()}"
        return stringPreferencesKey("recipe_shortcuts:$account")
    }

    override fun observe(): Flow<RecipeShortcutSettings> = store.data
        .map { preferences -> decode(preferences[key()]) }
        .distinctUntilChanged()

    override suspend fun update(transform: (RecipeShortcutSettings) -> RecipeShortcutSettings) {
        val key = key()
        store.edit { preferences ->
            preferences[key] = json.encodeToString(transform(decode(preferences[key])))
        }
    }

    private fun decode(value: String?): RecipeShortcutSettings =
        value?.let { runCatching { json.decodeFromString<RecipeShortcutSettings>(it) }.getOrNull() }
            ?: RecipeShortcutSettings()
}
