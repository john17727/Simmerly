package dev.juanrincon.opensimmer.recipes.imports

import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.profile.FakeGroupRepository
import dev.juanrincon.opensimmer.profile.FakeProfileRepository
import dev.juanrincon.opensimmer.profile.domain.AiSettings
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportReport
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.presentation.ImportHubViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.ImportReportViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportHubIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportReportIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ImportHubAndReportTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val importer = FakeRecipeImporter()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theHubOffersPhotosOnlyWithAPhotoProvider() = runTest(dispatcher) {
        val group = FakeGroupRepository()
        val viewModel = ImportHubViewModel(importer, group, FakeProfileRepository())
        backgroundScope.launch { viewModel.stateFlow.collect {} }

        assertThat(viewModel.stateFlow.first { it.ai.loaded }.ai.canReadPhotos).isTrue()

        group.ai = AiSettings(main = "openai")
        val ai = viewModel.stateFlow.first { !it.ai.canReadPhotos }.ai
        assertThat(ai.enabled).isTrue()
        assertThat(ai.canSetUp).isFalse()
    }

    @Test
    fun cardsCanBeDismissedAndComingBackSendsWaitingLinks() = runTest(dispatcher) {
        val id = importer.put(ImportSource.Link("https://a.example/x"), ImportPhase.Failed(ImportError.Lost))
        val viewModel = ImportHubViewModel(importer, FakeGroupRepository(), FakeProfileRepository())
        backgroundScope.launch { viewModel.stateFlow.collect {} }
        viewModel.stateFlow.first { it.jobs.isNotEmpty() }

        viewModel.onEvent(ImportHubIntent.Dismissed(id))
        assertThat(viewModel.stateFlow.first { it.jobs.isEmpty() }.jobs).isEmpty()
        viewModel.onEvent(ImportHubIntent.Resumed)
        assertThat(importer.waitingSends).isEqualTo(1)
    }

    @Test
    fun resultsCanBeReloadedAndAFailedLinkIsRetriedOnce() = runTest(dispatcher) {
        importer.reportResult = ImportError.Unreachable.left()
        val viewModel = ImportReportViewModel("rep", importer)
        backgroundScope.launch { viewModel.stateFlow.collect {} }
        viewModel.stateFlow.first { it.error == ImportError.Unreachable }

        val report = ImportReport("rep", null, false, emptyList())
        importer.reportResult = report.right()
        viewModel.onEvent(ImportReportIntent.Reload)
        assertThat(viewModel.stateFlow.first { it.report != null }.report).isEqualTo(report)

        repeat(2) { viewModel.onEvent(ImportReportIntent.TryAgain("https://b.example/y")) }
        viewModel.stateFlow.first { it.retried.isNotEmpty() }
        assertThat(importer.imported).containsExactly(ImportSource.Link("https://b.example/y"))
    }
}
