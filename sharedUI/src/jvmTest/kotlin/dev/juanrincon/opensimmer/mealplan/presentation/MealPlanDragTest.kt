package dev.juanrincon.opensimmer.mealplan.presentation

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.mealplan.domain.PlannedRecipe
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanIntent
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanState
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MealPlanDragTest {

    /** Monday 2026-11-23, the first column. */
    private val monday = LocalDate(2026, 11, 23)
    private val events = mutableListOf<MealPlanIntent>()
    private val opened = mutableListOf<String>()

    private fun entry(type: MealType, endDate: LocalDate? = null) = MealPlanEntry(
        id = 1, groupId = "g", userId = "u", date = monday, endDate = endDate, type = type,
        title = "", text = "", recipe = PlannedRecipe("r1", "Carbonara", 4.0, ""), recipeScale = 1.0,
    )

    private var state by mutableStateOf(MealPlanState())

    private fun ComposeUiTest.show(entry: MealPlanEntry, offline: Boolean = false, height: Int = 760) {
        state = MealPlanState(
            today = monday, selectedDate = monday, entries = listOf(entry), isLoading = false, isOffline = offline,
        )
        val actions = PlanActions(
            onEvent = { events += it },
            onOpenRecipe = { opened += it },
            onPlan = { _, _ -> },
            onEdit = {},
            onAddToList = { _, _ -> },
        )
        setContent {
            MaterialTheme { MealPlanDesktop(state, actions, SnackbarHostState(), Modifier.requiredSize(1000.dp, height.dp)) }
        }
    }

    /** One column to the right: 1000dp board, 104dp labels, 7 gaps of 8dp, 7 columns. */
    private val column = (1000f - 104f - 56f) / 7f + 8f

    private fun ComposeUiTest.dragCard(by: Offset) = onNodeWithText("Carbonara").performMouseInput {
        moveTo(center)
        press()
        repeat(10) { moveBy(by / 10f) }
        release()
    }

    @Test
    fun draggingWithTheMouseMovesTheCardToAnotherDay() = runComposeUiTest {
        show(entry(MealType.Breakfast))
        dragCard(Offset(column * density.density * 2, 0f))
        waitForIdle()
        assertEquals(listOf<MealPlanIntent>(MealPlanIntent.Move(1, LocalDate(2026, 11, 25), MealType.Breakfast)), events)
        assertEquals(emptyList(), opened)
    }

    @Test
    fun droppingUsesTheDaysOnScreenAfterChangingWeek() = runComposeUiTest {
        show(entry(MealType.Breakfast))
        waitForIdle()
        val nextMonday = LocalDate(2026, 11, 30)
        state = state.copy(selectedDate = nextMonday, entries = listOf(entry(MealType.Breakfast).copy(date = nextMonday)))
        waitForIdle()
        dragCard(Offset(column * density.density, 0f))
        waitForIdle()
        assertEquals(listOf<MealPlanIntent>(MealPlanIntent.Move(1, LocalDate(2026, 12, 1), MealType.Breakfast)), events)
    }

    @Test
    fun droppingOnAnotherRowChangesTheMeal() = runComposeUiTest {
        show(entry(MealType.Breakfast))
        dragCard(Offset(0f, 150f * density.density))
        waitForIdle()
        assertEquals(listOf<MealPlanIntent>(MealPlanIntent.Move(1, monday, MealType.Lunch)), events)
    }

    @Test
    fun anAnyDayCardCanBeDroppedOnTheBoard() = runComposeUiTest {
        show(entry(MealType.Dinner, endDate = LocalDate(2026, 11, 29)))
        dragCard(Offset(column * density.density, 200f * density.density))
        waitForIdle()
        assertEquals(1, events.filterIsInstance<MealPlanIntent.Move>().size)
    }

    @Test
    fun droppingInPlaceOrOutsideTheBoardDoesNothing() = runComposeUiTest {
        show(entry(MealType.Breakfast))
        dragCard(Offset(20f * density.density, 0f))
        dragCard(Offset(0f, -200f * density.density))
        waitForIdle()
        assertEquals(emptyList(), events)
        assertEquals(emptyList(), opened)
    }

    @Test
    fun aClickStillOpensTheRecipe() = runComposeUiTest {
        show(entry(MealType.Breakfast))
        onNodeWithText("Carbonara").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("r1"), opened)
        assertEquals(emptyList(), events)
    }

    @Test
    fun cardsStayPutWhileOffline() = runComposeUiTest {
        show(entry(MealType.Breakfast), offline = true)
        dragCard(Offset(column * density.density, 0f))
        waitForIdle()
        assertEquals(emptyList(), events)
    }

    @Test
    fun aFingerHoldsTheCardBeforeDraggingIt() = runComposeUiTest {
        show(entry(MealType.Breakfast))
        val distance = Offset(column * density.density, 0f)
        onNodeWithText("Carbonara").performTouchInput {
            down(center)
            repeat(10) { moveBy(distance / 10f) }
            up()
        }
        waitForIdle()
        assertEquals(emptyList(), events)

        onNodeWithText("Carbonara").performTouchInput {
            down(center)
            advanceEventTime(1_000)
            repeat(10) { moveBy(distance / 10f) }
            up()
        }
        waitForIdle()
        assertEquals(listOf<MealPlanIntent>(MealPlanIntent.Move(1, LocalDate(2026, 11, 24), MealType.Breakfast)), events)
    }

    @Test
    fun holdingACardAtTheBottomEdgeScrollsTheBoard() = runComposeUiTest {
        show(entry(MealType.Breakfast), height = 420)
        val label = onNodeWithText("Breakfast")
        val before = label.fetchSemanticsNode().positionInRoot.y
        val bottom = onRoot().fetchSemanticsNode().size.height
        val card = onNodeWithText("Carbonara")
        val cardTop = card.fetchSemanticsNode().positionInRoot.y
        card.performMouseInput {
            moveTo(center)
            press()
            val distance = bottom - 20f * density - (cardTop + center.y)
            repeat(10) { moveBy(Offset(0f, distance / 10f)) }
        }
        waitForIdle()
        assertTrue(label.fetchSemanticsNode().positionInRoot.y < before)
        // Up from the space below the board onto its last row, which started out of sight.
        card.performMouseInput {
            moveBy(Offset(0f, -120f * density))
            release()
        }
        waitForIdle()
        assertEquals(listOf<MealPlanIntent>(MealPlanIntent.Move(1, monday, MealType.Side)), events)
    }
}
