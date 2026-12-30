package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.TimerPreset
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.inDisplayOrder
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.toCookSteps
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.toTimerPresets
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeState
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.NewTimerDraft
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.PickedRangeOption
import dev.juanrincon.opensimmer.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.opensimmer.recipes.aRecipeDetailUi
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

class CookStepUiTest {

    private fun recipe(text: String, timerSeconds: Int?) = aRecipeDetailUi(id = "r").copy(
        instructions = listOf(
            InstructionUi(id = "s", title = null, summary = UiText.Dynamic("Step 1"), text = text, timerSeconds = timerSeconds)
        )
    )

    @Test
    fun aSetTimerWinsOverTheTimesInTheText() {
        val state = CookModeState(recipe = recipe("Bake 25 to 30 minutes.", timerSeconds = 1800))

        val timer = state.currentStepTimers.single()
        assertThat(timer.options).containsExactly(30.minutes)
        assertThat(timer.selected).isEqualTo(30.minutes)
        assertThat(timer.setByHand).isTrue()
        assertThat(state.steps.single().hasSetTimer).isTrue()
    }

    @Test
    fun aSetTimerIsOfferedWhenTheTextNamesNoTime() {
        val step = recipe("Bake until golden.", timerSeconds = 600).toCookSteps().single()

        assertThat(step.detectedDurations.map { it.duration }).containsExactly(10.minutes)
    }

    @Test
    fun withoutASetTimerTheTextStillDecides() {
        val step = recipe("Rest 5 minutes.", timerSeconds = null).toCookSteps().single()

        assertThat(step.detectedDurations.map { it.duration }).containsExactly(5.minutes)
        assertThat(step.hasSetTimer).isFalse()
        assertThat(recipe("Serve.", null).toCookSteps().single().detectedDurations).isEmpty()
    }

    @Test
    fun theNewTimerSheetOffersBothTheSetTimerAndTheTimesInTheText() {
        val presets = recipe("Sear 3 minutes, then bake.", timerSeconds = 1800).toCookSteps().toTimerPresets()

        assertThat(presets.map { it.duration }).containsExactly(30.minutes, 3.minutes, 1.minutes, 5.minutes)
    }

    @Test
    fun presetsCarryTheStepsNameAndQuickPicksDont() {
        val presets = recipe("Rest 5 minutes.", timerSeconds = null).toCookSteps().toTimerPresets()

        assertThat(presets.map { it.name }).containsExactly(UiText.Dynamic("Step 1"), null, null)
    }

    @Test
    fun aPresetFillsInItsNameAndAQuickPickKeepsATypedOne() {
        val names = listOf("Roast")
        val roast = TimerPreset(90.minutes, UiText.Dynamic("90 min · Roast"), UiText.Dynamic("Roast"))
        val quick = TimerPreset(5.minutes, UiText.Dynamic("5 min"))

        val filled = NewTimerDraft(label = "Eggs").withPreset(roast, "Roast", names)
        assertThat(filled).isEqualTo(NewTimerDraft(hours = 1, minutes = 30, label = "Roast"))
        assertThat(filled.withPreset(quick, "", names).label).isEqualTo("")
        assertThat(NewTimerDraft(label = "Eggs").withPreset(quick, "", names).label).isEqualTo("Eggs")
    }

    @Test
    fun aStepOffersEachOfItsTimesUntilThatOneIsStarted() {
        val state = CookModeState(
            recipe = recipe("Cook the garlic for 1 minute, then simmer 3 to 4 minutes.", timerSeconds = null),
            pickedRangeOptions = listOf(PickedRangeOption(slot = 1, duration = 4.minutes)),
        )

        assertThat(state.currentStepTimers.map { it.selected }).containsExactly(1.minutes, 4.minutes)

        val started = CookTimerUi(id = "t", label = UiText.Dynamic("Step 1"), total = 1.minutes, stepId = "s", slot = 0)
        assertThat(state.copy(timers = listOf(started)).currentStepTimers.map { it.slot }).containsExactly(1)
    }

    @Test
    fun finishedTimersComeFirstAndPausedOnesLast() {
        val label = UiText.Dynamic("t")
        val paused = CookTimerUi("paused", label, 5.minutes, pausedRemainingMillis = 1L)
        val long = CookTimerUi("long", label, 5.minutes, deadlineEpochMillis = 300_000L)
        val short = CookTimerUi("short", label, 5.minutes, deadlineEpochMillis = 200_000L)
        val done = CookTimerUi("done", label, 5.minutes, deadlineEpochMillis = 0L)

        assertThat(listOf(paused, long, short, done).inDisplayOrder(130_000L).map { it.id })
            .containsExactly("done", "short", "long", "paused")
        assertThat(done.minutesSinceFinished(130_000L)).isEqualTo(2)
    }
}
