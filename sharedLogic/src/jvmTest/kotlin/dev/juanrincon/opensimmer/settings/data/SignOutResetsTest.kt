package dev.juanrincon.opensimmer.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import dev.juanrincon.opensimmer.core.data.ImageCaches
import dev.juanrincon.opensimmer.settings.domain.AppTab
import dev.juanrincon.opensimmer.settings.domain.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test

/** What sign-out forgets outside the database, and what it keeps. */
class SignOutResetsTest {

    private val dir = Files.createTempDirectory("opensimmer-reset").toFile()
    private val store: DataStore<Preferences> =
        PreferenceDataStoreFactory.create(produceFile = { dir.resolve("prefs.preferences_pb") })

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun theLaunchMemoryForgetsTheAccountsScreens() = runTest {
        val memory = DataStoreLaunchMemory(store)
        memory.setTab(AppTab.entries.last())
        memory.setOpenRecipe("recipe-1")
        memory.setOpenList("list-1")

        memory.reset()

        val last = memory.get()
        assertThat(last.tab).isNull()
        assertThat(last.recipeId).isNull()
        assertThat(last.openListId).isNull()
        assertThat(last.recentListId).isNull()
        assertThat(last.at).isNull()
    }

    @Test
    fun deviceSettingsStayButADismissedUpdateGoes() = runTest {
        val settings = DataStoreSettingsRepository(store)
        settings.setThemeMode(ThemeMode.Dark)
        settings.setDismissedUpdateVersion("v3.33.0")

        settings.reset()

        val after = settings.observe().first()
        assertThat(after.themeMode).isEqualTo(ThemeMode.Dark)
        assertThat(after.dismissedUpdateVersion).isNull()
    }

    @Test
    fun everyRegisteredImageCacheIsEmptied() = runTest {
        val caches = ImageCaches()
        var cleared = 0
        caches.register { cleared++ }
        caches.register { cleared++ }

        caches.reset()

        assertThat(cleared).isEqualTo(2)
    }

    @Test
    fun aFailingImageCacheDoesNotStopTheOthers() = runTest {
        val caches = ImageCaches()
        var cleared = 0
        caches.register { error("disk cache is gone") }
        caches.register { cleared++ }

        caches.reset()

        assertThat(cleared).isEqualTo(1)
    }
}
