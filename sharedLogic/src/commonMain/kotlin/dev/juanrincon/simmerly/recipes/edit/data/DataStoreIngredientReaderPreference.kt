package dev.juanrincon.simmerly.recipes.edit.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.juanrincon.simmerly.core.utils.deviceLanguage
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReader
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReaderPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class DataStoreIngredientReaderPreference(
    private val store: DataStore<Preferences>,
    languageTag: String = deviceLanguage().tag,
) : IngredientReaderPreference {
    private val key = stringPreferencesKey("ingredient_reader")

    /** The standard reader only knows English. */
    override val default: IngredientReader =
        if (languageTag.substringBefore('-').substringBefore('_').equals("en", ignoreCase = true)) IngredientReader.Standard
        else IngredientReader.Simple

    override fun observe(): Flow<IngredientReader> = store.data
        .map { preferences -> IngredientReader.entries.firstOrNull { it.name == preferences[key] } ?: default }
        .distinctUntilChanged()

    override suspend fun set(reader: IngredientReader) {
        store.edit { it[key] = reader.name }
    }
}
