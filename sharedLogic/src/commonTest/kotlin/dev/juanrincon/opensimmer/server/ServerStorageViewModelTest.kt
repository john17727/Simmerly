package dev.juanrincon.opensimmer.server

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.server.domain.CleanTarget
import dev.juanrincon.opensimmer.server.domain.ServerActionError
import dev.juanrincon.opensimmer.server.presentation.ServerStorageViewModel
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerStorageIntent
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerStorageSideEffect
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerStorageState
import dev.juanrincon.opensimmer.shoppinglists.awaitSideEffectSkippingStates
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private typealias StorageCtx = OrbitScopedTestContextInternal<
    ServerStorageState, ServerStorageState, ServerStorageSideEffect, ServerStorageViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class ServerStorageViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val maintenance = FakeServerMaintenanceRepository()
    private val server = FakeServerRepository()
    private val session = FakeSessionDataStore()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend StorageCtx.(ServerStorageViewModel) -> Unit) = runTest(dispatcher) {
        session.startSession("https://mealie.home.lan", "token", null, LoginMethod.Password)
        val viewModel = ServerStorageViewModel(maintenance, server, session)
        viewModel.testWithInternalState(this) {
            runOnCreate()
            block(viewModel)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun loadsTheReport() = test {
        val state = awaitStateMatching { !it.loading && it.report != null }
        assertThat(state.host).isEqualTo("mealie.home.lan")
        assertThat(state.canClean(CleanTarget.Images)).isTrue()
        assertThat(state.amount(CleanTarget.Temp)).isEqualTo(12 * MB)
    }

    @Test
    fun aFailedLoadCanBeRetried() = test { viewModel ->
        maintenance.storageError = ServerActionError.Offline
        viewModel.onEvent(ServerStorageIntent.RetryClicked)
        // The first load already succeeded; make it fail, then succeed again.
        awaitStateMatching { it.loadError == ServerActionError.Offline }
        maintenance.storageError = null
        viewModel.onEvent(ServerStorageIntent.RetryClicked)
        assertThat(awaitStateMatching { !it.loading && it.loadError == null }.report).isEqualTo(aReport())
    }

    @Test
    fun nothingIsCleanedUntilConfirmed() = test { viewModel ->
        awaitStateMatching { it.report != null }
        viewModel.onEvent(ServerStorageIntent.CleanClicked(CleanTarget.Images))
        awaitStateMatching { it.confirming == CleanTarget.Images }
        viewModel.onEvent(ServerStorageIntent.CleanCancelled)
        awaitStateMatching { it.confirming == null }

        assertThat(maintenance.calls.filter { it.startsWith("clean") }).containsExactly()
    }

    @Test
    fun aConfirmedCleanupReportsWhatItFreed() = test { viewModel ->
        awaitStateMatching { it.report != null }
        // What the server reports once the images are gone.
        maintenance.reports = ArrayDeque(listOf(aReport(images = 0, recipes = 952 * MB)))
        viewModel.onEvent(ServerStorageIntent.CleanClicked(CleanTarget.Images))
        awaitStateMatching { it.confirming == CleanTarget.Images }
        viewModel.onEvent(ServerStorageIntent.CleanConfirmed)

        val effect = awaitSideEffectSkippingStates()
        assertThat(effect).isEqualTo(ServerStorageSideEffect.Cleaned(CleanTarget.Images, count = 37, freed = 28 * MB))
        assertThat(maintenance.calls).containsExactly("storage", "clean:Images", "storage")
        assertThat(viewModel.stateFlow.value.canClean(CleanTarget.Images)).isFalse()
        assertThat(server.refreshes).containsExactly(true)
    }

    @Test
    fun aFailedCleanupSaysWhyAndRetriesWithoutAsking() = test { viewModel ->
        val rejected = ServerActionError.Rejected(500, "storage is read-only")
        maintenance.cleanError = rejected
        awaitStateMatching { it.report != null }
        viewModel.onEvent(ServerStorageIntent.CleanClicked(CleanTarget.Temp))
        awaitStateMatching { it.confirming == CleanTarget.Temp }
        viewModel.onEvent(ServerStorageIntent.CleanConfirmed)
        assertThat(awaitSideEffectSkippingStates()).isEqualTo(ServerStorageSideEffect.CleanFailed(CleanTarget.Temp, rejected))

        maintenance.cleanError = null
        viewModel.onEvent(ServerStorageIntent.CleanRetried(CleanTarget.Temp))
        val effect = awaitSideEffectSkippingStates() as ServerStorageSideEffect.Cleaned
        assertThat(effect.target).isEqualTo(CleanTarget.Temp)
        assertThat(viewModel.stateFlow.value.cleaning).isNull()
    }

    @Test
    fun backUpFirstClosesTheDialogAndOpensBackups() = test { viewModel ->
        awaitStateMatching { it.report != null }
        viewModel.onEvent(ServerStorageIntent.CleanClicked(CleanTarget.Images))
        awaitStateMatching { it.confirming != null }
        viewModel.onEvent(ServerStorageIntent.BackUpFirstClicked)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(ServerStorageSideEffect.OpenBackups)
        assertThat(viewModel.stateFlow.value.confirming).isNull()
        assertThat(maintenance.calls.filter { it.startsWith("clean") }).containsExactly()
    }
}
