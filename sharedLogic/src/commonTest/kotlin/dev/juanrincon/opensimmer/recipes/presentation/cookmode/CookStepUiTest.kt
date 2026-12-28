package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.toCookSteps
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.toTimerPresets
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeState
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

        assertThat(state.currentStepTimerOptions).containsExactly(30.minutes)
        assertThat(state.selectedRangeOptionOrDefault).isEqualTo(30.minutes)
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
}
