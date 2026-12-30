package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import arrow.core.Either
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.FakeRecipeRepository
import dev.juanrincon.opensimmer.recipes.aRecipeDetail
import dev.juanrincon.opensimmer.recipes.aRecipeDetailUi
import dev.juanrincon.opensimmer.recipes.anIngredientUi
import dev.juanrincon.opensimmer.recipes.anInstruction
import dev.juanrincon.opensimmer.recipes.domain.LoadingResult
import dev.juanrincon.opensimmer.recipes.domain.ParsedDuration
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.StepTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeIntent
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeSideEffect
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeState
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookPhase
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.NewTimerDraft
import dev.juanrincon.opensimmer.recipes.presentation.details.models.InstructionUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private class FakeClock(var nowMillis: Long = 0L) : Clock {
    override fun now(): Instant = Instant.fromEpochMilliseconds(nowMillis)
}

/** Records every schedule/cancel call so tests can assert on the [CookTimerAlerts] seam without a
 * real platform notification center — see [dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookModeViewModelTest.pausingATimerCancelsItsScheduledAlert]. */
private class RecordingCookTimerAlerts : CookTimerAlerts {
    val scheduled = mutableListOf<CookTimerUi>()
    val cancelled = mutableListOf<String>()
    val finished = mutableListOf<String>()

    override fun schedule(timer: CookTimerUi) {
        scheduled += timer
    }

    override fun cancel(timerId: String) {
        cancelled += timerId
    }

    override fun finished(timer: CookTimerUi) {
        finished += timer.id
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CookModeViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeRecipeRepository
    private lateinit var fakeClock: FakeClock
    private lateinit var viewModel: CookModeViewModel

    private val threeStepRecipe = aRecipeDetailUi(id = "test-recipe").copy(
        instructions = listOf(
            InstructionUi(id = "step-1", title = null, summary = UiText.Dynamic("Step 1"), text = "Do the first thing."),
            InstructionUi(id = "step-2", title = null, summary = UiText.Dynamic("Step 2"), text = "Do the second thing."),
            InstructionUi(id = "step-3", title = null, summary = UiText.Dynamic("Step 3"), text = "Do the third thing.")
        )
    )

    private val oneStepRecipe = aRecipeDetailUi(id = "test-recipe").copy(
        instructions = listOf(InstructionUi(id = "step-1", title = null, summary = UiText.Dynamic("Step 1"), text = "Only step."))
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeRecipeRepository()
        fakeClock = FakeClock()
        viewModel = CookModeViewModel(
            recipeId = "test-recipe",
            repository = repo,
            alerts = NoOpCookTimerAlerts,
            clock = fakeClock
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun stepTimer(duration: Duration) = StepTimerUi(
        stepId = "step-1",
        slot = 0,
        label = UiText.Dynamic("Step 1"),
        time = ParsedDuration(duration, ""),
        setByHand = false,
        options = listOf(duration),
        selected = duration,
    )

    private fun aTimer(deadline: Long) =
        CookTimerUi(id = "timer-1", label = UiText.Dynamic("Rice"), total = 5.minutes, deadlineEpochMillis = deadline)

    // region Initial state

    @Test
    fun initialStateStartsAtMiseEnPlaceAndLoading() {
        val state = viewModel.container.stateFlow.value
        assertThat(state.loading).isTrue()
        assertThat(state.phase).isEqualTo(CookPhase.MISE_EN_PLACE)
        assertThat(state.stepIndex).isEqualTo(0)
    }

    // endregion

    // region Loading and step-count edge cases

    @Test
    fun observeRecipeLoadsRecipeAndStaysAtMiseEnPlace() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = CookModeState(loading = false)) {
            runOnCreate()
            repo.recipeDetailsFlow()
                .emit(Either.Right(LoadingResult.Loaded(aRecipeDetail(id = "test-recipe"))))
            val state = awaitInternalState()
            assertThat(state.loading).isFalse()
            assertThat(state.recipe.id).isEqualTo("test-recipe")
            assertThat(state.phase).isEqualTo(CookPhase.MISE_EN_PLACE)
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun stepIndexClampsWhenARefreshShrinksTheRecipe() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = CookModeState(loading = false)) {
            runOnCreate()

            repo.recipeDetailsFlow().emit(
                Either.Right(
                    LoadingResult.Loaded(
                        aRecipeDetail(
                            id = "test-recipe",
                            instructions = listOf(anInstruction("i1"), anInstruction("i2"), anInstruction("i3"))
                        )
                    )
                )
            )
            awaitInternalState() // recipe loaded, 3 steps

            viewModel.onEvent(CookModeIntent.JumpToStep(2))
            assertThat(awaitInternalState().stepIndex).isEqualTo(2)

            repo.recipeDetailsFlow().emit(
                Either.Right(
                    LoadingResult.Loaded(
                        aRecipeDetail(id = "test-recipe", instructions = listOf(anInstruction("i1")))
                    )
                )
            )
            val state = awaitInternalState()
            assertThat(state.recipe.instructions).hasSize(1)
            assertThat(state.stepIndex).isEqualTo(0)

            cancelAndIgnoreRemainingItems()
        }
    }

    // endregion

    // region Mise en place

    @Test
    fun toggleIngredientAddsThenRemovesFromCheckedSet() = runTest(testDispatcher) {
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.ToggleIngredient("ingredient-1"))
            assertThat(awaitInternalState().checkedIngredientIds).contains("ingredient-1")

            viewModel.onEvent(CookModeIntent.ToggleIngredient("ingredient-1"))
            assertThat(awaitInternalState().checkedIngredientIds).isEmpty()
        }
    }

    @Test
    fun skipMiseEnPlaceMovesToStepsPhase() = runTest(testDispatcher) {
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.SkipMiseEnPlace)
            assertThat(awaitInternalState().phase).isEqualTo(CookPhase.STEPS)
        }
    }

    @Test
    fun beginStepsRecordsCookingStartTimeOnlyOnce() = runTest(testDispatcher) {
        fakeClock.nowMillis = 5_000L
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.BeginSteps)
            assertThat(awaitInternalState().cookingStartedAtMillis).isEqualTo(5_000L)
        }
    }

    @Test
    fun elapsedCookingMillisRunsFromTheStartTimeToNow() {
        val state = CookModeState(
            loading = false,
            recipe = threeStepRecipe,
            cookingStartedAtMillis = 5_000L,
            nowMillis = 95_000L
        )

        assertThat(state.elapsedCookingMillis).isEqualTo(90_000L)
    }

    @Test
    fun elapsedCookingMillisFreezesOnceCookingFinishes() {
        val state = CookModeState(
            loading = false,
            recipe = threeStepRecipe,
            cookingStartedAtMillis = 5_000L,
            cookingFinishedAtMillis = 65_000L,
            // The ticker keeps moving after the cook is done; elapsed must not.
            nowMillis = 900_000L
        )

        assertThat(state.elapsedCookingMillis).isEqualTo(60_000L)
    }

    @Test
    fun elapsedCookingMillisIsZeroBeforeCookingStarts() {
        val state = CookModeState(loading = false, recipe = threeStepRecipe, nowMillis = 95_000L)

        assertThat(state.elapsedCookingMillis).isEqualTo(0L)
    }

    // endregion

    // region Servings

    @Test
    fun addServingIncrementsServingsAndScalesIngredients() = runTest(testDispatcher) {
        val loadedState = CookModeState(
            loading = false,
            recipe = threeStepRecipe.copy(
                servings = 4.0,
                ingredients = listOf(anIngredientUi(quantity = 100.0))
            )
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.AddServing)
            val state = awaitInternalState()
            assertThat(state.recipe.servings).isEqualTo(5.0)
            assertThat(state.recipe.ingredients[0].quantity).isEqualTo(125.0)
        }
    }

    @Test
    fun removeServingDecrementsServings() = runTest(testDispatcher) {
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe.copy(servings = 4.0))
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.RemoveServing)
            assertThat(awaitInternalState().recipe.servings).isEqualTo(3.0)
        }
    }

    @Test
    fun removeServingClampsAtOneAndEmitsNoStateChange() = runTest(testDispatcher) {
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe.copy(servings = 1.0))
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.RemoveServing)
            // clamped (1.0) == current (1.0) → early return, no reduce called
        }
        assertThat(viewModel.container.stateFlow.value.recipe.servings).isEqualTo(1.0)
    }

    @Test
    fun addServingDoesNotTouchCheckedIngredients() = runTest(testDispatcher) {
        // Scaling a quantity a cook already checked off shouldn't silently un-check it — the
        // referenceId a check is keyed on doesn't change when servings do.
        val loadedState = CookModeState(
            loading = false,
            recipe = threeStepRecipe.copy(
                servings = 4.0,
                ingredients = listOf(anIngredientUi(quantity = 100.0, referenceId = "ingredient-1"))
            ),
            checkedIngredientIds = setOf("ingredient-1")
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.AddServing)
            assertThat(awaitInternalState().checkedIngredientIds).contains("ingredient-1")
        }
    }

    // endregion

    // region Step navigation

    @Test
    fun nextStepAdvancesIndexWithinRange() = runTest(testDispatcher) {
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS, stepIndex = 0)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.NextStep)
            assertThat(awaitInternalState().stepIndex).isEqualTo(1)
        }
    }

    @Test
    fun nextStepPastLastStepFinishesCooking() = runTest(testDispatcher) {
        fakeClock.nowMillis = 9_000L
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS, stepIndex = 2)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.NextStep)
            val state = awaitInternalState()
            assertThat(state.phase).isEqualTo(CookPhase.DONE)
            assertThat(state.cookingFinishedAtMillis).isEqualTo(9_000L)
        }
    }

    @Test
    fun previousStepClampsAtZeroAndEmitsNoStateChange() = runTest(testDispatcher) {
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS, stepIndex = 0)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.PreviousStep)
            // clamped (0) == current (0) → the reduce produces an identical state, so StateFlow
            // conflates it away — nothing to await here, matching
            // RecipeDetailsViewModelTest.removeServingClampsAtOneAndEmitsNoStateChange.
        }
        assertThat(viewModel.container.stateFlow.value.stepIndex).isEqualTo(0)
    }

    @Test
    fun singleStepRecipeFinishesOnFirstNextStep() = runTest(testDispatcher) {
        val loadedState = CookModeState(loading = false, recipe = oneStepRecipe, phase = CookPhase.STEPS, stepIndex = 0)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.NextStep)
            assertThat(awaitInternalState().phase).isEqualTo(CookPhase.DONE)
        }
    }

    // endregion

    // region Timers

    @Test
    fun startStepTimerAddsARunningTimerWithDeadlineFromClock() = runTest(testDispatcher) {
        fakeClock.nowMillis = 1_000L
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(
                CookModeIntent.StartStepTimer(stepTimer(8.minutes))
            )
            val timer = awaitInternalState().timers.single()
            assertThat(timer.stepId).isEqualTo("step-1")
            assertThat(timer.deadlineEpochMillis).isEqualTo(1_000L + 8.minutes.inWholeMilliseconds)
            assertThat(timer.isPaused).isFalse()
        }
    }

    @Test
    fun timerStartedOnOneStepIsStillRunningTwoStepsLater() = runTest(testDispatcher) {
        fakeClock.nowMillis = 0L
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS, stepIndex = 0)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(
                CookModeIntent.StartStepTimer(stepTimer(9.minutes))
            )
            val afterStart = awaitInternalState()
            val timer = afterStart.timers.single()

            viewModel.onEvent(CookModeIntent.NextStep)
            assertThat(awaitInternalState().stepIndex).isEqualTo(1)

            viewModel.onEvent(CookModeIntent.NextStep)
            val finalState = awaitInternalState()
            assertThat(finalState.stepIndex).isEqualTo(2)
            assertThat(finalState.timers).isEqualTo(listOf(timer))
        }
    }

    @Test
    fun pauseTimerFreezesRemainingTime() = runTest(testDispatcher) {
        fakeClock.nowMillis = 0L
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.StartStepTimer(stepTimer(10.minutes)))
            val timer = awaitInternalState().timers.single()

            fakeClock.nowMillis = 2.minutes.inWholeMilliseconds // 2 minutes elapse
            viewModel.onEvent(CookModeIntent.PauseTimer(timer.id))
            val paused = awaitInternalState().timers.single()

            assertThat(paused.isPaused).isTrue()
            assertThat(paused.pausedRemainingMillis).isEqualTo(8.minutes.inWholeMilliseconds)
        }
    }

    @Test
    fun pausingATimerCancelsItsScheduledAlert() = runTest(testDispatcher) {
        // A platform alert (e.g. iOS's local notification) is armed against the deadline that
        // startStepTimer scheduled. Pausing stops the countdown but, before this fix, left the
        // alert pending — it would fire for a timer that was no longer running. See
        // CookModeViewModel.pauseTimer.
        val alerts = RecordingCookTimerAlerts()
        val viewModelWithAlerts = CookModeViewModel(
            recipeId = "test-recipe",
            repository = repo,
            alerts = alerts,
            clock = fakeClock
        )
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS)
        viewModelWithAlerts.testWithInternalState(this, initialState = loadedState) {
            viewModelWithAlerts.onEvent(
                CookModeIntent.StartStepTimer(stepTimer(10.minutes))
            )
            val timer = awaitInternalState().timers.single()
            assertThat(alerts.scheduled.map { it.id }).contains(timer.id)

            viewModelWithAlerts.onEvent(CookModeIntent.PauseTimer(timer.id))
            awaitInternalState()

            assertThat(alerts.cancelled).contains(timer.id)
        }
    }

    @Test
    fun resumeTimerRebuildsDeadlineFromCurrentClockIgnoringPausedDuration() = runTest(testDispatcher) {
        fakeClock.nowMillis = 0L
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.StartStepTimer(stepTimer(10.minutes)))
            val timer = awaitInternalState().timers.single()

            fakeClock.nowMillis = 2.minutes.inWholeMilliseconds
            viewModel.onEvent(CookModeIntent.PauseTimer(timer.id))
            awaitInternalState() // 8 minutes remaining, frozen

            // Time keeps passing while paused — the cook steps away for 5 real minutes.
            fakeClock.nowMillis = 7.minutes.inWholeMilliseconds
            viewModel.onEvent(CookModeIntent.ResumeTimer(timer.id))
            val resumed = awaitInternalState().timers.single()

            assertThat(resumed.isPaused).isFalse()
            // Deadline is "now + remaining", not "original deadline" — the 5 paused minutes are not
            // counted against the timer.
            assertThat(resumed.deadlineEpochMillis).isEqualTo(7.minutes.inWholeMilliseconds + 8.minutes.inWholeMilliseconds)
        }
    }

    @Test
    fun aRemovedTimerCanBeUndoneAsIfNothingHappened() = runTest(testDispatcher) {
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.StartStepTimer(stepTimer(5.minutes)))
            val timer = awaitInternalState().timers.single()

            viewModel.onEvent(CookModeIntent.RemoveTimer(timer.id))
            assertThat(awaitInternalState().timers.single().isRemoved).isTrue()

            viewModel.onEvent(CookModeIntent.UndoRemoveTimer(timer.id))
            assertThat(awaitInternalState().timers.single()).isEqualTo(timer)
        }
    }

    @Test
    fun aRemovedTimerIsForgottenOnceTheTimeToUndoIsUp() = runTest(testDispatcher) {
        val running = aTimer(deadline = 5.minutes.inWholeMilliseconds).copy(removedAtMillis = 1_000L)
        fakeClock.nowMillis = 60_000L
        val state = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS, timers = listOf(running))
        viewModel.testWithInternalState(this, initialState = state) {
            runOnCreate()
            assertThat(awaitInternalState().timers).isEmpty()
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun addMinuteExtendsARunningAndAPausedTimer() = runTest(testDispatcher) {
        fakeClock.nowMillis = 0L
        val running = aTimer(deadline = 5.minutes.inWholeMilliseconds)
        val paused = running.copy(id = "timer-2", deadlineEpochMillis = null, pausedRemainingMillis = 30_000L)
        val state = CookModeState(
            loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS, timers = listOf(running, paused),
        )
        viewModel.testWithInternalState(this, initialState = state) {
            viewModel.onEvent(CookModeIntent.AddMinute("timer-1"))
            val [longer, _] = awaitInternalState().timers
            assertThat(longer.deadlineEpochMillis).isEqualTo(6.minutes.inWholeMilliseconds)
            assertThat(longer.total).isEqualTo(running.total + 1.minutes)

            viewModel.onEvent(CookModeIntent.AddMinute("timer-2"))
            val stillPaused = awaitInternalState().timers.last()
            assertThat(stillPaused.isPaused).isTrue()
            assertThat(stillPaused.pausedRemainingMillis).isEqualTo(90_000L)
        }
    }

    @Test
    fun addMinutePutsAFinishedTimerBackOnAndQuietsIt() = runTest(testDispatcher) {
        fakeClock.nowMillis = 10.minutes.inWholeMilliseconds
        val alerts = RecordingCookTimerAlerts()
        val withAlerts = CookModeViewModel("test-recipe", repo, alerts, fakeClock)
        val state = CookModeState(
            loading = false,
            recipe = threeStepRecipe,
            phase = CookPhase.STEPS,
            timers = listOf(aTimer(deadline = 1_000L)),
            notifiedFinishedTimerIds = setOf("timer-1"),
        )
        withAlerts.testWithInternalState(this, initialState = state) {
            withAlerts.onEvent(CookModeIntent.AddMinute("timer-1"))
            val after = awaitInternalState()

            assertThat(after.timers.single().remaining(fakeClock.nowMillis)).isEqualTo(1.minutes)
            assertThat(after.timers.single().total).isEqualTo(1.minutes)
            // So it rings again.
            assertThat(after.notifiedFinishedTimerIds).isEmpty()
            assertThat(alerts.cancelled).isEqualTo(listOf("timer-1"))
            assertThat(alerts.scheduled.map { it.id }).isEqualTo(listOf("timer-1"))
        }
    }

    @Test
    fun aNewTimerStartsUnnamedAndTakesHours() = runTest(testDispatcher) {
        fakeClock.nowMillis = 0L
        val state = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS, showTimerList = true)
        viewModel.testWithInternalState(this, initialState = state) {
            viewModel.onEvent(CookModeIntent.ShowNewTimerSheet)
            val opened = awaitInternalState()
            assertThat(opened.newTimerDraft?.label).isEqualTo("")
            assertThat(opened.showTimerList).isFalse()

            viewModel.onEvent(CookModeIntent.UpdateTimerDraft(NewTimerDraft(hours = 1, minutes = 30, label = " Dough ")))
            awaitInternalState()
            viewModel.onEvent(CookModeIntent.ConfirmNewTimer)
            val timer = awaitInternalState().timers.single()
            assertThat(timer.total).isEqualTo(90.minutes)
            assertThat(timer.label).isEqualTo(UiText.Dynamic("Dough"))
            assertThat(timer.stepId).isEqualTo(null)
        }
    }

    @Test
    fun dismissFinishedTimerRemovesItFromState() = runTest(testDispatcher) {
        val existingTimer = CookTimerUi(
            id = "timer-1",
            label = UiText.Dynamic("Step 1"),
            total = 1.minutes,
            deadlineEpochMillis = 0L
        )
        val loadedState = CookModeState(
            loading = false,
            recipe = threeStepRecipe,
            phase = CookPhase.STEPS,
            timers = listOf(existingTimer),
            notifiedFinishedTimerIds = setOf("timer-1")
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.RemoveTimer("timer-1"))
            assertThat(awaitInternalState().timers).isEmpty()
        }
    }

    @Test
    fun timerFinishedSideEffectFiresOnceTheDeadlinePasses() = runTest(testDispatcher) {
        fakeClock.nowMillis = 0L
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS)
        viewModel.testWithInternalState(this, initialState = loadedState) {
            runOnCreate() // starts the ticker

            viewModel.onEvent(CookModeIntent.StartStepTimer(stepTimer(1.milliseconds)))
            val timer = awaitInternalState().timers.single()

            // Push the clock well past the (1ms) deadline before the ticker's next tick observes it.
            fakeClock.nowMillis = 1_000L

            val tickedState = awaitInternalState()
            assertThat(tickedState.nowMillis).isEqualTo(1_000L)

            val notifiedState = awaitInternalState()
            assertThat(notifiedState.notifiedFinishedTimerIds).contains(timer.id)

            assertThat(awaitSideEffect()).isEqualTo(CookModeSideEffect.TimerFinished(timer.id))

            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun aTimerCookModeSeesFinishIsReportedToTheAlertsOnce() = runTest(testDispatcher) {
        // Android's system alarm can be late without the exact alarm permission, so it relies on this.
        val alerts = RecordingCookTimerAlerts()
        val viewModelWithAlerts = CookModeViewModel(
            recipeId = "test-recipe",
            repository = repo,
            alerts = alerts,
            clock = fakeClock
        )
        val loadedState = CookModeState(loading = false, recipe = threeStepRecipe, phase = CookPhase.STEPS)
        viewModelWithAlerts.testWithInternalState(this, initialState = loadedState) {
            runOnCreate() // starts the ticker
            viewModelWithAlerts.onEvent(
                CookModeIntent.StartStepTimer(stepTimer(1.milliseconds))
            )
            val timer = awaitInternalState().timers.single()

            fakeClock.nowMillis = 1_000L
            awaitInternalState() // the tick
            awaitInternalState() // marked as notified
            awaitSideEffect()

            assertThat(alerts.finished).isEqualTo(listOf(timer.id))
            cancelAndIgnoreRemainingItems()
        }
    }

    // endregion

    // region Done screen

    @Test
    fun finishCookingRecordsLastMadeTimelineEventAndRating() = runTest(testDispatcher) {
        fakeClock.nowMillis = 5.minutes.inWholeMilliseconds
        val loadedState = CookModeState(
            loading = false,
            recipe = threeStepRecipe,
            phase = CookPhase.DONE,
            rating = 4,
            noteDraft = "Great recipe"
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.FinishCooking)
            assertThat(awaitSideEffect()).isEqualTo(CookModeSideEffect.Exit)
        }
        val call = repo.lastRecordRecipeMadeCall
        assertThat(call?.first).isEqualTo(threeStepRecipe.id)
        assertThat(call?.second).isEqualTo(Instant.fromEpochMilliseconds(5.minutes.inWholeMilliseconds))
        assertThat(call?.third).isEqualTo("Great recipe")
        assertThat(repo.lastSetRatingCall).isEqualTo(threeStepRecipe.id to 4.0)
    }

    @Test
    fun finishCookingWithUntouchedRatingSkipsTheRatingWrite() = runTest(testDispatcher) {
        // rating == 0 means "never tapped a star", not "zero stars" — the write is 1-5 only.
        val loadedState = CookModeState(
            loading = false,
            recipe = threeStepRecipe,
            phase = CookPhase.DONE,
            rating = 0,
            noteDraft = "Great recipe"
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.FinishCooking)
            assertThat(awaitSideEffect()).isEqualTo(CookModeSideEffect.Exit)
        }
        assertThat(repo.lastRecordRecipeMadeCall?.first).isEqualTo(threeStepRecipe.id)
        assertThat(repo.lastSetRatingCall).isNull()
    }

    @Test
    fun finishCookingWithBlankNoteStillRecordsTheTimelineEventWithNoMessage() = runTest(testDispatcher) {
        val loadedState = CookModeState(
            loading = false,
            recipe = threeStepRecipe,
            phase = CookPhase.DONE,
            rating = 0,
            noteDraft = ""
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.FinishCooking)
            assertThat(awaitSideEffect()).isEqualTo(CookModeSideEffect.Exit)
        }
        assertThat(repo.lastRecordRecipeMadeCall?.first).isEqualTo(threeStepRecipe.id)
        assertThat(repo.lastRecordRecipeMadeCall?.third).isNull()
    }

    @Test
    fun aCookThatFailsToSaveStaysOpenAndRetriesOnlyWhatFailed() = runTest(testDispatcher) {
        repo.setRatingResult = Either.Left(RecipesError.UpdateError)
        val loadedState = CookModeState(
            loading = false,
            recipe = threeStepRecipe,
            phase = CookPhase.DONE,
            rating = 4,
            noteDraft = "Great recipe"
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.FinishCooking)
            assertThat(awaitSideEffect())
                .isEqualTo(CookModeSideEffect.ShowMessage(UiText.Resource(StringKey.CookSaveFailed)))

            repo.setRatingResult = Either.Right(Unit)
            viewModel.onEvent(CookModeIntent.FinishCooking)
            assertThat(awaitSideEffect()).isEqualTo(CookModeSideEffect.Exit)
        }
        assertThat(repo.recordRecipeMadeCallCount).isEqualTo(1)
    }

    @Test
    fun finishCookingNeverCallsAddComment() = runTest(testDispatcher) {
        // The note's destination moved to the timeline event; addComment must not fire alongside
        // it, or the same note would show up twice in two different places in Mealie's own UI.
        val loadedState = CookModeState(
            loading = false,
            recipe = threeStepRecipe,
            phase = CookPhase.DONE,
            rating = 4,
            noteDraft = "Great recipe"
        )
        viewModel.testWithInternalState(this, initialState = loadedState) {
            viewModel.onEvent(CookModeIntent.FinishCooking)
            assertThat(awaitSideEffect()).isEqualTo(CookModeSideEffect.Exit)
        }
        assertThat(repo.lastAddCommentCall).isNull()
    }

    @Test
    fun ratingPreFillsFromTheLoadedRecipeOnFirstLoadOnly() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this, initialState = CookModeState(loading = false)) {
            runOnCreate()

            repo.recipeDetailsFlow().emit(
                Either.Right(LoadingResult.Loaded(aRecipeDetail(id = "test-recipe").copy(rating = 4.0)))
            )
            assertThat(awaitInternalState().rating).isEqualTo(4)

            // The cook taps a different, unsubmitted rating...
            viewModel.onEvent(CookModeIntent.SetRating(2))
            assertThat(awaitInternalState().rating).isEqualTo(2)

            // ...and a background refresh must not silently revert it back to the server's value.
            // description differs so distinctUntilChanged doesn't swallow this as a duplicate of
            // the first emission (two Clock.System.now() calls can land on the same instant).
            repo.recipeDetailsFlow().emit(
                Either.Right(
                    LoadingResult.Loaded(
                        aRecipeDetail(id = "test-recipe").copy(rating = 4.0, description = "refreshed")
                    )
                )
            )
            assertThat(awaitInternalState().rating).isEqualTo(2)

            cancelAndIgnoreRemainingItems()
        }
    }

    // endregion
}
