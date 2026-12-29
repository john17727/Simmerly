package dev.juanrincon.opensimmer.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room3.Room
import androidx.room3.RoomDatabase
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.data.network.AuthNetworkClient
import dev.juanrincon.opensimmer.auth.domain.AuthRepository
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.core.aRecipeEntity
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.data.remote.HttpLogging
import dev.juanrincon.opensimmer.core.domain.LocalDataCleaner
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.offline.data.OfflinePhotoStore
import dev.juanrincon.opensimmer.offline.domain.NoOpOfflineSyncScheduler
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncScheduler
import dev.juanrincon.opensimmer.recipes.domain.RecipeRepository
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookTimerAlerts
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.NoOpCookTimerAlerts
import dev.juanrincon.opensimmer.shoppinglists.domain.ShoppingListRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import dev.juanrincon.opensimmer.reminders.domain.FixedNotificationAccess
import dev.juanrincon.opensimmer.reminders.domain.NoOpReminderAlarms
import dev.juanrincon.opensimmer.reminders.domain.NotificationAccess
import dev.juanrincon.opensimmer.reminders.domain.ReminderAlarms
import org.koin.test.check.checkModules
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanAddArgs
import dev.juanrincon.opensimmer.mealplan.presentation.MealPlanAddViewModel
import dev.juanrincon.opensimmer.mealplan.presentation.MealPlanCartViewModel
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanCartArgs
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.presentation.RecipeImportViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.ShareImportViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportArgs
import kotlinx.datetime.LocalDate
import kotlin.test.Test

/**
 * Builds the app's real module list — only the platform module is swapped, for an in-memory
 * database and a throwaway preferences file — so a missing binding, a wrong constructor argument
 * count or a dependency cycle fails here instead of at app start.
 */
class KoinGraphTest {

    private val tempDir = Files.createTempDirectory("opensimmer-koin").toFile()

    private val testPlatformModule = module {
        single<DataStore<Preferences>> {
            PreferenceDataStoreFactory.create(produceFile = { tempDir.resolve("session.preferences_pb") })
        }
        single<RoomDatabase.Builder<OpenSimmerDatabase>> { Room.inMemoryDatabaseBuilder<OpenSimmerDatabase>() }
        single { HttpLogging(enabled = false) }
        single<ReminderAlarms> { NoOpReminderAlarms }
        single<NotificationAccess> { FixedNotificationAccess() }
        single<CookTimerAlerts> { NoOpCookTimerAlerts }
        single { OfflinePhotoStore(tempDir.resolve("offline").absolutePath) }
        single { dev.juanrincon.opensimmer.recipes.edit.data.DraftPhotoStore(tempDir.resolve("drafts").absolutePath) }
        single<OfflineSyncScheduler> { NoOpOfflineSyncScheduler }
    }

    private lateinit var app: KoinApplication

    /** Sign-in checks an API token with its server; this one accepts any. */
    private val acceptingServer = module {
        factory {
            AuthNetworkClient(HttpClient(MockEngine { respond("{}", HttpStatusCode.OK) }))
        }
    }

    @BeforeTest
    fun setUp() {
        app = koinApplication { modules(appModules(testPlatformModule) + acceptingServer) }
    }

    @AfterTest
    fun tearDown() {
        app.koin.get<OpenSimmerDatabase>().close()
        app.close()
        tempDir.deleteRecursively()
    }

    // checkModules is deprecated for verify(), but verify() only inspects constructor types and
    // never builds anything; this test is meant to instantiate the real graph.
    @Suppress("DEPRECATION")
    @Test
    fun everyDefinitionResolves() {
        // checkModules closes the application it checks, so this test builds its own. Definitions
        // that take parameters (a recipe id, a list id) are given a placeholder.
        koinApplication { modules(appModules(testPlatformModule)) }.checkModules {
            withParameter<String> { "id" }
            withParameter<MealPlanCartViewModel> { MealPlanCartArgs(date = LocalDate(2026, 1, 1)) }
            withParameter<MealPlanAddViewModel> { MealPlanAddArgs(date = LocalDate(2026, 1, 1)) }
            withParameter<RecipeImportViewModel> { RecipeImportArgs(ImportWay.Link) }
            withParameter<ShareImportViewModel> { ShareImportArgs("https://example.com/soup") }
        }
    }

    @Test
    fun recipeRepositoryIsTheSameInstanceUnderBothItsInterfaces() {
        val repository = app.koin.get<RecipeRepository>()
        val caches = app.koin.getAll<ResettableCache>()

        assertThat(caches.any { it === repository }).isTrue()
        assertThat(app.koin.get<RecipeRepository>()).isSameInstanceAs(repository)
    }

    @Test
    fun theLocalDataCleanerIsASingleton() {
        assertThat(app.koin.get<LocalDataCleaner>()).isSameInstanceAs(app.koin.get<LocalDataCleaner>())
    }

    @Test
    fun repositoriesThatTheCleanerAndTheHttpClientDependOnCanBeResolvedTogether() {
        // The authenticated HTTP client looks the cleaner up lazily; resolving all of these
        // together would loop if that lookup were eager.
        assertThat(app.koin.get<LocalDataCleaner>()).isNotNull()
        assertThat(app.koin.get<RecipeRepository>()).isNotNull()
        assertThat(app.koin.get<ShoppingListRepository>()).isNotNull()
        assertThat(app.koin.get<AuthRepository>()).isNotNull()
    }

    @Test
    fun loggingOutThroughTheRealGraphEmptiesTheDatabaseAndTheSession() = runTest {
        val database = app.koin.get<OpenSimmerDatabase>()
        val session = app.koin.get<SessionDataStore>()
        val auth = app.koin.get<AuthRepository>()
        auth.login("https://mealie.example.com", "api-key")
        database.recipeDao().upsert(aRecipeEntity(id = "r1"))

        auth.logout()

        assertThat(database.recipeDao().existsById("r1")).isEqualTo(0)
        assertThat(session.getToken().orEmpty()).isEqualTo("")
    }

    @Test
    fun loggingInThroughTheRealGraphDropsTheDataOfTheSessionBefore() = runTest {
        val database = app.koin.get<OpenSimmerDatabase>()
        database.recipeDao().upsert(aRecipeEntity(id = "previous-users-recipe"))

        app.koin.get<AuthRepository>().login("https://other-server.example.com", "api-key")

        assertThat(database.recipeDao().existsById("previous-users-recipe")).isEqualTo(0)
    }
}
