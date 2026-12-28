package dev.juanrincon.opensimmer.recipes.imports

import androidx.lifecycle.SavedStateHandle
import arrow.core.left
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.profile.FakeGroupRepository
import dev.juanrincon.opensimmer.profile.FakeProfileRepository
import dev.juanrincon.opensimmer.profile.domain.AiSettings
import dev.juanrincon.opensimmer.recipes.FakeOrganizerRepository
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.recipes.imports.domain.ExistingRecipe
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportDrop
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportFile
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportedRecipe
import dev.juanrincon.opensimmer.recipes.imports.presentation.RecipeImportViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportSwitch
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportSideEffect
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportState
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
import kotlin.time.Instant

private typealias ImportCtx = OrbitScopedTestContextInternal<
    RecipeImportState, RecipeImportState, RecipeImportSideEffect, RecipeImportViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeImportViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val importer = FakeRecipeImporter()
    private val group = FakeGroupRepository()
    private val preferences = FakeImportPreferences()
    private val saved = SavedStateHandle()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun test(
        args: RecipeImportArgs = RecipeImportArgs(ImportWay.Link),
        block: suspend ImportCtx.(RecipeImportViewModel) -> Unit,
    ) = runTest(dispatcher) {
        val viewModel = RecipeImportViewModel(
            args, importer, group, FakeProfileRepository(), FakeOrganizerRepository(), preferences, saved,
            duplicateCheckMillis = 100, onlineCheckMillis = 1_000,
        )
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.ai.loaded && it.tagOptions.isNotEmpty() && it.categoryOptions.isNotEmpty() }
            block(viewModel)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun aLinkIsSentWithTheRememberedSwitchesAndOpensItsRecipe() = test { viewModel ->
        viewModel.onEvent(RecipeImportIntent.SwitchToggled(ImportSwitch.Tags))
        awaitStateMatching { it.options.includeTags }
        viewModel.onEvent(RecipeImportIntent.UrlChanged("example.com/soup"))
        assertThat(awaitStateMatching { it.url.isNotEmpty() }.canImport).isTrue()

        viewModel.onEvent(RecipeImportIntent.ImportClicked)
        val job = awaitStateMatching { it.job != null }.job!!
        assertThat(importer.imported).containsExactly(ImportSource.Link("https://example.com/soup", includeTags = true))

        importer.move(job.id, ImportPhase.Done(ImportedRecipe("r1", "Soup", "")))
        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeImportSideEffect.Imported("r1"))
        // Its card would only repeat what the recipe's own page says.
        assertThat(importer.dismissed).containsExactly(job.id)
    }

    @Test
    fun whatWasDroppedOnTheWindowOpensFilledInAndIsNotSent() = test(
        RecipeImportArgs(ImportWay.Photos, drop = ImportDrop.Photos(listOf(ImportFile("a.jpg", ByteArray(1)))))
    ) { viewModel ->
        assertThat(viewModel.stateFlow.value.photos.map { it.key }).containsExactly(0L)
        assertThat(importer.imported).isEmpty()

        // Later photos can't share a key with the dropped one.
        viewModel.onEvent(RecipeImportIntent.PhotosAdded(listOf(ImportFile("b.jpg", ByteArray(1)))))
        assertThat(awaitStateMatching { it.photos.size == 2 }.photos.map { it.key }).containsExactly(0L, 1L)
    }

    @Test
    fun aDropOnAnOpenFormMovesToItsWayInAndKeepsWhatWasTyped() = test { viewModel ->
        viewModel.onEvent(RecipeImportIntent.UrlChanged("https://example.com/soup"))
        viewModel.onEvent(RecipeImportIntent.Dropped(ImportDrop.Document(ImportFile("curries.pdf", ByteArray(1)))))
        val file = awaitStateMatching { it.way == ImportWay.File }
        assertThat(file.file?.name).isEqualTo("curries.pdf")
        assertThat(file.url).isEqualTo("https://example.com/soup")

        viewModel.onEvent(RecipeImportIntent.FileRemoved)
        assertThat(awaitStateMatching { it.file == null }.canImport).isFalse()
    }

    @Test
    fun aLinkDroppedOnTheListOfLinksJoinsIt() = test(RecipeImportArgs(ImportWay.Several)) { viewModel ->
        viewModel.onEvent(RecipeImportIntent.LinksChanged("https://example.com/soup\n"))
        viewModel.onEvent(RecipeImportIntent.Dropped(ImportDrop.Link("https://example.com/stew")))
        val state = awaitStateMatching { it.parsedLinks.size == 2 }
        assertThat(state.way).isEqualTo(ImportWay.Several)
        assertThat(state.links).isEqualTo("https://example.com/soup\nhttps://example.com/stew")
    }

    @Test
    fun aFailedLinkOffersOtherWaysInAndKeepsWhatWasTyped() = test { viewModel ->
        viewModel.onEvent(RecipeImportIntent.UrlChanged("https://example.com/soup"))
        viewModel.onEvent(RecipeImportIntent.ImportClicked)
        val job = awaitStateMatching { it.job != null }.job!!

        importer.move(job.id, ImportPhase.Failed(ImportError.NoRecipe))
        val failed = awaitStateMatching { it.error != null }
        assertThat(failed.showLinkFailure).isTrue()
        assertThat(failed.job).isNull()

        viewModel.onEvent(RecipeImportIntent.WayChanged(ImportWay.Text))
        val text = awaitStateMatching { it.way == ImportWay.Text }
        assertThat(text.error).isNull()
        assertThat(text.url).isEqualTo("https://example.com/soup")
    }

    @Test
    fun withoutAConnectionTheLinkIsKeptForLater() {
        importer.reachable = false
        test(RecipeImportArgs(ImportWay.Link, url = "https://example.com/soup")) { viewModel ->
            // Already offline by the time the setup is done, so there is no new state to wait for.
            val state = viewModel.stateFlow.value
            assertThat(state.isOffline).isTrue()
            assertThat(state.canImport).isFalse()

            viewModel.onEvent(RecipeImportIntent.SaveForLaterClicked)
            assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeImportSideEffect.Close)
            assertThat(importer.savedForLater).containsExactly(ImportSource.Link("https://example.com/soup"))
            // Ends the reconnect check, which would otherwise repeat forever in virtual time.
            importer.reachable = true
        }
    }

    @Test
    fun losingTheServerWhileSendingShowsTheOfflineFormUntilItIsBack() = test { viewModel ->
        viewModel.onEvent(RecipeImportIntent.UrlChanged("https://example.com/soup"))
        viewModel.onEvent(RecipeImportIntent.ImportClicked)
        val job = awaitStateMatching { it.job != null }.job!!

        importer.move(job.id, ImportPhase.Failed(ImportError.Unreachable))
        assertThat(awaitStateMatching { it.isOffline }.error).isNull()
        awaitStateMatching { !it.isOffline }
    }

    @Test
    fun aLinkAlreadySavedIsPointedOut() {
        val soup = ExistingRecipe("r1", "Soup", "", Instant.fromEpochSeconds(0))
        importer.existing["https://example.com/soup"] = soup
        test { viewModel ->
            viewModel.onEvent(RecipeImportIntent.UrlChanged("https://example.com/soup"))
            val state = awaitStateMatching { it.duplicate != null }
            assertThat(state.duplicate).isEqualTo(soup)
            // A second copy is still the user's to make.
            assertThat(state.canImport).isTrue()
        }
    }

    @Test
    fun savedLinksCanBeLeftOutOfAList() {
        importer.existing["https://a.example/x"] = ExistingRecipe("r1", "X", "", Instant.fromEpochSeconds(0))
        test(RecipeImportArgs(ImportWay.Several)) { viewModel ->
            viewModel.onEvent(RecipeImportIntent.LinksChanged("https://a.example/x\nhttps://b.example/y"))
            assertThat(awaitStateMatching { it.duplicates.isNotEmpty() }.duplicates.map { it.url })
                .containsExactly("https://a.example/x")

            viewModel.onEvent(RecipeImportIntent.LinkRemoved("https://a.example/x"))
            assertThat(awaitStateMatching { it.duplicates.isEmpty() }.links).isEqualTo("https://b.example/y")

            viewModel.onEvent(RecipeImportIntent.TagToggled(Organizer("t1", "Weeknight")))
            awaitStateMatching { it.tags.isNotEmpty() }
            viewModel.onEvent(RecipeImportIntent.ImportClicked)
            assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeImportSideEffect.Close)
            assertThat(importer.imported).containsExactly(
                ImportSource.Several(listOf("https://b.example/y"), tags = listOf(Organizer("t1", "Weeknight"))),
            )
        }
    }

    @Test
    fun aRefusedListKeepsTheFormOpen() {
        importer.severalResult = ImportError.NotAllowed.left()
        test(RecipeImportArgs(ImportWay.Several)) { viewModel ->
            viewModel.onEvent(RecipeImportIntent.LinksChanged("https://a.example/x"))
            viewModel.onEvent(RecipeImportIntent.ImportClicked)
            assertThat(awaitStateMatching { it.error != null }.error).isEqualTo(ImportError.NotAllowed)
        }
    }

    @Test
    fun wordsNeedAiButPageCodeDoesNot() {
        group.ai = AiSettings()
        test(RecipeImportArgs(ImportWay.Text)) { viewModel ->
            viewModel.onEvent(RecipeImportIntent.TextChanged("2 eggs, 1 cup of flour"))
            val words = awaitStateMatching { it.text.isNotEmpty() }
            assertThat(words.needsAi).isTrue()
            assertThat(words.canImport).isFalse()

            viewModel.onEvent(RecipeImportIntent.TextChanged("""{"@type":"Recipe"}"""))
            assertThat(awaitStateMatching { !it.needsAi }.canImport).isTrue()
            viewModel.onEvent(RecipeImportIntent.ImportClicked)
            awaitStateMatching { it.job != null }
            assertThat(importer.imported).containsExactly(ImportSource.Page("""{"@type":"Recipe"}"""))
        }
    }

    @Test
    fun photosAreReadInOrderWithTheNote() = test(RecipeImportArgs(ImportWay.Photos)) { viewModel ->
        val first = ImportFile("a.jpg", byteArrayOf(1))
        val second = ImportFile("b.jpg", byteArrayOf(2))
        viewModel.onEvent(RecipeImportIntent.PhotosAdded(listOf(first, second)))
        val photos = awaitStateMatching { it.photos.size == 2 }.photos
        viewModel.onEvent(RecipeImportIntent.PhotoRemoved(photos.first().key))
        awaitStateMatching { it.photos.size == 1 }
        viewModel.onEvent(RecipeImportIntent.NoteChanged(" Nana's "))
        viewModel.onEvent(RecipeImportIntent.ImportClicked)
        awaitStateMatching { it.job != null }

        assertThat(importer.imported).containsExactly(ImportSource.Ai(text = "Nana's", photos = listOf(second)))
    }

    @Test
    fun eachKindOfFileGoesItsOwnWay() = test(RecipeImportArgs(ImportWay.File)) { viewModel ->
        suspend fun sent(name: String): ImportSource {
            viewModel.onEvent(RecipeImportIntent.FilePicked(ImportFile(name, "<html>".encodeToByteArray())))
            awaitStateMatching { it.file?.name == name }
            viewModel.onEvent(RecipeImportIntent.ImportClicked)
            val job = awaitStateMatching { it.job != null }.job!!
            importer.move(job.id, ImportPhase.Failed(ImportError.NoRecipe))
            awaitStateMatching { it.job == null }
            return importer.imported.last()
        }
        assertThat(sent("export.zip")).isInstanceOf<ImportSource.Archive>()
        assertThat(sent("page.HTML")).isEqualTo(ImportSource.Page("<html>"))
        assertThat(sent("curry.pdf")).isInstanceOf<ImportSource.Ai>()
    }

    @Test
    fun hidingLeavesTheImportRunning() = test { viewModel ->
        viewModel.onEvent(RecipeImportIntent.UrlChanged("https://example.com/soup"))
        viewModel.onEvent(RecipeImportIntent.ImportClicked)
        awaitStateMatching { it.job != null }

        viewModel.onEvent(RecipeImportIntent.HideClicked)
        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeImportSideEffect.Close)
        assertThat(importer.dismissed).isEmpty()
        assertThat(importer.jobs.value.size).isEqualTo(1)
    }

    @Test
    fun aFailedCardOpensWithWhatWasSent() {
        val photo = ImportFile("a.jpg", byteArrayOf(1))
        val id = importer.put(ImportSource.Ai("Nana's", photos = listOf(photo)), ImportPhase.Failed(ImportError.NoRecipe))
        test(RecipeImportArgs(ImportWay.Link, jobId = id)) { viewModel ->
            val state = viewModel.stateFlow.value
            assertThat(state.way).isEqualTo(ImportWay.Photos)
            assertThat(state.note).isEqualTo("Nana's")
            assertThat(state.photos.map { it.file }).containsExactly(photo)
            assertThat(state.error).isEqualTo(ImportError.NoRecipe)
            assertThat(importer.dismissed).containsExactly(id)
        }
    }

    @Test
    fun importingAWaitingLinkByHandDoesNotSendItTwice() {
        val id = importer.put(ImportSource.Link("https://example.com/soup"), ImportPhase.Waiting)
        test(RecipeImportArgs(ImportWay.Link, jobId = id)) { viewModel ->
            assertThat(viewModel.stateFlow.value.url).isEqualTo("https://example.com/soup")
            viewModel.onEvent(RecipeImportIntent.ImportClicked)
            awaitStateMatching { it.job != null }
            assertThat(importer.dismissed).containsExactly(id)
            assertThat(importer.jobs.value.map { it.phase }).containsExactly(ImportPhase.Running())
        }
    }

    @Test
    fun typedTextSurvivesTheAppBeingClosedByTheSystem() {
        saved["way"] = "Text"
        saved["text"] = "2 eggs"
        test { viewModel ->
            assertThat(viewModel.stateFlow.value.way).isEqualTo(ImportWay.Text)
            assertThat(viewModel.stateFlow.value.text).isEqualTo("2 eggs")
            viewModel.onEvent(RecipeImportIntent.TextChanged("3 eggs"))
            assertThat(saved.get<String>("text")).isNotNull().isEqualTo("3 eggs")
        }
    }
}
