package dev.juanrincon.opensimmer.server

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeAuthRepository
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.server.domain.ServerActionError
import dev.juanrincon.opensimmer.server.presentation.ServerBackupsViewModel
import dev.juanrincon.opensimmer.server.presentation.orbit.BackupAction
import dev.juanrincon.opensimmer.server.presentation.orbit.RestoreFlow
import dev.juanrincon.opensimmer.server.presentation.orbit.RestoreStep
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerBackupsIntent
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerBackupsSideEffect
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerBackupsState
import dev.juanrincon.opensimmer.shoppinglists.awaitSideEffectSkippingStates
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.Buffer
import kotlinx.io.readString
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private typealias BackupsCtx = OrbitScopedTestContextInternal<
    ServerBackupsState, ServerBackupsState, ServerBackupsSideEffect, ServerBackupsViewModel>

/** Restore and delete only ever run against [FakeServerMaintenanceRepository]. */
@OptIn(ExperimentalCoroutinesApi::class)
class ServerBackupsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val maintenance = FakeServerMaintenanceRepository()
    private val server = FakeServerRepository()
    private val auth = FakeAuthRepository()
    private val session = FakeSessionDataStore()
    private val dec12 = aBackup("mealie_2026.12.12.zip", 12)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend BackupsCtx.(ServerBackupsViewModel) -> Unit) = runTest(dispatcher) {
        session.startSession("https://mealie.home.lan", "token", null, LoginMethod.Password)
        val viewModel = ServerBackupsViewModel(maintenance, server, auth, session)
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { !it.loading }
            block(viewModel)
            cancelAndIgnoreRemainingItems()
        }
    }

    private suspend fun BackupsCtx.confirmRestore(viewModel: ServerBackupsViewModel, backUpFirst: Boolean) {
        viewModel.onEvent(ServerBackupsIntent.RestoreClicked(dec12))
        // On by default: only a change to off makes a new state.
        awaitStateMatching { it.restore is RestoreFlow.Confirm }
        if (!backUpFirst) {
            viewModel.onEvent(ServerBackupsIntent.BackUpFirstToggled(false))
            awaitStateMatching { (it.restore as? RestoreFlow.Confirm)?.backUpFirst == false }
        }
        viewModel.onEvent(ServerBackupsIntent.RestoreConfirmed)
    }

    @Test
    fun listsNewestFirst() = test { viewModel ->
        assertThat(viewModel.stateFlow.value.backups.map { it.name })
            .containsExactly("mealie_2026.12.14.zip", "mealie_2026.12.12.zip")
    }

    @Test
    fun anEmptyServerSaysSo() = runTest(dispatcher) {
        maintenance.backups.clear()
        val viewModel = ServerBackupsViewModel(maintenance, server, auth, session)
        viewModel.testWithInternalState(this) {
            runOnCreate()
            assertThat(awaitStateMatching { !it.loading }.isEmpty).isTrue()
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun aNewBackupIsMarkedAndOffered() = test { viewModel ->
        viewModel.onEvent(ServerBackupsIntent.CreateClicked)

        val effect = awaitSideEffectSkippingStates() as ServerBackupsSideEffect.Created
        val state = viewModel.stateFlow.value
        assertThat(state.creating).isFalse()
        assertThat(state.backups.first().name).isEqualTo(effect.backup!!.name)
        assertThat(state.created).isEqualTo(setOf(effect.backup.name))
        assertThat(server.refreshes).containsExactly(true)
    }

    @Test
    fun aFailedBackupSaysWhy() = test { viewModel ->
        maintenance.createError = ServerActionError.Unreachable
        viewModel.onEvent(ServerBackupsIntent.CreateClicked)

        assertThat(awaitSideEffectSkippingStates())
            .isEqualTo(ServerBackupsSideEffect.Failed(BackupAction.Create, ServerActionError.Unreachable))
        assertThat(viewModel.stateFlow.value.creating).isFalse()
    }

    @Test
    fun aDownloadWritesToTheChosenFile() = test { viewModel ->
        val file = Buffer()
        viewModel.onEvent(ServerBackupsIntent.DownloadTo(dec12) { file })

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(ServerBackupsSideEffect.Downloaded(dec12))
        assertThat(file.readString()).isEqualTo("mealie_2026.12.12.zip")
        assertThat(viewModel.stateFlow.value.downloading).isNull()
    }

    @Test
    fun aFileThatCantBeOpenedFailsTheDownload() = test { viewModel ->
        viewModel.onEvent(ServerBackupsIntent.DownloadTo(dec12) { error("read-only") })

        val effect = awaitSideEffectSkippingStates() as ServerBackupsSideEffect.Failed
        assertThat(effect.action).isEqualTo(BackupAction.Download)
        assertThat(maintenance.calls).containsExactly("backups")
    }

    @Test
    fun anUploadIsAddedToTheList() = test { viewModel ->
        viewModel.onEvent(ServerBackupsIntent.UploadPicked("old.zip", 10) { Buffer() })

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(ServerBackupsSideEffect.Uploaded("old.zip"))
        assertThat(viewModel.stateFlow.value.backups.map { it.name }).containsExactly(
            "mealie_2026.12.14.zip", "mealie_2026.12.12.zip", "old.zip",
        )
    }

    @Test
    fun deletingAsksFirst() = test { viewModel ->
        viewModel.onEvent(ServerBackupsIntent.DeleteClicked(dec12))
        awaitStateMatching { it.delete != null }
        viewModel.onEvent(ServerBackupsIntent.DeleteCancelled)
        awaitStateMatching { it.delete == null }
        assertThat(maintenance.calls.filter { it.startsWith("delete") }).containsExactly()

        viewModel.onEvent(ServerBackupsIntent.DeleteClicked(dec12))
        awaitStateMatching { it.delete != null }
        viewModel.onEvent(ServerBackupsIntent.DeleteConfirmed)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(ServerBackupsSideEffect.Deleted(dec12))
        assertThat(viewModel.stateFlow.value.backups.map { it.name }).containsExactly("mealie_2026.12.14.zip")
    }

    @Test
    fun restoreBacksUpFirstByDefaultThenRestoresThenSignsOut() = test { viewModel ->
        viewModel.onEvent(ServerBackupsIntent.RestoreClicked(dec12))
        assertThat((awaitStateMatching { it.restore != null }.restore as RestoreFlow.Confirm).backUpFirst).isTrue()
        viewModel.onEvent(ServerBackupsIntent.RestoreConfirmed)

        val running = awaitStateMatching { (it.restore as? RestoreFlow.Running)?.current == RestoreStep.SignOut }
        assertThat((running.restore as RestoreFlow.Running).steps)
            .containsExactly(RestoreStep.BackUp, RestoreStep.Restore, RestoreStep.SignOut)
        assertThat(maintenance.calls).containsExactly("backups", "create", "restore:mealie_2026.12.12.zip")
        assertThat(auth.logoutCallCount).isEqualTo(1)
    }

    @Test
    fun restoreWithoutABackupSkipsThatStep() = test { viewModel ->
        confirmRestore(viewModel, backUpFirst = false)

        awaitStateMatching { (it.restore as? RestoreFlow.Running)?.current == RestoreStep.SignOut }
        assertThat(maintenance.calls).containsExactly("backups", "restore:mealie_2026.12.12.zip")
        assertThat(auth.logoutCallCount).isEqualTo(1)
    }

    @Test
    fun aFailedBackupStopsBeforeAnythingIsReplaced() = test { viewModel ->
        maintenance.createError = ServerActionError.Rejected(500, null)
        confirmRestore(viewModel, backUpFirst = true)

        val failed = awaitStateMatching { it.restore is RestoreFlow.Failed }.restore as RestoreFlow.Failed
        assertThat(failed.failedAt).isEqualTo(RestoreStep.BackUp)
        assertThat(failed.safety).isNull()
        assertThat(maintenance.calls.filter { it.startsWith("restore") }).containsExactly()
        assertThat(auth.logoutCallCount).isEqualTo(0)
    }

    @Test
    fun aFailedRestoreStaysSignedInAndOffersTheSafetyBackup() = test { viewModel ->
        maintenance.restoreError = ServerActionError.Rejected(500, "Internal Server Error")
        confirmRestore(viewModel, backUpFirst = true)

        val failed = awaitStateMatching { it.restore is RestoreFlow.Failed }.restore as RestoreFlow.Failed
        assertThat(failed.failedAt).isEqualTo(RestoreStep.Restore)
        assertThat(failed.error).isEqualTo(ServerActionError.Rejected(500, "Internal Server Error"))
        val safety = failed.safety!!
        assertThat(auth.logoutCallCount).isEqualTo(0)

        // Putting the safety backup back doesn't back up the half-restored data first.
        viewModel.onEvent(ServerBackupsIntent.RestoreClicked(safety))
        val confirm = awaitStateMatching { it.restore is RestoreFlow.Confirm }.restore as RestoreFlow.Confirm
        assertThat(confirm.backUpFirst).isFalse()
    }

    @Test
    fun aRunningRestoreCantBeDismissed() = test { viewModel ->
        auth.shouldDelayLogout = true
        confirmRestore(viewModel, backUpFirst = false)
        awaitStateMatching { (it.restore as? RestoreFlow.Running)?.current == RestoreStep.SignOut }

        viewModel.onEvent(ServerBackupsIntent.RestoreDismissed)
        viewModel.onEvent(ServerBackupsIntent.CreateClicked)
        assertThat(viewModel.stateFlow.value.restore is RestoreFlow.Running).isTrue()
        assertThat(maintenance.calls.filter { it == "create" }).containsExactly()
        auth.releaseLogout()
    }
}
