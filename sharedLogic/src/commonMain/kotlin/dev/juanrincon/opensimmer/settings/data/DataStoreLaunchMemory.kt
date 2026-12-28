package dev.juanrincon.opensimmer.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.settings.domain.AppTab
import dev.juanrincon.opensimmer.settings.domain.LastScreen
import dev.juanrincon.opensimmer.settings.domain.LaunchMemory
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * [LastScreen] in the shared preferences DataStore. Ids from another server or account never open
 * anything: the start screen checks them against the cache, which sign-out wipes. Sign-out forgets
 * them too ([reset]), so the next account starts from its own start screen.
 */
internal class DataStoreLaunchMemory(
    private val store: DataStore<Preferences>,
    private val clock: Clock = Clock.System,
) : LaunchMemory, ResettableCache {

    private val tab = stringPreferencesKey("launch_tab")
    private val recipe = stringPreferencesKey("launch_recipe_id")
    private val openList = stringPreferencesKey("launch_open_list_id")
    private val recentList = stringPreferencesKey("launch_recent_list_id")
    private val at = longPreferencesKey("launch_at_epoch_ms")

    override suspend fun get(): LastScreen {
        val p = store.data.first()
        return LastScreen(
            tab = AppTab.entries.firstOrNull { it.name == p[tab] },
            recipeId = p[recipe],
            openListId = p[openList],
            recentListId = p[recentList],
            at = p[at]?.let { Instant.fromEpochMilliseconds(it) },
        )
    }

    override suspend fun setTab(tab: AppTab) = edit { it[this.tab] = tab.name }

    override suspend fun setOpenRecipe(recipeId: String?) = edit { it.putOrRemove(recipe, recipeId) }

    override suspend fun setOpenList(listId: String?) = edit {
        it.putOrRemove(openList, listId)
        if (listId != null) it[recentList] = listId
    }

    override suspend fun touch() = edit { }

    override suspend fun reset() {
        store.edit { p -> listOf(tab, recipe, openList, recentList, at).forEach { p.remove(it) } }
    }

    /** Every change also stamps the time, so "more than a day ago" counts from the last activity. */
    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        store.edit {
            block(it)
            it[at] = clock.now().toEpochMilliseconds()
        }
    }
}

private fun MutablePreferences.putOrRemove(key: Preferences.Key<String>, value: String?) {
    if (value == null) remove(key) else this[key] = value
}
