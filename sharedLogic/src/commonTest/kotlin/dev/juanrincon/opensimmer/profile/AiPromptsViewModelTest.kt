package dev.juanrincon.opensimmer.profile

import app.tracktion.core.domain.util.DataError
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.profile.domain.GLOBAL_PROMPT
import dev.juanrincon.opensimmer.profile.domain.PROMPT_MAX_LENGTH
import dev.juanrincon.opensimmer.profile.domain.PromptMode
import dev.juanrincon.opensimmer.profile.presentation.AiPromptEditViewModel
import dev.juanrincon.opensimmer.profile.presentation.AiPromptsViewModel
import dev.juanrincon.opensimmer.profile.presentation.orbit.AiPromptEditIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.AiPromptEditState
import dev.juanrincon.opensimmer.profile.presentation.orbit.AiPromptsIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.AiPromptsState
import dev.juanrincon.opensimmer.profile.presentation.orbit.PromptNotice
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

private typealias PromptListCtx = OrbitScopedTestContextInternal<AiPromptsState, AiPromptsState, Nothing, AiPromptsViewModel>
private typealias PromptEditCtx =
    OrbitScopedTestContextInternal<AiPromptEditState, AiPromptEditState, Nothing, AiPromptEditViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class AiPromptsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var group: FakeGroupRepository

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        group = FakeGroupRepository()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun list(block: suspend PromptListCtx.(AiPromptsViewModel) -> Unit) = runTest(dispatcher) {
        val viewModel = AiPromptsViewModel(group)
        viewModel.testWithInternalState(this) {
            runOnCreate()
            viewModel.onEvent(AiPromptsIntent.Opened)
            block(viewModel)
            cancelAndIgnoreRemainingItems()
        }
    }

    private fun edit(name: String, block: suspend PromptEditCtx.(AiPromptEditViewModel) -> Unit) = runTest(dispatcher) {
        val viewModel = AiPromptEditViewModel(group)
        viewModel.testWithInternalState(this) {
            runOnCreate()
            viewModel.onEvent(AiPromptEditIntent.Opened(name))
            awaitStateMatching { !it.loading }
            block(viewModel)
            cancelAndIgnoreRemainingItems()
        }
    }

    private val AiPromptEditViewModel.current get() = container.stateFlow.value

    @Test
    fun theListSplitsRecipeAndSystemPrompts() = list {
        val state = awaitStateMatching { it.prompts != null && !it.loading }
        assertThat(state.recipePrompts.map { it.name })
            .containsExactly("recipes.build-recipe", "recipes.parse-recipe-ingredients", "recipes.translate-recipe")
        assertThat(state.systemPrompts.map { it.name }).containsExactly("system.compile-source")
        assertThat(state.groupName).isEqualTo("Rincon family")
    }

    @Test
    fun aFailedFetchCanBeRetried() {
        group.promptsError = DataError.NetworkError.NoInternet
        list { viewModel ->
            awaitStateMatching { it.failed }
            group.promptsError = null
            viewModel.onEvent(AiPromptsIntent.RetryClicked)
            val state = awaitStateMatching { !it.failed && it.prompts != null }
            assertThat(state.prompts?.changedCount).isEqualTo(2)
        }
    }

    @Test
    fun aReplacedPromptWhoseDefaultChangedOpensWithTheBannerAndMealiesPrompt() = edit("recipes.build-recipe") { viewModel ->
        val state = viewModel.current
        assertThat(state.mode).isEqualTo(PromptMode.Override)
        assertThat(state.text).isEqualTo("Mine.")
        assertThat(state.showChangedBanner).isTrue()
        assertThat(state.defaultOpen).isTrue()
        assertThat(state.isDirty).isFalse()
        assertThat(state.canSave).isFalse()
    }

    @Test
    fun addingToAPromptSavesItsTrimmedText() = edit("recipes.translate-recipe") { viewModel ->
        assertThat(viewModel.current.mode).isNull()
        assertThat(viewModel.current.showText).isFalse()
        viewModel.onEvent(AiPromptEditIntent.ModePicked(PromptMode.Append))
        // Blank text can't be saved: Mealie refuses it.
        assertThat(viewModel.current.canSave).isFalse()
        viewModel.onEvent(AiPromptEditIntent.TextChanged("  Use British English.  "))
        viewModel.onEvent(AiPromptEditIntent.SaveClicked)
        val saved = awaitStateMatching { it.notice != null }
        assertThat(saved.notice).isEqualTo(PromptNotice.Saved)
        assertThat(group.promptCalls).containsExactly("save recipes.translate-recipe Append Use British English.")
        assertThat(saved.savedMode).isEqualTo(PromptMode.Append)
        assertThat(saved.isDirty).isFalse()
    }

    @Test
    fun defaultResetsThePrompt() = edit("recipes.parse-recipe-ingredients") { viewModel ->
        viewModel.onEvent(AiPromptEditIntent.ModePicked(null))
        viewModel.onEvent(AiPromptEditIntent.SaveClicked)
        val state = awaitStateMatching { it.notice != null }
        assertThat(state.notice).isEqualTo(PromptNotice.Reset)
        assertThat(group.promptCalls).containsExactly("reset recipes.parse-recipe-ingredients")
        assertThat(state.savedMode).isNull()
        assertThat(group.prompts.value?.changedCount).isEqualTo(1)
    }

    @Test
    fun switchingBackToTheSavedModeShowsTheSavedText() = edit("recipes.parse-recipe-ingredients") { viewModel ->
        viewModel.onEvent(AiPromptEditIntent.ModePicked(PromptMode.Override))
        viewModel.onEvent(AiPromptEditIntent.TextChanged("Something else"))
        viewModel.onEvent(AiPromptEditIntent.ModePicked(PromptMode.Append))
        assertThat(viewModel.current.text).isEqualTo("Cloves are a unit.")
        assertThat(viewModel.current.isDirty).isFalse()
    }

    @Test
    fun aRefusedSaveKeepsTheEdits() {
        group.promptSaveError = DataError.NetworkError.ServerError
        edit("recipes.build-recipe") { viewModel ->
            viewModel.onEvent(AiPromptEditIntent.TextChanged("Mine, longer."))
            viewModel.onEvent(AiPromptEditIntent.SaveClicked)
            val state = awaitStateMatching { it.notice != null }
            assertThat(state.notice).isEqualTo(PromptNotice.SaveFailed)
            assertThat(state.text).isEqualTo("Mine, longer.")
            assertThat(state.saving).isFalse()
            assertThat(state.canSave).isTrue()
        }
    }

    @Test
    fun globalInstructionsOnlyAppendAndClearResetsThem() = edit(GLOBAL_PROMPT) { viewModel ->
        assertThat(viewModel.current.text).isEqualTo("Always use metric units.")
        viewModel.onEvent(AiPromptEditIntent.ModePicked(PromptMode.Override))
        assertThat(viewModel.current.mode).isEqualTo(PromptMode.Append)
        viewModel.onEvent(AiPromptEditIntent.TextChanged("Metric. Short notes."))
        viewModel.onEvent(AiPromptEditIntent.SaveClicked)
        awaitStateMatching { it.notice == PromptNotice.Saved }
        viewModel.onEvent(AiPromptEditIntent.NoticeShown)
        viewModel.onEvent(AiPromptEditIntent.ClearClicked)
        val cleared = awaitStateMatching { it.notice == PromptNotice.Reset }
        assertThat(group.promptCalls).containsExactly("save global Append Metric. Short notes.", "reset global")
        assertThat(cleared.text).isEmpty()
        assertThat(group.prompts.value?.globalInstructions).isNull()
    }

    @Test
    fun textStopsAtMealiesLimit() = edit(GLOBAL_PROMPT) { viewModel ->
        viewModel.onEvent(AiPromptEditIntent.TextChanged("a".repeat(PROMPT_MAX_LENGTH + 10)))
        assertThat(viewModel.current.text.length).isEqualTo(PROMPT_MAX_LENGTH)
    }

    @Test
    fun anUnknownPromptFailsToLoad() = edit("recipes.not-a-prompt") { viewModel ->
        assertThat(viewModel.current.loadFailed).isTrue()
        assertThat(viewModel.current.canSave).isFalse()
    }
}
