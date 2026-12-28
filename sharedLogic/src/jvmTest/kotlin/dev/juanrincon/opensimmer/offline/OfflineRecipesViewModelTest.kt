package dev.juanrincon.opensimmer.offline

import arrow.core.Either
import arrow.core.right
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.offline.data.OfflinePhotoStore
import dev.juanrincon.opensimmer.offline.data.OfflineRecipeSync
import dev.juanrincon.opensimmer.offline.data.local.OfflineExclusionEntity
import dev.juanrincon.opensimmer.offline.data.local.OfflineRecipeDao
import dev.juanrincon.opensimmer.offline.data.local.OfflineRecipeEntity
import dev.juanrincon.opensimmer.offline.data.local.OfflineRecipeRow
import dev.juanrincon.opensimmer.core.data.local.CacheMetadataDao
import dev.juanrincon.opensimmer.core.data.local.CacheMetadataEntity
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipeStatus
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipes
import dev.juanrincon.opensimmer.offline.domain.OfflineSource
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncScheduler
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncState
import dev.juanrincon.opensimmer.offline.domain.ServerRecipe
import dev.juanrincon.opensimmer.settings.FakeSettingsRepository
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import dev.juanrincon.opensimmer.settings.domain.OfflineSettings
import dev.juanrincon.opensimmer.settings.presentation.OfflineRecipesIntent
import dev.juanrincon.opensimmer.settings.presentation.OfflineRecipesViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineRecipesViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val tempDir = Files.createTempDirectory("opensimmer-offline-vm").toFile()
    private val dao = FakeOfflineRecipeDao()
    private val settings = FakeSettingsRepository(
        DeviceSettings(offline = OfflineSettings(keep = OfflineKeep.PlannedAndFavorites))
    )
    private val scheduler = RecordingScheduler()
    private val metadata = FakeCacheMetadataDao()
    private lateinit var viewModel: OfflineRecipesViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val source = StubSource()
        val photos = OfflinePhotoStore(tempDir.resolve("photos").absolutePath)
        val state = OfflineSyncState()
        val sync = OfflineRecipeSync(source, dao, photos, settings, Freshness(metadata), state)
        val offline = OfflineRecipes(
            settings = settings,
            dao = dao,
            metadata = metadata,
            session = FakeSessionDataStore(),
            sync = sync,
            source = source,
            scheduler = scheduler,
            state = state,
            scope = CoroutineScope(dispatcher),
        )
        viewModel = OfflineRecipesViewModel(settings, offline)
    }

    @AfterTest
    fun tearDown() {
        // Waits for it too: removing a recipe deletes its photo on Dispatchers.IO, and coming back to
        // Main after resetMain() would fail whichever test runs next.
        runBlocking { viewModel.viewModelScope.coroutineContext.job.cancelAndJoin() }
        tempDir.deleteRecursively()
        Dispatchers.resetMain()
    }

    private val state get() = viewModel.state.value

    @Test
    fun theStateFollowsTheSettingAndKnowsTheServerCount() = runTest(dispatcher) {
        assertThat(state.keep).isEqualTo(OfflineKeep.PlannedAndFavorites)
        assertThat(state.serverCount).isEqualTo(SERVER_COUNT)
    }

    @Test
    fun pickingAllAsksFirstAndOnlySavesOnceConfirmed() = runTest(dispatcher) {
        viewModel.onIntent(OfflineRecipesIntent.KeepPicked(OfflineKeep.All))
        assertThat(state.confirmingAll).isTrue()
        assertThat(settings.current.value.offline.keep).isEqualTo(OfflineKeep.PlannedAndFavorites)

        viewModel.onIntent(OfflineRecipesIntent.DownloadAllConfirmed)

        assertThat(state.confirmingAll).isFalse()
        assertThat(settings.current.value.offline.keep).isEqualTo(OfflineKeep.All)
    }

    @Test
    fun dismissingTheConfirmationChangesNothing() = runTest(dispatcher) {
        viewModel.onIntent(OfflineRecipesIntent.KeepPicked(OfflineKeep.All))
        viewModel.onIntent(OfflineRecipesIntent.DownloadAllDismissed)
        assertThat(settings.current.value.offline.keep).isEqualTo(OfflineKeep.PlannedAndFavorites)
    }

    @Test
    fun otherModesAndPhotoSizesSaveStraightAway() = runTest(dispatcher) {
        viewModel.onIntent(OfflineRecipesIntent.KeepPicked(OfflineKeep.OnlyOpened))
        viewModel.onIntent(OfflineRecipesIntent.PhotosPicked(OfflinePhotos.None))
        viewModel.onIntent(OfflineRecipesIntent.WifiOnlyChanged(false))
        assertThat(settings.current.value.offline)
            .isEqualTo(OfflineSettings(OfflineKeep.OnlyOpened, OfflinePhotos.None, wifiOnly = false))
    }

    @Test
    fun removeAllHidesEverythingAndUndoBringsItBack() = runTest(dispatcher) {
        saveRow("a")
        viewModel.onIntent(OfflineRecipesIntent.RemoveAll)
        assertThat(state.shown).isEmpty()
        assertThat(state.keep).isEqualTo(OfflineKeep.OnlyOpened)

        viewModel.onIntent(OfflineRecipesIntent.RemoveAllUndone)

        assertThat(state.shown.map { it.id }).isEqualTo(listOf("a"))
        assertThat(settings.current.value.offline.keep).isEqualTo(OfflineKeep.PlannedAndFavorites)
    }

    @Test
    fun removeAllHappensOnceTheSnackbarGoesAway() = runTest(dispatcher) {
        saveRow("a")
        viewModel.onIntent(OfflineRecipesIntent.RemoveAll)
        viewModel.onIntent(OfflineRecipesIntent.RemoveAllCommitted)

        assertThat(dao.getAll()).isEmpty()
        assertThat(settings.current.value.offline.keep).isEqualTo(OfflineKeep.OnlyOpened)
    }

    @Test
    fun syncNowGoesToTheScheduler() = runTest(dispatcher) {
        viewModel.onIntent(OfflineRecipesIntent.SyncNow)
        assertThat(scheduler.syncNowCalls).isEqualTo(1)
    }

    @Test
    fun syncNowIsOffWithNothingToSync() = runTest(dispatcher) {
        settings.setOfflineKeep(OfflineKeep.OnlyOpened)
        assertThat(state.canSyncNow).isFalse()
        viewModel.onIntent(OfflineRecipesIntent.SyncNow)
        assertThat(scheduler.syncNowCalls).isEqualTo(0)
    }

    @Test
    fun removingOneExcludesIt() = runTest(dispatcher) {
        saveRow("a")
        viewModel.onIntent(OfflineRecipesIntent.RemoveOne("a"))
        assertThat(dao.getAll()).isEmpty()
        assertThat(dao.exclusions()).isEqualTo(listOf("a"))
    }

    @Test
    fun aFullDeviceIsReportedAndUseSmallerPhotosSwitchesTheSetting() = runTest(dispatcher) {
        saveRow("a")
        dao.upsert(
            OfflineRecipeEntity("b", OfflineRecipeStatus.Failed.name, failure = OfflineRecipeSync.FAILURE_DEVICE_FULL)
        )
        assertThat(state.deviceFull).isTrue()
        assertThat(state.failedCount).isEqualTo(0)

        viewModel.onIntent(OfflineRecipesIntent.UseSmallerPhotos)

        assertThat(settings.current.value.offline.photos).isEqualTo(OfflinePhotos.Smaller)
    }

    private suspend fun saveRow(id: String) {
        dao.upsert(
            OfflineRecipeEntity(id, OfflineRecipeStatus.Saved.name, textBytes = 10, photoBytes = 20)
        )
    }

    private class FakeOfflineRecipeDao : OfflineRecipeDao {
        private val rows = MutableStateFlow<Map<String, OfflineRecipeEntity>>(emptyMap())
        private val excluded = mutableSetOf<String>()

        override fun observeRows(): Flow<List<OfflineRecipeRow>> = rows.map { all ->
            all.values.sortedByDescending { it.textBytes + it.photoBytes }.map {
                OfflineRecipeRow(it.recipeId, it.status, it.textBytes, it.photoBytes, it.failure, "Recipe ${it.recipeId}", image = null)
            }
        }
        override suspend fun getAll() = rows.value.values.toList()
        override suspend fun ids() = rows.value.keys.toList()
        override suspend fun upsert(entity: OfflineRecipeEntity) = rows.update { it + (entity.recipeId to entity) }
        override suspend fun delete(ids: List<String>) = rows.update { it - ids.toSet() }
        override suspend fun deleteAll() = rows.update { emptyMap() }
        override suspend fun exclusions() = excluded.toList()
        override suspend fun exclude(entity: OfflineExclusionEntity) {
            excluded += entity.recipeId
        }
        override suspend fun include(id: String) {
            excluded -= id
        }
        override suspend fun openedSince(sinceMillis: Long) = emptyList<String>()
    }

    private class FakeCacheMetadataDao : CacheMetadataDao {
        private val entries = MutableStateFlow<Map<String, CacheMetadataEntity>>(emptyMap())
        override suspend fun upsert(entity: CacheMetadataEntity) = entries.update { it + (entity.key to entity) }
        override suspend fun get(key: String) = entries.value[key]
        override fun observe(key: String): Flow<CacheMetadataEntity?> = entries.map { it[key] }
        override suspend fun delete(key: String) = entries.update { it - key }
    }

    private class RecordingScheduler : OfflineSyncScheduler {
        var syncNowCalls = 0
        override fun apply(settings: OfflineSettings, signedIn: Boolean) = Unit
        override fun syncNow() {
            syncNowCalls++
        }
    }

    private class StubSource : OfflineSource {
        override suspend fun signedIn() = true
        override suspend fun serverRecipes(): Either<Unit, List<ServerRecipe>> = emptyList<ServerRecipe>().right()
        override suspend fun serverRecipeCount(): Either<Unit, Int> = SERVER_COUNT.right()
        override suspend fun plannedAndFavorites(refresh: Boolean): Set<String> = setOf("p1", "p2")
        override suspend fun downloadDetails(recipeId: String): Either<Unit, Long> = 1L.right()
        override suspend fun photoKey(recipeId: String): String? = null
        override suspend fun downloadPhoto(recipeId: String, size: OfflinePhotos): Either<Unit, ByteArray?> = null.right()
    }

    private companion object {
        const val SERVER_COUNT = 18
    }
}
