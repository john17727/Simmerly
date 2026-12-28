package dev.juanrincon.opensimmer.offline

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.buildTestDatabase
import dev.juanrincon.opensimmer.core.data.CacheKeys
import dev.juanrincon.opensimmer.core.data.Freshness
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.data.remote.recipeImageUrl
import dev.juanrincon.opensimmer.offline.data.DeviceFullException
import dev.juanrincon.opensimmer.offline.data.OfflinePhotoStore
import dev.juanrincon.opensimmer.offline.data.OfflineRecipeSync
import dev.juanrincon.opensimmer.offline.domain.OfflineRecipeStatus
import dev.juanrincon.opensimmer.offline.domain.OfflineSource
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncState
import dev.juanrincon.opensimmer.offline.domain.ServerRecipe
import dev.juanrincon.opensimmer.settings.FakeSettingsRepository
import dev.juanrincon.opensimmer.settings.domain.DeviceSettings
import dev.juanrincon.opensimmer.settings.domain.OfflineKeep
import dev.juanrincon.opensimmer.settings.domain.OfflinePhotos
import dev.juanrincon.opensimmer.settings.domain.OfflineSettings
import kotlinx.coroutines.test.runTest
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class OfflineRecipeSyncTest {

    private val tempDir = Files.createTempDirectory("opensimmer-offline").toFile()
    private lateinit var db: OpenSimmerDatabase
    private lateinit var photos: OfflinePhotoStore
    private val source = FakeOfflineSource()
    private val settings = FakeSettingsRepository()
    private lateinit var sync: OfflineRecipeSync

    @BeforeTest
    fun setUp() {
        db = buildTestDatabase()
        photos = OfflinePhotoStore(tempDir.resolve("photos").absolutePath)
        sync = OfflineRecipeSync(
            source = source,
            dao = db.offlineRecipeDao(),
            photos = photos,
            settings = settings,
            freshness = Freshness(db.cacheMetadataDao()),
            state = OfflineSyncState(),
        )
    }

    @AfterTest
    fun tearDown() {
        db.close()
        tempDir.deleteRecursively()
    }

    private fun keep(keep: OfflineKeep, photos: OfflinePhotos = OfflinePhotos.Full) {
        settings.current.value = DeviceSettings(offline = OfflineSettings(keep = keep, photos = photos))
    }

    private suspend fun rows() = db.offlineRecipeDao().getAll().associateBy { it.recipeId }

    @Test
    fun onlyWhatIOpenKeepsNothing() = runTest {
        keep(OfflineKeep.OnlyOpened)
        source.server = listOf("a", "b")
        assertThat(sync.sync()).isTrue()
        assertThat(rows()).isEmpty()
        assertThat(source.detailCalls).isEmpty()
    }

    @Test
    fun allDownloadsEveryServerRecipeWithItsPhoto() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a", "b")

        sync.sync()

        val rows = rows()
        assertThat(rows.keys).containsExactlyInAnyOrder("a", "b")
        assertThat(rows.getValue("a").status).isEqualTo(OfflineRecipeStatus.Saved.name)
        assertThat(rows.getValue("a").textBytes).isEqualTo(TEXT_BYTES)
        assertThat(rows.getValue("a").photoBytes).isEqualTo(PHOTO.size.toLong())
        assertThat(rows.getValue("a").photoVariant).isEqualTo(OfflinePhotos.Full.name)
        assertThat(photos.pathFor("a")).isNotNull()
        assertThat(db.cacheMetadataDao().get(CacheKeys.OFFLINE_SYNC)).isNotNull()
    }

    @Test
    fun plannedAndFavoritesDownloadsWhatTheSourcePlansMinusExclusions() = runTest {
        keep(OfflineKeep.PlannedAndFavorites)
        source.planned = setOf("p", "f", "x")
        sync.remove("x")

        sync.sync()

        assertThat(rows().keys).containsExactlyInAnyOrder("p", "f")
    }

    @Test
    fun aSecondRunSkipsRecipesThatHaveNotChanged() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        sync.sync()
        source.detailCalls.clear()
        source.photoCalls.clear()

        sync.sync()

        assertThat(source.detailCalls).isEmpty()
        assertThat(source.photoCalls).isEmpty()
    }

    @Test
    fun aRecipeChangedOnTheServerDownloadsAgain() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        sync.sync()
        source.detailCalls.clear()
        source.updatedAt = Clock.System.now() + 1.days

        sync.sync()

        assertThat(source.detailCalls).containsExactly("a")
    }

    @Test
    fun switchingToSmallerPhotosDownloadsThePhotoAgainButNotTheText() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        sync.sync()
        source.detailCalls.clear()

        keep(OfflineKeep.All, OfflinePhotos.Smaller)
        sync.sync()

        assertThat(source.detailCalls).isEmpty()
        assertThat(source.photoCalls.last()).isEqualTo("a" to OfflinePhotos.Smaller)
        assertThat(rows().getValue("a").photoVariant).isEqualTo(OfflinePhotos.Smaller.name)
    }

    @Test
    fun noPhotosDeletesThePhotoFilesAndKeepsTheText() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        sync.sync()

        keep(OfflineKeep.All, OfflinePhotos.None)
        sync.sync()

        val row = rows().getValue("a")
        assertThat(row.status).isEqualTo(OfflineRecipeStatus.Saved.name)
        assertThat(row.photoBytes).isEqualTo(0L)
        assertThat(row.photoVariant).isNull()
        assertThat(photos.pathFor("a")).isNull()
    }

    @Test
    fun recipesNoLongerWantedAreDeleted() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a", "b")
        sync.sync()

        keep(OfflineKeep.OnlyOpened)
        sync.sync()

        assertThat(rows()).isEmpty()
        assertThat(photos.pathFor("a")).isNull()
    }

    @Test
    fun aFailedDownloadIsMarkedAndTheRestContinue() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a", "b")
        source.failingDetails = setOf("a")

        sync.sync()

        assertThat(rows().getValue("a").status).isEqualTo(OfflineRecipeStatus.Failed.name)
        assertThat(rows().getValue("b").status).isEqualTo(OfflineRecipeStatus.Saved.name)
    }

    @Test
    fun aRecipeWithoutAPhotoIsSavedWithoutOne() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        source.noPhoto = setOf("a")

        sync.sync()

        val row = rows().getValue("a")
        assertThat(row.status).isEqualTo(OfflineRecipeStatus.Saved.name)
        assertThat(row.photoBytes).isEqualTo(0L)
        // Not downloaded again on every run.
        source.photoCalls.clear()
        sync.sync()
        assertThat(source.photoCalls).isEmpty()
    }

    @Test
    fun aFullDeviceStopsTheRunAndIsRecorded() = runTest {
        val full = OfflinePhotoStoreThatFills(tempDir.resolve("full").absolutePath, after = 1)
        sync = OfflineRecipeSync(
            source, db.offlineRecipeDao(), full, settings, Freshness(db.cacheMetadataDao()), OfflineSyncState(),
        )
        keep(OfflineKeep.All)
        source.server = listOf("a", "b", "c")

        sync.sync()

        val statuses = rows().values.map { it.status to it.failure }
        assertThat(statuses.count { it.first == OfflineRecipeStatus.Saved.name }).isEqualTo(1)
        assertThat(statuses.count { it.second == OfflineRecipeSync.FAILURE_DEVICE_FULL }).isEqualTo(1)
        // The third was never tried.
        assertThat(statuses.count { it.first == OfflineRecipeStatus.Queued.name }).isEqualTo(1)
    }

    @Test
    fun whenTheServerCantBeReachedEverythingSavedStays() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        sync.sync()
        source.serverReachable = false

        assertThat(sync.sync()).isFalse()
        assertThat(rows().keys.toList()).containsExactly("a")
    }

    @Test
    fun signedOutNothingRuns() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        source.signedIn = false

        assertThat(sync.sync()).isFalse()
        assertThat(rows()).isEmpty()
    }

    @Test
    fun removingOneExcludesItFromLaterSyncs() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a", "b")
        sync.sync()

        sync.remove("a")
        sync.sync()

        assertThat(rows().keys.toList()).containsExactly("b")
        assertThat(photos.pathFor("a")).isNull()
    }

    @Test
    fun openingAnExcludedRecipeLetsSyncsKeepItAgain() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        sync.remove("a")
        db.offlineRecipeDao().include("a")

        sync.sync()

        assertThat(rows().keys.toList()).containsExactly("a")
    }

    @Test
    fun removeAllDeletesRowsAndFiles() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        sync.sync()

        sync.removeAll()

        assertThat(rows()).isEmpty()
        assertThat(photos.pathFor("a")).isNull()
        assertThat(tempDir.resolve("photos").listFiles().orEmpty().toList()).isEmpty()
    }

    @Test
    fun theStoreFindsPhotosLeftOnDiskByAnEarlierRun() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        sync.sync()

        val reopened = OfflinePhotoStore(tempDir.resolve("photos").absolutePath)
        reopened.load()

        assertThat(reopened.pathFor("a")).isNotNull()
    }

    @Test
    fun aReplacedPhotoIsDownloadedAgainAndTheOldFileDeleted() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        source.photoKeys = mapOf("a" to "old1")
        sync.sync()
        source.detailCalls.clear()
        source.photoCalls.clear()

        source.photoKeys = mapOf("a" to "new1")
        // Until the sync, the saved photo isn't shown for the new one.
        assertThat(photos.pathForUrl(imageUrl("a", "new1"))).isNull()
        assertThat(photos.pathForUrl(imageUrl("a", "old1"))).isNotNull()
        sync.sync()

        assertThat(source.detailCalls).isEmpty()
        assertThat(source.photoCalls.map { it.first }).containsExactly("a")
        assertThat(photos.pathForUrl(imageUrl("a", "new1"))).isNotNull()
        assertThat(tempDir.resolve("photos").list().orEmpty().toList()).containsExactly("a~new1.webp")
    }

    @Test
    fun aPhotoSavedBeforeKeysWereKeptIsShownUntilTheSyncReplacesIt() = runTest {
        keep(OfflineKeep.All)
        source.server = listOf("a")
        sync.sync()
        assertThat(tempDir.resolve("photos").list().orEmpty().toList()).containsExactly("a.webp")

        source.photoKeys = mapOf("a" to "key1")
        assertThat(photos.pathForUrl(imageUrl("a", "key1"))).isNotNull()
        sync.sync()

        assertThat(tempDir.resolve("photos").list().orEmpty().toList()).containsExactly("a~key1.webp")
    }

    private fun imageUrl(id: String, key: String) = recipeImageUrl("https://m.example", id, key)

    private class OfflinePhotoStoreThatFills(directory: String, private val after: Int) :
        OfflinePhotoStore(directory) {
        private var writes = 0
        override suspend fun write(recipeId: String, bytes: ByteArray, key: String?): Long {
            if (writes++ >= after) throw DeviceFullException(IOException("No space left on device"))
            return super.write(recipeId, bytes, key)
        }
    }

    private class FakeOfflineSource : OfflineSource {
        var signedIn = true
        var serverReachable = true
        var server: List<String> = emptyList()
        var updatedAt: Instant = Instant.fromEpochMilliseconds(0)
        var planned: Set<String> = emptySet()
        var failingDetails: Set<String> = emptySet()
        var noPhoto: Set<String> = emptySet()
        var photoKeys: Map<String, String> = emptyMap()
        val detailCalls = mutableListOf<String>()
        val photoCalls = mutableListOf<Pair<String, OfflinePhotos>>()

        override suspend fun signedIn() = signedIn

        override suspend fun serverRecipes(): Either<Unit, List<ServerRecipe>> =
            if (serverReachable) server.map { ServerRecipe(it, updatedAt) }.right() else Unit.left()

        override suspend fun serverRecipeCount(): Either<Unit, Int> = server.size.right()

        override suspend fun plannedAndFavorites(refresh: Boolean): Set<String> = planned

        override suspend fun downloadDetails(recipeId: String): Either<Unit, Long> {
            detailCalls += recipeId
            return if (recipeId in failingDetails) Unit.left() else TEXT_BYTES.right()
        }

        override suspend fun photoKey(recipeId: String): String? = photoKeys[recipeId]

        override suspend fun downloadPhoto(recipeId: String, size: OfflinePhotos): Either<Unit, ByteArray?> {
            photoCalls += recipeId to size
            return if (recipeId in noPhoto) null.right() else PHOTO.right()
        }
    }

    private companion object {
        const val TEXT_BYTES = 12_345L
        val PHOTO = ByteArray(2_048) { it.toByte() }
    }
}
