package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeIntent
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeState
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookPhase
import dev.juanrincon.opensimmer.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

/** The bar that shows what's cooking on the other screens. */
@OptIn(ExperimentalTestApi::class)
class CookingBarTest {

    private val now = 100_000_000L
    private val events = mutableListOf<CookModeIntent>()
    private var opened = 0

    private val rice = CookTimerUi("rice", UiText.Dynamic("Rice"), 15.minutes, deadlineEpochMillis = now + 540_000L)
    private val roast = CookTimerUi("roast", UiText.Dynamic("Roast"), 25.minutes, deadlineEpochMillis = now + 1_122_000L)
    private val eggs = CookTimerUi("eggs", UiText.Dynamic("Eggs"), 6.minutes, deadlineEpochMillis = now - 1_000L)

    private fun cooking(vararg timers: CookTimerUi) = CookModeState(
        loading = false,
        recipe = previewCookRecipe.copy(
            title = UiText.Dynamic("Lasagna"),
            instructions = listOf("Chop", "Bake").map {
                InstructionUi(id = it, title = null, summary = UiText.Dynamic(it), text = it)
            },
        ),
        phase = CookPhase.STEPS,
        stepIndex = 1,
        nowMillis = now,
        timers = timers.toList(),
    )

    private fun ComposeUiTest.show(state: CookModeState, wide: Boolean = false) = setContent {
        OpenSimmerTheme {
            if (wide) {
                WideCookingBar(state, onEvent = { events += it }, onOpen = { opened++ })
            } else {
                CookingBar(state, onEvent = { events += it }, onOpen = { opened++ })
            }
        }
    }

    @Test
    fun withoutATimerItSaysWhereTheCookIs() = runDesktopComposeUiTest(412, 200) {
        show(cooking())
        onNodeWithText("Step 2 of 2 · Bake").assertIsDisplayed()
        onNodeWithText("Lasagna").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun theTimerThatEndsFirstCanBePaused() = runDesktopComposeUiTest(412, 200) {
        show(cooking(roast, rice))
        onNodeWithText("9:00").assertIsDisplayed()
        onNodeWithText("Step 2 of 2 · 2 timers").assertIsDisplayed()
        onNodeWithContentDescription("Pause Rice").performClick()
        assertEquals(listOf<CookModeIntent>(CookModeIntent.PauseTimer("rice")), events)
    }

    @Test
    fun aFinishedTimerCanGetAMinuteOrBeCleared() = runDesktopComposeUiTest(412, 200) {
        show(cooking(rice, eggs))
        onNodeWithText("Eggs is done").assertIsDisplayed()
        onNodeWithContentDescription("Add 1 minute to Eggs").performClick()
        onNodeWithContentDescription("Dismiss Eggs").performClick()
        assertEquals(listOf(CookModeIntent.AddMinute("eggs"), CookModeIntent.RemoveTimer("eggs")), events)
    }

    @Test
    fun aWideWindowShowsEveryTimer() = runDesktopComposeUiTest(1300, 200) {
        show(cooking(roast, rice, eggs), wide = true)
        onNodeWithText("18:42").assertIsDisplayed()
        onNodeWithText("9:00").assertIsDisplayed()
        onNodeWithText("Done").assertIsDisplayed()
        onNodeWithContentDescription("Pause Roast").performClick()
        onNodeWithText("Back to cooking").performClick()
        assertEquals(listOf<CookModeIntent>(CookModeIntent.PauseTimer("roast")), events)
        assertEquals(1, opened)
    }
}
