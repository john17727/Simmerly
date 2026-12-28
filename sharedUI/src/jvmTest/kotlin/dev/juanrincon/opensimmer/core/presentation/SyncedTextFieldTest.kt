package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SyncedTextFieldTest {

    /** Stands in for a view model: takes each change in turn and is [DELAY] late with every one. */
    private class SlowViewModel(initial: String = "", private val reduce: (String) -> String = { it }) {
        var value by mutableStateOf(initial)
        val received = mutableListOf<String>()
        private val changes = Channel<String>(Channel.UNLIMITED)

        fun onChange(text: String) {
            received += text
            changes.trySend(text)
        }

        @Composable
        fun Run() = LaunchedEffect(Unit) {
            for (change in changes) {
                delay(DELAY)
                value = reduce(change)
            }
        }
    }

    private fun ComposeUiTest.show(vm: SlowViewModel, onDone: () -> Unit = {}) = setContent {
        vm.Run()
        SyncedOutlinedTextField(
            value = vm.value,
            onValueChange = vm::onChange,
            singleLine = true,
            onKeyboardAction = { onDone() },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.testTag(FIELD),
        )
    }

    private val ComposeUiTest.field get() = onNodeWithTag(FIELD)

    /** Types a letter at a time, faster than the view model answers. */
    private fun ComposeUiTest.type(text: String) {
        mainClock.autoAdvance = false
        text.forEach {
            field.performTextInput(it.toString())
            mainClock.advanceTimeBy(DELAY / 3)
        }
        mainClock.autoAdvance = true
    }

    /** Lets the view model answer everything it has been sent; waiting for idle doesn't. */
    private fun ComposeUiTest.catchUp() {
        mainClock.advanceTimeBy(DELAY * 30)
        waitForIdle()
    }

    @Test
    fun fastTypingStaysInOrder() = runComposeUiTest {
        val vm = SlowViewModel()
        show(vm)
        type(SENTENCE)
        field.assertTextEquals(SENTENCE)
        catchUp()
        field.assertTextEquals(SENTENCE)
        assertEquals(SENTENCE, vm.value)
    }

    @Test
    fun aChangeFromOutsideReplacesTheText() = runComposeUiTest {
        val vm = SlowViewModel("before")
        show(vm)
        field.assertTextEquals("before")
        vm.value = "after"
        waitForIdle()
        field.assertTextEquals("after")
        // It came from there, so it isn't sent back.
        assertEquals(emptyList(), vm.received)
        type("!")
        catchUp()
        assertEquals("after!", vm.value)
    }

    @Test
    fun clearingItAfterTypingEmptiesTheField() = runComposeUiTest {
        val vm = SlowViewModel()
        show(vm)
        // Empty once already while typing, so the clear below isn't taken for that one coming back.
        type("a")
        field.performTextClearance()
        type("milk")
        catchUp()
        vm.value = ""
        waitForIdle()
        field.assertTextEquals("")
    }

    @Test
    fun textTheViewModelTurnsDownIsTakenBackOut() = runComposeUiTest {
        val vm = SlowViewModel("12", reduce = { it.filter(Char::isDigit) })
        show(vm)
        field.performTextInput("a")
        catchUp()
        field.assertTextEquals("12")
    }

    @Test
    fun theKeyboardsActionComesAfterTheTextBeforeIt() = runComposeUiTest {
        val vm = SlowViewModel()
        var receivedAtDone: List<String>? = null
        show(vm) { receivedAtDone = vm.received.toList() }
        mainClock.autoAdvance = false
        field.performTextInput("milk")
        field.performImeAction()
        assertEquals("milk", receivedAtDone?.last())
    }

    private companion object {
        const val FIELD = "field"
        const val DELAY = 90L
        const val SENTENCE = "This is a note"
    }
}
