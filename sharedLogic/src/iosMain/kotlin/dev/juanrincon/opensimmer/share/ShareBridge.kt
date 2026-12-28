package dev.juanrincon.opensimmer.share

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.Room
import androidx.room3.RoomDatabase
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.domain.LocalDataCleaner
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.di.appModules
import dev.juanrincon.opensimmer.di.openSimmerKoin
import dev.juanrincon.opensimmer.profile.data.DefaultProfileRepository
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.recipes.data.OpenSimmerRecipeRepository
import dev.juanrincon.opensimmer.recipes.domain.model.User
import dev.juanrincon.opensimmer.recipes.imports.data.DefaultRecipeImporter
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPreferences
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.context.startKoin
import org.koin.dsl.binds
import org.koin.dsl.module
import platform.Foundation.NSDate
import platform.Foundation.NSUserDefaults
import platform.Foundation.timeIntervalSince1970

/** The app's side: keeps what the share extension knows about the account up to date. */
internal object AccountSharing {
    fun start(scope: CoroutineScope) {
        scope.launch {
            adoptOptions()
            val preferences = openSimmerKoin.koin.get<DataStore<Preferences>>()
            combine(preferences.data, openSimmerKoin.koin.get<ProfileRepository>().observeUser(), SharedAccount::of)
                .distinctUntilChanged()
                .collect(SharedAccountStore::write)
        }
    }

    /** Takes over the import switches as they were last left in the extension. */
    suspend fun adoptOptions() {
        val shared = SharedAccountStore.read()?.takeIf { it.optionsChanged } ?: return
        openSimmerKoin.koin.get<ImportPreferences>().update { shared.importOptions }
        SharedAccountStore.write(shared.copy(optionsChanged = false))
    }
}

/**
 * The share extension's side. It runs the app's own import code, on a copy of the account and with
 * a database in memory, so nothing of the account is stored a second time.
 */
@Suppress("unused") // Used from Swift
object ShareExtension {
    private val opening = Mutex()
    private var started = false
    private var account = SharedAccount()
    private val user = MutableStateFlow<User?>(null)
    private val preferences = MemoryPreferences { changed ->
        val updated = account.withImportOptions(changed)
        if (updated != account) {
            account = updated
            SharedAccountStore.write(updated)
        }
    }

    /** Call each time something is shared, first: iOS keeps the process around between shares. */
    suspend fun prepare() = opening.withLock {
        if (!started) {
            started = true
            openSimmerKoin = startKoin { modules(appModules() + shareModule) }
        }
        val latest = SharedAccountStore.read() ?: SharedAccount()
        if (latest.identity != account.identity) openSimmerKoin.koin.get<LocalDataCleaner>().clearAll()
        account = latest
        user.value = latest.user
        preferences.replace(latest.toPreferences())
    }

    /** Returns once nothing is being sent, so the process can be kept around until then. */
    suspend fun awaitSent() {
        openSimmerKoin.koin.get<RecipeImporter>().jobs.first { jobs -> jobs.none { it.phase is ImportPhase.Running } }
    }

    /** After the app's own modules, so these win. */
    private val shareModule = module {
        single<DataStore<Preferences>> { preferences }
        single<RoomDatabase.Builder<OpenSimmerDatabase>> { Room.inMemoryDatabaseBuilder<OpenSimmerDatabase>() }
        single<ProfileRepository> {
            SharedProfile(DefaultProfileRepository(get(), get(), get(), get(), get(), get(), get(), get(), get()), user)
        }
        single {
            val imports = AppGroup.imports
            val database = get<OpenSimmerDatabase>()
            DefaultRecipeImporter(
                get(), get(), get<OpenSimmerRecipeRepository>(), database, get(), get(),
                dao = imports ?: database.recipeImportDao(),
                handsOver = true,
            )
        } binds arrayOf(RecipeImporter::class, ResettableCache::class)
    }

    private class SharedProfile(
        base: ProfileRepository,
        private val user: Flow<User?>,
    ) : ProfileRepository by base {
        override fun observeUser(): Flow<User?> = user
    }
}

/** Where the app should go when it's opened from the share extension. */
enum class ShareDestination { NewImport, Recipe, Import }

data class ShareOpenRequest(
    @Suppress("unused") // Used from Swift
    val destination: ShareDestination,
    /** The link to import, the recipe's id or the import's id. */
    @Suppress("unused") // Used from Swift
    val value: String,
)

/**
 * Left in the app group's defaults rather than in the URL that opens the app: any web page can open
 * that URL, and it shouldn't be able to say what happens next.
 */
@Suppress("unused") // Used from Swift
object ShareOpenRequests {
    private const val DESTINATION = "open_destination"
    private const val VALUE = "open_value"
    private const val AT = "open_at"

    /** Older ones were for a time the app never came up. */
    private const val MAX_AGE_SECONDS = 120.0

    private val defaults get() = NSUserDefaults(suiteName = AppGroup.ID)

    fun put(destination: ShareDestination, value: String) = with(defaults) {
        setObject(destination.name, DESTINATION)
        setObject(value, VALUE)
        setDouble(NSDate().timeIntervalSince1970, AT)
    }

    /** The request, once. */
    fun take(): ShareOpenRequest? = with(defaults) {
        val name = stringForKey(DESTINATION)
        val value = stringForKey(VALUE)
        val age = NSDate().timeIntervalSince1970 - doubleForKey(AT)
        listOf(DESTINATION, VALUE, AT).forEach(::removeObjectForKey)
        val destination = ShareDestination.entries.firstOrNull { it.name == name }
        if (destination == null || value == null || age !in 0.0..MAX_AGE_SECONDS) null
        else ShareOpenRequest(destination, value)
    }
}
