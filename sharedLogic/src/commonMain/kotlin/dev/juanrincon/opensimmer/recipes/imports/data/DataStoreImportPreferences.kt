package dev.juanrincon.opensimmer.recipes.imports.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportOptions
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class DataStoreImportPreferences(private val store: DataStore<Preferences>) : ImportPreferences {
    private val tags = booleanPreferencesKey("import_include_tags")
    private val categories = booleanPreferencesKey("import_include_categories")
    private val translate = booleanPreferencesKey("import_translate")
    private val organizers = booleanPreferencesKey("import_create_organizers")

    override fun observe(): Flow<ImportOptions> = store.data.map(::read).distinctUntilChanged()

    override suspend fun update(transform: (ImportOptions) -> ImportOptions) {
        store.edit { preferences ->
            val options = transform(read(preferences))
            preferences[tags] = options.includeTags
            preferences[categories] = options.includeCategories
            preferences[translate] = options.translate
            preferences[organizers] = options.createOrganizers
        }
    }

    private fun read(preferences: Preferences) = ImportOptions(
        includeTags = preferences[tags] ?: false,
        includeCategories = preferences[categories] ?: false,
        translate = preferences[translate] ?: false,
        createOrganizers = preferences[organizers] ?: false,
    )
}
