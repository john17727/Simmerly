package dev.juanrincon.opensimmer.recipes.imports

import androidx.lifecycle.SavedStateHandle
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.profile.FakeProfileRepository
import dev.juanrincon.opensimmer.recipes.imports.domain.ExistingRecipe
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportedRecipe
import dev.juanrincon.opensimmer.recipes.imports.presentation.ShareImportViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportArgs
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportState
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportStep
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
import kotlin.time.Instant

private typealias ShareCtx =
    OrbitScopedTestContextInternal<ShareImportState, ShareImportState, Nothing, ShareImportViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class ShareImportViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val importer = FakeRecipeImporter()
    private val session = FakeSessionDataStore()
    private val preferences = FakeImportPreferences()
    private val saved = SavedStateHandle()
    private val url = "https://example.com/soup"
    private val soup = ImportedRecipe("r1", "Soup", "")

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun test(
        text: String? = url,
        signedIn: Boolean = true,
        block: suspend ShareCtx.(ShareImportViewModel) -> Unit,
    ) = runTest(dispatcher) {
        session.setServerAddress("https://recipes.example.com/")
        if (signedIn) session.setToken("token")
        val viewModel = ShareImportViewModel(
            ShareImportArgs(text, " Soup | Example "), importer, session, FakeProfileRepository(), preferences, saved,
        )
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.signedIn == signedIn }
            block(viewModel)
            cancelAndIgnoreRemainingItems()
        }
    }

    private suspend fun ShareCtx.import(viewModel: ShareImportViewModel): String {
        viewModel.onEvent(ShareImportIntent.ImportClicked)
        awaitStateMatching { it.step is ShareImportStep.Importing }
        return importer.jobs.value.first().id
    }

    @Test
    fun theLinkIsFoundInWhatWasSharedAndNothingIsSentYet() = test("Look at this! $url.") { viewModel ->
        val state = viewModel.stateFlow.value
        assertThat(state.url).isEqualTo(url)
        assertThat(state.title).isEqualTo("Soup | Example")
        assertThat(state.server).isEqualTo("recipes.example.com")
        assertThat(importer.imported).isEmpty()
    }

    @Test
    fun textWithoutALinkCannotBeImported() = test("just words") { viewModel ->
        assertThat(viewModel.stateFlow.value.url).isNull()
        viewModel.onEvent(ShareImportIntent.ImportClicked)
        assertThat(importer.imported).isEmpty()
    }

    @Test
    fun nothingIsImportedWhileSignedOut() = test(signedIn = false) { viewModel ->
        viewModel.onEvent(ShareImportIntent.ImportClicked)
        assertThat(importer.imported).isEmpty()
    }

    @Test
    fun oneSwitchBringsBothTagsAndCategories() = test { viewModel ->
        viewModel.onEvent(ShareImportIntent.OrganizersToggled)
        assertThat(awaitStateMatching { it.options.includeTags }.options.includeCategories).isTrue()
        import(viewModel)
        assertThat(importer.imported)
            .containsExactly(ImportSource.Link(url, includeTags = true, includeCategories = true))
    }

    @Test
    fun aRecipeSeenHereIsNotAnnouncedAgainInTheApp() = test { viewModel ->
        val id = import(viewModel)
        importer.move(id, ImportPhase.Done(soup))
        assertThat(awaitStateMatching { it.step is ShareImportStep.Done }.step).isEqualTo(ShareImportStep.Done(soup))
        assertThat(importer.dismissed).containsExactly(id)
    }

    @Test
    fun aFailedImportStaysInTheAppForItsOtherWaysIn() = test { viewModel ->
        val id = import(viewModel)
        importer.move(id, ImportPhase.Failed(ImportError.NoRecipe))
        assertThat(awaitStateMatching { it.step is ShareImportStep.Failed }.step)
            .isEqualTo(ShareImportStep.Failed(id, ImportError.NoRecipe))
        assertThat(importer.dismissed).isEmpty()
    }

    @Test
    fun withoutTheServerTheLinkIsKeptForLater() = test { viewModel ->
        val id = import(viewModel)
        importer.move(id, ImportPhase.Failed(ImportError.Unreachable))
        awaitStateMatching { it.step == ShareImportStep.SavedForLater }
        assertThat(importer.savedForLater).containsExactly(ImportSource.Link(url))
        assertThat(importer.dismissed).containsExactly(id)
        assertThat(importer.jobs.value.map { it.phase }).containsExactly(ImportPhase.Waiting)
    }

    @Test
    fun aSheetBroughtBackAfterSendingFollowsTheSameImport() {
        val id = importer.put(ImportSource.Link(url), ImportPhase.Reconnecting)
        saved["job"] = id
        test { viewModel ->
            viewModel.onEvent(ShareImportIntent.ImportClicked)
            assertThat(importer.imported).isEmpty()
            importer.move(id, ImportPhase.Done(soup))
            awaitStateMatching { it.step == ShareImportStep.Done(soup) }
        }
    }

    @Test
    fun aRecipeAlreadySavedIsPointedOut() {
        val existing = ExistingRecipe("r1", "Soup", "", Instant.fromEpochSeconds(0))
        importer.existing[url] = existing
        test { viewModel -> assertThat(viewModel.stateFlow.value.existing).isEqualTo(existing) }
    }
}
