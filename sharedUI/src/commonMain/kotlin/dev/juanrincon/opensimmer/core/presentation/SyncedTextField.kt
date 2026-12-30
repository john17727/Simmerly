package dev.juanrincon.opensimmer.core.presentation

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.time.Duration.Companion.seconds

/**
 * A text field's own text, kept in step with a value held elsewhere (a view model, usually).
 *
 * A field that takes its text straight from a view model shows each letter only once it has been
 * there and back, off the main thread. Typing faster than that puts the field back to an older text
 * with the cursor in the wrong place, and letters end up out of order. Here the field's text is its
 * own: what is typed stays, and goes out through `onValueChange`.
 */
@Stable
internal class SyncedText(val field: TextFieldState, initial: String, private val onValueChange: (String) -> Unit) {
    /** What the field and the value last agreed on, or the last text sent out. */
    private var known = initial

    /** Texts sent out that haven't come back as the value yet, oldest first. */
    private val sent = ArrayDeque<String>()

    private val text get() = field.text.toString()

    /** Sends out what was typed since the last time, if anything. */
    fun report() {
        val typed = text
        if (typed == known) return
        known = typed
        sent.addLast(typed)
        onValueChange(typed)
    }

    /** The value changed: either something typed coming back, or a change made elsewhere. */
    fun receive(value: String) {
        val echo = sent.indexOf(value)
        // The ones before it were skipped: a StateFlow only passes on its latest value.
        if (echo >= 0) repeat(echo + 1) { sent.removeFirst() } else accept(value)
    }

    /** Takes [value] over whatever the field says. */
    fun accept(value: String) {
        sent.clear()
        known = value
        if (value != text) field.setTextAndPlaceCursorAtEnd(value)
    }
}

/** Remembers a [SyncedText] for [value], for fields that need their [SyncedText.field] directly. */
@Composable
internal fun rememberSyncedText(value: String, onValueChange: (String) -> Unit): SyncedText {
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val field = rememberTextFieldState(value)
    val synced = remember(field) { SyncedText(field, value) { currentOnValueChange(it) } }
    LaunchedEffect(synced, value) { synced.receive(value) }
    LaunchedEffect(synced) { snapshotFlow { field.text.toString() }.collect { synced.report() } }
    // The value has the last word. Once typing stops they normally agree already, unless what was
    // typed was turned down, or cleared again too quickly for the value to be seen changing.
    LaunchedEffect(synced) {
        snapshotFlow { field.text.toString() to currentValue }.collectLatest { [text, latest] ->
            if (text != latest) {
                delay(SETTLE_AFTER)
                synced.accept(latest)
            }
        }
    }
    return synced
}

private val SETTLE_AFTER = 1.seconds

/**
 * An [OutlinedTextField] for a value held in a view model. Use it instead of Material's own
 * `value`/`onValueChange` one, which garbles fast typing (see [SyncedText]).
 */
@Composable
internal fun SyncedOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    inputTransformation: InputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE,
    labelPosition: TextFieldLabelPosition = TextFieldLabelPosition.Cutout(),
    shape: Shape = OutlinedTextFieldDefaults.shape,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
) {
    val synced = rememberSyncedText(value, onValueChange)
    OutlinedTextField(
        state = synced.field,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        labelPosition = labelPosition,
        label = label?.let { { it() } },
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        inputTransformation = inputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction?.reportingFirst(synced),
        lineLimits = lineLimits(singleLine, minLines, maxLines),
        shape = shape,
        colors = colors,
    )
}

/** The filled [TextField] counterpart of [SyncedOutlinedTextField]. */
@Composable
internal fun SyncedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = LocalTextStyle.current,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    singleLine: Boolean = false,
    shape: Shape = TextFieldDefaults.shape,
    colors: TextFieldColors = TextFieldDefaults.colors(),
) {
    val synced = rememberSyncedText(value, onValueChange)
    TextField(
        state = synced.field,
        modifier = modifier,
        textStyle = textStyle,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction?.reportingFirst(synced),
        lineLimits = lineLimits(singleLine, minLines = 1, maxLines = Int.MAX_VALUE),
        shape = shape,
        colors = colors,
    )
}

/** Keyboards can send the last word and the action together: the word has to go out first. */
private fun KeyboardActionHandler.reportingFirst(synced: SyncedText) = KeyboardActionHandler { performDefault ->
    synced.report()
    onKeyboardAction(performDefault)
}

private fun lineLimits(singleLine: Boolean, minLines: Int, maxLines: Int): TextFieldLineLimits =
    if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(minLines, maxLines)
