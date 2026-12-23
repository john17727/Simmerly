package dev.juanrincon.simmerly.recipes.edit

import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.simmerly.profile.FakeGroupRepository
import dev.juanrincon.simmerly.profile.FakeProfileRepository
import dev.juanrincon.simmerly.recipes.edit.domain.EditFood
import dev.juanrincon.simmerly.recipes.edit.domain.EditIngredient
import dev.juanrincon.simmerly.recipes.edit.domain.EditSubstitution
import dev.juanrincon.simmerly.recipes.edit.domain.FoodBook
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReader
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReading
import dev.juanrincon.simmerly.recipes.edit.domain.OrganizerKind
import dev.juanrincon.simmerly.recipes.edit.domain.ParsedLine
import dev.juanrincon.simmerly.recipes.edit.domain.PhotoEdit
import dev.juanrincon.simmerly.recipes.edit.domain.ReadLine
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditError
import dev.juanrincon.simmerly.recipes.edit.domain.SavedRecipe
import dev.juanrincon.simmerly.recipes.edit.presentation.RecipeEditViewModel
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckPhase
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.EditMessage
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditSideEffect
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditState
import dev.juanrincon.simmerly.shoppinglists.awaitSideEffectSkippingStates
import dev.juanrincon.simmerly.shoppinglists.awaitStateMatching
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState

private typealias EditCtx = OrbitScopedTestContextInternal<
    RecipeEditState, RecipeEditState, RecipeEditSideEffect, RecipeEditViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeEditViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val repository = FakeRecipeEditRepository()
    private val readers = FakeIngredientReaderPreference()
    private val group = FakeGroupRepository()
    private val profile = FakeProfileRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend EditCtx.(RecipeEditViewModel, TestScope) -> Unit) = runTest(dispatcher) {
        val viewModel = RecipeEditViewModel("recipe-1", repository, readers, group, profile, autosaveMillis = 100, onlineCheckMillis = 1_000)
        val scope = this
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { !it.isLoading }
            block(viewModel, scope)
            cancelAndIgnoreRemainingItems()
        }
    }

    private fun RecipeEditViewModel.state() = stateFlow.value

    @Test
    fun aNewIngredientSectionStartsWithoutAName() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.AddSection)

        val section = awaitStateMatching { it.draft.ingredients.last() is EditIngredient.Section }
            .draft.ingredients.last() as EditIngredient.Section
        assertThat(section.title).isEmpty()
    }

    @Test
    fun aStepSectionStaysOpenWhileItsHeadingIsEmpty() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.StepSectionToggled("s1"))
        val started = awaitStateMatching { it.draft.steps[0].isSection }.draft.steps[0]
        assertThat(started.title).isEmpty()

        viewModel.onEvent(RecipeEditIntent.StepTitleChanged("s1", "Sauce"))
        awaitStateMatching { it.draft.steps[0].title == "Sauce" }
        // Clearing the heading keeps the field there to type into.
        viewModel.onEvent(RecipeEditIntent.StepTitleChanged("s1", ""))
        assertThat(awaitStateMatching { it.draft.steps[0].title.isEmpty() }.draft.steps[0].isSection).isTrue()

        viewModel.onEvent(RecipeEditIntent.StepSectionToggled("s1"))
        assertThat(awaitStateMatching { !it.draft.steps[0].isSection }.draft.steps[0].title).isEmpty()
    }

    @Test
    fun aStepsOwnTitleIsSeparateFromItsSectionHeading() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.StepSummaryChanged("s1", "Roast"))
        val step = awaitStateMatching { it.draft.steps[0].summary == "Roast" }.draft.steps[0]
        assertThat(step.title).isEmpty()
        assertThat(step.isSection).isFalse()
    }

    @Test
    fun opensCleanAndAnEditMakesItDirty() = test { viewModel, _ ->
        assertThat(viewModel.state().isDirty).isFalse()
        assertThat(viewModel.state().canSave).isFalse()

        viewModel.onEvent(RecipeEditIntent.NameChanged("Better Chicken"))

        assertThat(awaitStateMatching { it.isDirty }.canSave).isTrue()
        // Typing back the old value is no change at all.
        viewModel.onEvent(RecipeEditIntent.NameChanged("Sheet Pan Chicken"))
        assertThat(awaitStateMatching { !it.isDirty }.canSave).isFalse()
    }

    @Test
    fun theDraftIsCopiedToTheDeviceAfterTypingStops() = test { viewModel, scope ->
        viewModel.onEvent(RecipeEditIntent.NameChanged("B"))
        viewModel.onEvent(RecipeEditIntent.NameChanged("Be"))
        viewModel.onEvent(RecipeEditIntent.NameChanged("Bet"))
        assertThat(repository.savedDrafts).isEmpty()

        scope.advanceTimeBy(150.milliseconds)

        assertThat(repository.savedDrafts.map { it.name }).containsExactly("Bet")
    }

    @Test
    fun aResumedDraftSaysSo() = runTest(dispatcher) {
        repository.openResult = repository.openResult.map { it.copy(draft = it.draft.copy(name = "Half done"), resumed = true) }
        val viewModel = RecipeEditViewModel("recipe-1", repository, readers, group, profile)
        viewModel.testWithInternalState(this) {
            runOnCreate()
            assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.ShowMessage(EditMessage.Resumed))
            assertThat(viewModel.state().isDirty).isTrue()
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun anEmptyNameStopsTheSave() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.NameChanged(" "))

        viewModel.onEvent(RecipeEditIntent.Save)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.ShowMessage(EditMessage.NameRequired))
        assertThat(viewModel.state().nameMissing).isTrue()
        assertThat(repository.saves).isEmpty()
    }

    @Test
    fun savingMakesTheSavedRecipeTheNewStartingPoint() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.NameChanged("Better Chicken"))

        viewModel.onEvent(RecipeEditIntent.Save)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.ShowMessage(EditMessage.Saved))
        assertThat(repository.saves.single().second).isFalse()
        assertThat(viewModel.state().isDirty).isFalse()
        assertThat(viewModel.state().original.name).isEqualTo("Better Chicken")
    }

    @Test
    fun aConflictAsksAndSaveAnywayForces() = test { viewModel, _ ->
        repository.saveResult = RecipeEditError.Conflict(null).left()
        viewModel.onEvent(RecipeEditIntent.NameChanged("Mine"))

        viewModel.onEvent(RecipeEditIntent.Save)
        assertThat(awaitStateMatching { it.conflict != null }.isSaving).isFalse()

        repository.saveResult = SavedRecipe("2026-12-21T10:00:00Z").right()
        viewModel.onEvent(RecipeEditIntent.SaveAnyway)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.ShowMessage(EditMessage.Saved))
        assertThat(repository.saves.map { it.second }).containsExactly(false, true)
        assertThat(viewModel.state().conflict).isNull()
    }

    @Test
    fun discardThrowsTheDraftAwayAndCloses() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.NameChanged("Mine"))

        viewModel.onEvent(RecipeEditIntent.Discard)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.Close)
        assertThat(repository.discarded).isEqualTo(1)
    }

    @Test
    fun discardingForTheLatestRefreshesTheRecipe() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.NameChanged("Mine"))

        viewModel.onEvent(RecipeEditIntent.DiscardForLatest)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.Close)
        assertThat(repository.discarded).isEqualTo(1)
        assertThat(repository.refreshed).containsExactly("recipe-1")
    }

    @Test
    fun offlineTurnsSaveOffUntilTheServerAnswers() = runTest(dispatcher) {
        repository.openResult = repository.openResult.map { it.copy(offline = true) }
        repository.online = false
        val viewModel = RecipeEditViewModel("recipe-1", repository, readers, group, profile, onlineCheckMillis = 1_000)
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { !it.isLoading }
            viewModel.onEvent(RecipeEditIntent.NameChanged("Mine"))
            assertThat(awaitStateMatching { it.isDirty }.canSave).isFalse()

            repository.online = true
            advanceTimeBy(1_100.milliseconds)

            assertThat(awaitStateMatching { !it.isOffline }.canSave).isTrue()
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun deletingAnIngredientUnlinksItAndUndoBringsItBack() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.OpenIngredient(0))
        viewModel.onEvent(RecipeEditIntent.DeleteIngredient)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.ShowMessage(EditMessage.IngredientDeleted))
        assertThat(viewModel.state().draft.ingredients.map { it.key }).containsExactly("rice")
        assertThat(viewModel.state().draft.steps.single().linkedKeys).isEmpty()

        viewModel.onEvent(RecipeEditIntent.Undo)

        assertThat(awaitStateMatching { !it.isDirty }.draft.ingredients.map { it.key }).containsExactly("pepper", "rice")
    }

    @Test
    fun pickingAFoodForPlainTextMakesItAnIngredient() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.OpenIngredient(1))
        viewModel.onEvent(RecipeEditIntent.EditingQuantityChanged("3"))
        viewModel.onEvent(RecipeEditIntent.EditingFoodPicked(EditFood("f2", "Rice")))
        viewModel.onEvent(RecipeEditIntent.CommitIngredient)

        val rice = awaitStateMatching { it.ingredientEditor == null && it.isDirty }.draft.ingredients[1] as EditIngredient.Item
        assertThat(rice.isPlainText).isFalse()
        assertThat(rice.key).isEqualTo("rice")
        assertThat(viewModel.state().draft.plainTextCount).isEqualTo(0)
    }

    @Test
    fun matchingReplacesPlainLinesInPlace() = test { viewModel, _ ->
        repository.parseResult = listOf(
            ParsedLine(
                input = "3 cups cooked rice",
                item = EditIngredient.Item(key = "parsed", quantity = "3", food = EditFood("f2", "Rice"), note = "cooked"),
                confidence = 0.95,
                newFood = false,
            )
        ).right()

        viewModel.onEvent(RecipeEditIntent.MatchPlainText)
        assertThat(awaitStateMatching { it.parseReview != null }.parseReview!!.rows.size).isEqualTo(1)
        viewModel.onEvent(RecipeEditIntent.ApplyParsed)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.ShowMessage(EditMessage.IngredientsMatched(1)))
        val rice = viewModel.state().draft.ingredients[1] as EditIngredient.Item
        assertThat(rice.key).isEqualTo("rice")
        assertThat(rice.food?.name).isEqualTo("Rice")
    }

    @Test
    fun aNewTagIsAddedOnceWhateverItsCase() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.OrganizerCreated(OrganizerKind.Tags, "Weeknight"))
        viewModel.onEvent(RecipeEditIntent.OrganizerCreated(OrganizerKind.Tags, "weeknight"))

        val tags = awaitStateMatching { it.isDirty }.draft.tags
        assertThat(tags.map { it.name to it.id }).containsExactly("Weeknight" to null)
    }

    @Test
    fun removingThePhotoCanBeUndone() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.PhotoRemoved)
        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.ShowMessage(EditMessage.PhotoRemoved))
        assertThat(viewModel.state().draft.photo).isEqualTo(PhotoEdit.Remove)

        viewModel.onEvent(RecipeEditIntent.Undo)

        assertThat(awaitStateMatching { !it.isDirty }.draft.photo).isEqualTo(PhotoEdit.Keep)
    }

    @Test
    fun aForbiddenSaveExplainsTheLock() = test { viewModel, _ ->
        repository.saveResult = RecipeEditError.Forbidden.left()
        viewModel.onEvent(RecipeEditIntent.NameChanged("Mine"))

        viewModel.onEvent(RecipeEditIntent.Save)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.ShowMessage(EditMessage.Forbidden))
        assertThat(viewModel.state().isDirty).isTrue()
        assertThat(viewModel.state().isSaving).isFalse()
        assertThat(viewModel.state().loadError).isNull()
        assertThat(viewModel.state().organizerOptions[OrganizerKind.Tags]).isNotNull()
    }

    // region Checking ingredients

    private fun unknownFood(name: String) = ReadLine(0.94, "1", null, EditFood(null, name), "")

    @Test
    fun plainTextIsReadCheckedAndPutBackInPlace() = test { viewModel, _ ->
        viewModel.onEvent(CheckIntent.ReadPlainText())
        val check = awaitStateMatching { it.check?.phase == CheckPhase.Ready }.check!!
        assertThat(check.lines.single().key).isEqualTo("rice")
        assertThat(repository.reads.single()).isEqualTo(listOf("3 cups cooked rice") to IngredientReader.Standard)

        viewModel.onEvent(CheckIntent.Apply)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.ShowMessage(EditMessage.IngredientsMatched(1)))
        assertThat(viewModel.state().check).isNull()
        assertThat(viewModel.state().draft.items.map { it.key }).containsExactly("pepper", "rice")
        assertThat(viewModel.state().draft.plainTextCount).isEqualTo(0)
    }

    @Test
    fun aFailedPasteCanBeAddedAsText() = test { viewModel, _ ->
        repository.read = { _, _ -> RecipeEditError.Failed.left() }
        viewModel.onEvent(CheckIntent.ReadPasted("2 tbsp butter\n\n  1 shallot "))
        awaitStateMatching { it.check?.phase == CheckPhase.Failed }

        viewModel.onEvent(CheckIntent.AddAsText)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(RecipeEditSideEffect.ShowMessage(EditMessage.IngredientsAdded(2)))
        assertThat(viewModel.state().draft.items.takeLast(2).map { it.raw }).containsExactly("2 tbsp butter", "1 shallot")
    }

    @Test
    fun anAnswerThatComesAfterClosingIsDropped() = test { viewModel, _ ->
        val answer = CompletableDeferred<Unit>()
        repository.read = { lines, _ ->
            answer.await()
            IngredientReading(lines.map { unknownFood("Rice") }, null).right()
        }
        viewModel.onEvent(CheckIntent.ReadPlainText())
        awaitStateMatching { it.check?.phase == CheckPhase.Reading }
        viewModel.onEvent(CheckIntent.Close)
        awaitStateMatching { it.check == null }

        answer.complete(Unit)

        assertThat(viewModel.state().check).isNull()
    }

    @Test
    fun readingOneAgainKeepsTheOthersAndRemembersTheReader() = test { viewModel, _ ->
        repository.read = { lines, _ -> IngredientReading(lines.map { unknownFood(it) }, FoodBook(emptyList(), emptyList())).right() }
        viewModel.onEvent(CheckIntent.ReadPasted("butter\nshallot"))
        val lines = awaitStateMatching { it.check?.phase == CheckPhase.Ready }.check!!.lines
        viewModel.onEvent(CheckIntent.Open(lines[0].key))
        viewModel.onEvent(CheckIntent.NoteChanged("soft"))
        viewModel.onEvent(CheckIntent.Open(lines[1].key))
        repository.read = { _, _ -> IngredientReading(listOf(ReadLine(0.99, "1", null, EditFood("f9", "Shallot"), "")), null).right() }

        viewModel.onEvent(CheckIntent.ReadOneAgain(IngredientReader.Ai))

        val after = awaitStateMatching { it.check?.current?.food != null }.check!!
        assertThat(after.lines[0].note).isEqualTo("soft")
        // It was one of those to check, so it stays with them until it's confirmed.
        assertThat(after.lines[1].needsCheck).isTrue()
        assertThat(after.book).isNotNull()
        assertThat(readers.chosen.value).isEqualTo(IngredientReader.Ai)
    }

    @Test
    fun aRememberedAiReaderFallsBackWhenAiIsOff() = test { viewModel, _ ->
        readers.chosen.value = IngredientReader.Ai
        assertThat(awaitStateMatching { it.checkSetup.reader == IngredientReader.Ai }.checkSetup.aiProvider).isNotNull()

        group.ai = group.ai.copy(main = null)

        val setup = awaitStateMatching { it.checkSetup.aiProvider == null }.checkSetup
        assertThat(setup.reader).isEqualTo(IngredientReader.Standard)
        assertThat(setup.readers).containsExactly(IngredientReader.Standard, IngredientReader.Simple)
        // Nobody is signed in here, so nothing says they may add foods.
        assertThat(setup.canCreate).isFalse()
    }

    @Test
    fun aSubstitutionCanBeAddedInTheIngredientEditor() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.OpenIngredient(null))
        viewModel.onEvent(RecipeEditIntent.EditingFoodPicked(EditFood("f3", "Cilantro")))
        viewModel.onEvent(RecipeEditIntent.EditingSubstitutionAdded)
        viewModel.onEvent(RecipeEditIntent.EditingSubstitutionFoodPicked(0, EditFood("f4", "Parsley")))
        viewModel.onEvent(RecipeEditIntent.EditingSubstitutionAdded)
        viewModel.onEvent(RecipeEditIntent.CommitIngredient)

        val added = awaitStateMatching { it.isDirty }.draft.items.last()
        // The empty second row is gone.
        assertThat(added.substitutions).isEqualTo(listOf(EditSubstitution(EditFood("f4", "Parsley"))))
        assertThat(added.substitutionText).isEqualTo("or parsley")
    }

    @Test
    fun aFailedSaveKeepsTheIdsOfTheFoodsItMade() = test { viewModel, _ ->
        viewModel.onEvent(RecipeEditIntent.OpenIngredient(1))
        viewModel.onEvent(RecipeEditIntent.EditingFoodCreated("Rice"))
        viewModel.onEvent(RecipeEditIntent.CommitIngredient)
        repository.saveResult = RecipeEditError.Failed.left()
        repository.resolveOnSave = { draft ->
            draft.copy(ingredients = draft.items.map { it.copy(food = it.food?.copy(id = it.food?.id ?: "made")) })
        }

        viewModel.onEvent(RecipeEditIntent.Save)
        awaitStateMatching { state -> state.draft.items.any { it.food?.id == "made" } }

        assertThat(viewModel.state().draft.items.none { it.food?.id == null }).isTrue()
    }

    // endregion
}
