package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeIntent
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeState
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookPhase
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.NewTimerDraft
import dev.juanrincon.opensimmer.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Timers in cook mode, on a phone and in the desktop console. */
@OptIn(ExperimentalTestApi::class)
class CookModeTimersTest {

    private val now = 100_000_000L
    private val roast = "Roast the vegetables until the edges are deeply browned"
    private val events = mutableListOf<CookModeIntent>()

    private val base = CookModeState(
        loading = false,
        recipe = previewCookRecipe.copy(
            instructions = listOf(
                InstructionUi(
                    id = "s1",
                    title = null,
                    summary = UiText.Dynamic(roast),
                    text = "Fry the garlic for 1 minute, then roast for 25 to 30 minutes.",
                ),
            ),
        ),
        phase = CookPhase.STEPS,
        nowMillis = now,
        timers = listOf(
            CookTimerUi("run", UiText.Dynamic(roast), 90.minutes, deadlineEpochMillis = now + 3_870_000L),
            CookTimerUi("paused", UiText.Dynamic("Warm the plates"), 10.minutes, pausedRemainingMillis = 384_000L),
            CookTimerUi("done", UiText.Dynamic("Rice"), 15.minutes, deadlineEpochMillis = now - 130_000L),
            CookTimerUi(
                "gone", UiText.Dynamic("Eggs"), 6.minutes,
                deadlineEpochMillis = now + 200_000L, removedAtMillis = now - 1_000L,
            ),
        ),
    )

    private fun ComposeUiTest.show(initial: CookModeState) {
        var state by mutableStateOf(initial)
        setContent {
            OpenSimmerTheme {
                CookModeScreen(
                    state = state,
                    onEvent = {
                        events += it
                        if (it is CookModeIntent.UpdateTimerDraft) state = state.copy(newTimerDraft = it.draft)
                    },
                    onExit = {},
                    onEnd = {},
                )
            }
        }
    }

    @Test
    fun theTimersSheetSaysWhatEachTimerIsDoing() = runDesktopComposeUiTest(412, 915) {
        show(base.copy(showTimerList = true))
        onNodeWithText(" · 2 min ago").assertIsDisplayed()
        onNodeWithText(" · paused").assertIsDisplayed()
        // In the row above the step, and in the sheet.
        onAllNodesWithText("1:04:30").assertCountEquals(2)
        onAllNodesWithText("Done").assertCountEquals(2)
        onNodeWithText("Eggs timer removed").assertIsDisplayed()

        onNodeWithContentDescription("Pause $roast").performClick()
        onNodeWithContentDescription("Resume Warm the plates").performClick()
        onNodeWithContentDescription("Add 1 minute to Rice").performClick()
        onNodeWithContentDescription("Dismiss Rice").performClick()
        onNodeWithText("Undo").performClick()
        assertEquals(
            listOf(
                CookModeIntent.PauseTimer("run"),
                CookModeIntent.ResumeTimer("paused"),
                CookModeIntent.AddMinute("done"),
                CookModeIntent.RemoveTimer("done"),
                CookModeIntent.UndoRemoveTimer("gone"),
            ),
            events,
        )
    }

    @Test
    fun aRemovedTimerIsNotInTheRowAboveTheStep() = runDesktopComposeUiTest(412, 915) {
        show(base.copy(timers = base.timers.filter { it.isRemoved }))
        onNodeWithText("No timers running").assertIsDisplayed()
    }

    @Test
    fun aStepOffersEveryTimeItNames() = runDesktopComposeUiTest(412, 915) { offersEveryTime() }

    @Test
    fun aStepOffersEveryTimeItNamesOnDesktop() = runDesktopComposeUiTest(1440, 920) { offersEveryTime() }

    private fun ComposeUiTest.offersEveryTime() {
        show(base.copy(timers = emptyList()))
        onNodeWithText("Start 1 min").assertIsDisplayed()
        onNodeWithText("25 to 30 min").assertIsDisplayed()
        onNodeWithText("25 min").assertIsSelected()
        onNodeWithText("28 min").performClick()
        onNodeWithText("Start 25 min").performClick()
        val [pick, start] = events
        assertEquals(CookModeIntent.SelectRangeOption(slot = 1, duration = 28.minutes), pick)
        assertEquals(25.minutes, (start as CookModeIntent.StartStepTimer).timer.selected)
    }

    @Test
    fun aPresetFillsInTheTimeAndTheName() = runDesktopComposeUiTest(1440, 920) {
        show(base.copy(newTimerDraft = NewTimerDraft()))
        onNodeWithText("What’s it for?").assertIsDisplayed()
        onNodeWithText("25 min · $roast").performClick()
        onNode(hasSetTextAction() and hasText(roast)).assertIsDisplayed()
        onNodeWithText("Start 25:00").assertIsDisplayed()
    }

    @Test
    fun thePhoneWheelsFollowAPreset() = runDesktopComposeUiTest(412, 915) {
        show(base.copy(newTimerDraft = NewTimerDraft(hours = 2)))
        onNode(hasText("1 min") and hasClickAction()).performClick()
        waitForIdle()
        val drafts = events.filterIsInstance<CookModeIntent.UpdateTimerDraft>().map { it.draft }
        // The wheels turning to the new time must not report anything of their own.
        assertEquals(listOf(NewTimerDraft(minutes = 1)), drafts)
    }

    @Test
    fun hoursAreLeftOutUntilThereIsOne() {
        assertEquals("59:59", formatTimer(1.hours - 1.minutes / 60))
        assertEquals("1:00:00", formatTimer(1.hours))
        assertEquals("0:00", formatTimer(0.minutes))
    }
}
