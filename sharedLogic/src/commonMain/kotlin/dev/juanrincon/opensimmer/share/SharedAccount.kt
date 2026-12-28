package dev.juanrincon.opensimmer.share

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.juanrincon.opensimmer.auth.data.DefaultSessionDataStore
import dev.juanrincon.opensimmer.recipes.domain.model.User
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportOptions
import kotlinx.serialization.Serializable

/**
 * What the app hands its share extension, which runs in a process of its own and can't read the
 * app's files: the session, the look of the app and the import switches.
 *
 * When the token is due for a refresh is left out on purpose, so only the app ever renews it ahead
 * of time and the two never trade tokens behind each other's back.
 */
@Serializable
internal data class SharedAccount(
    val texts: Map<String, String> = emptyMap(),
    val switches: Map<String, Boolean> = emptyMap(),
    val fullName: String = "",
    val username: String = "",
    /** The extension changed the import switches, and the app hasn't taken them over yet. */
    val optionsChanged: Boolean = false,
) {
    /** Who and where, for telling a different account from the same one with a new token. */
    val identity: List<String?> get() = listOf(texts[SERVER], texts[USER_ID], username)

    val user: User?
        get() = if (username.isEmpty() && fullName.isEmpty()) null
        else User(id = texts[USER_ID].orEmpty(), username = username, admin = false, fullName = fullName, image = "")

    val importOptions: ImportOptions
        get() = ImportOptions(
            includeTags = switches[TAGS] ?: false,
            includeCategories = switches[CATEGORIES] ?: false,
            translate = switches[TRANSLATE] ?: false,
            createOrganizers = switches[ORGANIZERS] ?: false,
        )

    fun toPreferences(): Preferences = mutablePreferencesOf().apply {
        texts.forEach { [key, value] -> this[stringPreferencesKey(key)] = value }
        switches.forEach { [key, value] -> this[booleanPreferencesKey(key)] = value }
    }

    /** This account with the import switches as they are in [preferences]. */
    fun withImportOptions(preferences: Preferences): SharedAccount {
        val now = switches + IMPORT_SWITCHES.mapNotNull { key ->
            preferences[booleanPreferencesKey(key)]?.let { key to it }
        }
        return if (now == switches) this else copy(switches = now, optionsChanged = true)
    }

    companion object {
        private const val SERVER = DefaultSessionDataStore.SERVER_ADDRESS_KEY
        private const val USER_ID = DefaultSessionDataStore.USER_ID_KEY
        private const val TAGS = "import_include_tags"
        private const val CATEGORIES = "import_include_categories"
        private const val TRANSLATE = "import_translate"
        private const val ORGANIZERS = "import_create_organizers"
        private val IMPORT_SWITCHES = listOf(TAGS, CATEGORIES, TRANSLATE, ORGANIZERS)
        private val TEXTS = listOf(
            SERVER, DefaultSessionDataStore.TOKEN_KEY, USER_ID, DefaultSessionDataStore.LOGIN_METHOD_KEY,
            "settings_theme_mode", "settings_accent",
        )
        private val SWITCHES = IMPORT_SWITCHES + listOf("settings_pure_black", "settings_haptics")

        fun of(preferences: Preferences, user: User?) = SharedAccount(
            texts = TEXTS.mapNotNull { key -> preferences[stringPreferencesKey(key)]?.let { key to it } }.toMap(),
            switches = SWITCHES.mapNotNull { key -> preferences[booleanPreferencesKey(key)]?.let { key to it } }.toMap(),
            fullName = user?.fullName.orEmpty(),
            username = user?.username.orEmpty(),
        )
    }
}
