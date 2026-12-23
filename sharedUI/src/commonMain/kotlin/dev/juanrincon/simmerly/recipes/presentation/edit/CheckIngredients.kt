package dev.juanrincon.simmerly.recipes.presentation.edit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.juanrincon.simmerly.core.presentation.BackHandler
import dev.juanrincon.simmerly.recipes.domain.markdownToPlainText
import dev.juanrincon.simmerly.recipes.edit.domain.CheckLine
import dev.juanrincon.simmerly.recipes.edit.domain.EditUnit
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReader
import dev.juanrincon.simmerly.recipes.edit.domain.KnownFood
import dev.juanrincon.simmerly.recipes.edit.domain.amountText
import dev.juanrincon.simmerly.recipes.edit.domain.displayText
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckPhase
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckPicker
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckSetup
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckState
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ParseMode
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditState
import dev.juanrincon.simmerly.theme.amber
import kotlin.math.roundToInt

/**
 * Checking what the server read, over the editor: a panel on a phone, a dialog with the list beside
 * the ingredient on wider layouts. Where it is lives in [state], so folding keeps the place. Neither
 * closes on a swipe or a tap outside, which would throw the checking away, and back goes up one
 * screen before it closes anything.
 *
 * [onClose] leaves without changing the recipe; [onDone] follows adding the ingredients.
 */
@Composable
internal fun CheckIngredients(
    state: RecipeEditState,
    onEvent: (RecipeEditIntent) -> Unit,
    snackbarHostState: SnackbarHostState,
    onClose: (ParseMode) -> Unit,
    onDone: () -> Unit,
) {
    val check = state.check
    val back = {
        when {
            check == null -> Unit
            check.picker != null -> onEvent(CheckIntent.PickerClosed)
            check.current != null -> onEvent(CheckIntent.BackToList)
            else -> onClose(check.mode)
        }
    }
    if (LocalEditLayout.current.wide) {
        if (check != null) CheckDialog(state, check, onEvent, snackbarHostState, onBack = back, onClose = { onClose(check.mode) }, onDone = onDone)
        return
    }
    BackHandler(enabled = check != null, onBack = back)
    // Still drawn while it slides away.
    var last by remember { mutableStateOf(check) }
    SideEffect { if (check != null) last = check }
    val shown = check ?: last

    AnimatedVisibility(check != null, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                .pointerInput(Unit) { detectTapGestures {} },
        )
    }
    AnimatedVisibility(check != null, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures {} }
                    .semantics { paneTitle = "Check ingredients" },
            ) {
                Box {
                    if (shown != null) CheckPanel(state, shown, onEvent, onClose, onDone)
                    // The editor's own is behind this.
                    if (check != null) SnackbarHost(
                        snackbarHostState,
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = 72.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckPanel(
    state: RecipeEditState,
    check: CheckState,
    onEvent: (RecipeEditIntent) -> Unit,
    onClose: (ParseMode) -> Unit,
    onDone: () -> Unit,
) {
    val listState = rememberLazyListState()
    val close = { onClose(check.mode) }
    Column(Modifier.fillMaxSize().padding(top = 12.dp).navigationBarsPadding().imePadding()) {
        val line = check.current
        when {
            check.phase == CheckPhase.Reading -> ReadingScreen(check, close)
            check.phase == CheckPhase.Failed -> FailedScreen(
                check = check,
                setup = state.checkSetup,
                onEvent = onEvent,
                onAddAsText = {
                    onEvent(CheckIntent.AddAsText)
                    onDone()
                },
                onClose = close,
            )
            line == null -> LineList(
                check, state.checkSetup, onEvent, listState,
                onApply = {
                    onEvent(CheckIntent.Apply)
                    onDone()
                },
                onClose = close,
            )
            check.picker != null -> CheckPickerScreen(state, check, check.picker!!, onEvent)
            else -> key(line.key) {
                OneLine(state, check, line, onEvent)
            }
        }
    }
}

@Composable
private fun PanelTitle(title: String, trailing: @Composable () -> Unit = {}) {
    // With large text the button goes under the title instead of breaking its words.
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 24.dp, end = 12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        trailing()
    }
}

/** Wraps rather than squeezing its buttons when the text is large. */
@Composable
private fun Footer(content: @Composable FlowRowScope.() -> Unit) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        content = content,
    )
}

internal val CheckState.closeLabel: String get() = if (mode == ParseMode.Paste) "Back" else "Cancel"

private fun ingredients(count: Int) = "$count ${if (count == 1) "ingredient" else "ingredients"}"

// Reading

@Composable
private fun ColumnScope.ReadingScreen(check: CheckState, onClose: () -> Unit) {
    PanelTitle("Check ingredients")
    ReadingMessage(check)
    Footer { TextButton(onClick = onClose) { Text(check.closeLabel) } }
}

@Composable
internal fun ColumnScope.ReadingMessage(check: CheckState) = Message(
    title = "Reading ${ingredients(check.sources.size)}",
    text = "Your server is splitting each line into amount, unit and food.",
    icon = { CircularProgressIndicator(Modifier.size(40.dp)) },
)

@Composable
private fun ColumnScope.FailedScreen(
    check: CheckState,
    setup: CheckSetup,
    onEvent: (RecipeEditIntent) -> Unit,
    onAddAsText: () -> Unit,
    onClose: () -> Unit,
) {
    PanelTitle("Check ingredients")
    FailedMessage(check, setup, onEvent)
    Footer {
        TextButton(onClick = onClose) { Text(check.closeLabel) }
        Spacer(Modifier.weight(1f))
        if (check.mode == ParseMode.Paste) TextButton(onClick = onAddAsText) { Text("Add as plain text") }
    }
}

@Composable
internal fun ColumnScope.FailedMessage(check: CheckState, setup: CheckSetup, onEvent: (RecipeEditIntent) -> Unit) = Message(
    title = "The ingredients couldn’t be read",
    text = "Your server didn’t finish. Nothing in your recipe changed. Try again, or read them another way.",
    icon = {
        Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
    },
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        ReadAgain(all = true, check, setup, onEvent) { open -> OutlinedButton(onClick = open) { Text("Read another way") } }
        Button(onClick = { onEvent(CheckIntent.ReadAllAgain()) }) { Text("Try again") }
    }
}

@Composable
internal fun ColumnScope.Message(title: String?, text: String, icon: @Composable () -> Unit, actions: @Composable () -> Unit = {}) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(32.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        icon()
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 300.dp),
            )
        }
        actions()
    }
}

// The list

@Composable
private fun ColumnScope.LineList(
    check: CheckState,
    setup: CheckSetup,
    onEvent: (RecipeEditIntent) -> Unit,
    listState: LazyListState,
    onApply: () -> Unit,
    onClose: () -> Unit,
) {
    val left = check.leftToCheck
    PanelTitle("Check ingredients") { ReadAgain(all = true, check, setup, onEvent) { open -> ReadAgainButton("Read again", open) } }
    CheckCounts(check, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        modifier = Modifier.weight(1f).fillMaxWidth(),
    ) {
        lines(check, onEvent)
    }
    Footer {
        TextButton(onClick = onClose) { Text(check.closeLabel) }
        Spacer(Modifier.weight(1f))
        if (left > 0) {
            TextButton(onClick = onApply) { Text("Skip the rest") }
            Button(onClick = { onEvent(CheckIntent.Start) }) { Text("Check $left") }
        } else {
            Button(onClick = onApply) { Text(check.applyLabel) }
        }
    }
}

internal val CheckState.applyLabel: String
    get() = when {
        keptCount == 0 -> "Done"
        mode == ParseMode.Paste -> "Add ${ingredients(keptCount)}"
        else -> "Use these $keptCount"
    }

@Composable
internal fun CheckCounts(check: CheckState, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val left = check.leftToCheck
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        CountChip("${check.lines.size - left} ready", Icons.Outlined.CheckCircle, scheme.tertiaryContainer, scheme.onTertiaryContainer)
        if (left > 0) {
            val [container, content] = amber()
            CountChip("$left to check", Icons.Outlined.ErrorOutline, container, content)
        }
    }
}

/** Both groups of lines. With [selecting] the open one is marked, as it shows beside the list. */
internal fun LazyListScope.lines(check: CheckState, onEvent: (RecipeEditIntent) -> Unit, selecting: Boolean = false) {
    val open = if (selecting) check.current?.key else null
    lines(if (check.leftToCheck > 0) "Needs a look" else "You checked these", check.flagged, onEvent, selecting, open)
    lines("Read without problems", check.ready, onEvent, selecting, open)
}

private fun LazyListScope.lines(
    title: String,
    lines: List<CheckLine>,
    onEvent: (RecipeEditIntent) -> Unit,
    selecting: Boolean,
    open: String?,
) {
    if (lines.isEmpty()) return
    item(key = title) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
        )
    }
    items(lines, key = { it.key }) { line ->
        LineRow(line, selected = if (selecting) line.key == open else null) { onEvent(CheckIntent.Open(line.key)) }
    }
}

@Composable
internal fun ReadAgainButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(label, Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun CountChip(text: String, icon: ImageVector, container: Color, content: Color) {
    Surface(color = container, contentColor = content, shape = CircleShape) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.heightIn(min = 32.dp).padding(start = 8.dp, end = 12.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** [selected] is null where rows open a screen of their own. */
@Composable
private fun LineRow(line: CheckLine, selected: Boolean?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val [amberContainer, amberContent] = amber()
    val needsCheck = line.needsCheck
    val asWritten = needsCheck || line.asText || line.removed
    val item = if (asWritten) null else line.toItem()
    val [icon, tint] = when {
        line.removed -> Icons.Outlined.Delete to scheme.onSurfaceVariant
        line.asText -> Icons.Outlined.TextFields to scheme.onSurfaceVariant
        needsCheck -> Icons.Outlined.ErrorOutline to amberContent
        else -> Icons.Outlined.CheckCircle to scheme.tertiary
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = when {
            selected == true -> scheme.primaryContainer.copy(alpha = 0.6f)
            needsCheck -> amberContainer.copy(alpha = 0.5f)
            else -> Color.Transparent
        },
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
            .semantics { if (selected != null) this.selected = selected },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    buildAnnotatedString {
                        val amount = item?.amountText().orEmpty()
                        val text = item?.displayText()?.markdownToPlainText() ?: line.input
                        if (amount.isNotEmpty() && text.startsWith(amount)) {
                            withStyle(SpanStyle(color = scheme.primary, fontWeight = FontWeight.SemiBold)) { append(amount) }
                            append(text.removePrefix(amount))
                        } else append(text)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (line.removed) scheme.onSurfaceVariant else scheme.onSurface,
                    textDecoration = if (line.removed) TextDecoration.LineThrough else null,
                )
                item?.substitutionText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
                Text(
                    line.status(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (needsCheck) amberContent else scheme.onSurfaceVariant,
                    maxLines = if (asWritten) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected == null) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.outline, modifier = Modifier.size(20.dp))
            }
        }
    }
}

private fun CheckLine.status(): String = when {
    removed -> "Removed"
    asText -> "Stays as plain text"
    !needsCheck -> input
    foodIsMissing -> "New food: $missingFood"
    unitIsMissing -> "New unit: $missingUnit"
    food == null -> "No food found"
    isUnsure -> "Not sure about this one"
    else -> "Ready for your OK"
}

// One ingredient

@Composable
private fun ColumnScope.OneLine(
    state: RecipeEditState,
    check: CheckState,
    line: CheckLine,
    onEvent: (RecipeEditIntent) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val flagged = check.flagged
    val out = line.asText || line.removed
    PickerHeader(line.title, backLabel = "Back to all ingredients", onBack = { onEvent(CheckIntent.BackToList) }) {
        if (line.flagged) Text(
            check.position(line),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
    }
    if (line.flagged) Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp).clearAndSetSemantics {},
    ) {
        flagged.forEach {
            val color = if (it.key == line.key) scheme.primary else if (it.needsCheck) scheme.outlineVariant else scheme.tertiary
            Box(Modifier.weight(1f).height(4.dp).background(color, CircleShape))
        }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp),
    ) {
        SourceCard(check, line, state.checkSetup, onEvent)
        if (out) OutCard(line, onRestore = { onEvent(CheckIntent.Restore) })
        else LineFields(state, check, line, onEvent)
    }
    Footer {
        if (!out) {
            LeaveOutButtons(onEvent)
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = { onEvent(CheckIntent.Next) }) { Text(if (check.hasNext) "Next" else "Done") }
    }
}

internal val CheckLine.title: String get() = if (flagged) "Check ingredient" else "Edit ingredient"

/** "2 of 4", among the ones that needed a look. */
internal fun CheckState.position(line: CheckLine): String = "${flagged.indexOfFirst { it.key == line.key } + 1} of ${flagged.size}"

@Composable
internal fun LeaveOutButtons(onEvent: (RecipeEditIntent) -> Unit) {
    TextButton(onClick = { onEvent(CheckIntent.KeepAsText) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
        Icon(Icons.Outlined.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
        Text("Keep as text", Modifier.padding(start = 6.dp))
    }
    TextButton(
        onClick = { onEvent(CheckIntent.Remove) },
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
        Text("Remove", Modifier.padding(start = 6.dp))
    }
}

/** The line as it was written, and how sure the server is about it. */
@Composable
internal fun SourceCard(check: CheckState, line: CheckLine, setup: CheckSetup, onEvent: (RecipeEditIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surfaceContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("From the recipe", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Text(line.input, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic, modifier = Modifier.padding(end = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                line.confidence?.let { confidence ->
                    val color = if (line.isUnsure) amber().second else scheme.onSurfaceVariant
                    Icon(
                        if (line.isUnsure) Icons.AutoMirrored.Outlined.HelpOutline else Icons.Outlined.CheckCircle,
                        contentDescription = null, tint = color, modifier = Modifier.size(18.dp),
                    )
                    Text("${(confidence * 100).roundToInt()}% sure", style = MaterialTheme.typography.bodySmall, color = color)
                }
                Spacer(Modifier.weight(1f))
                if (check.isRereading) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Reading…", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 8.dp))
                } else ReadAgain(all = false, check, setup, onEvent) { open -> ReadAgainButton("Read again", open) }
            }
        }
    }
}

@Composable
internal fun OutCard(line: CheckLine, onRestore: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                if (line.removed) "This one is left out of the recipe."
                else "Stays exactly as written. It won’t scale with servings or group on shopping lists.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = onRestore) { Text(if (line.removed) "Put it back" else "Split it up instead") }
        }
    }
}

/**
 * The fields of one line. On wide layouts the pickers open under their fields, which needs the
 * whole [state]; on desktop the first three share a row, unless large text needs the room.
 */
@Composable
internal fun LineFields(state: RecipeEditState, check: CheckState, line: CheckLine, onEvent: (RecipeEditIntent) -> Unit) {
    val setup = state.checkSetup
    val fontScale = LocalDensity.current.fontScale
    val oneRow = LocalEditLayout.current == EditLayout.Desk && fontScale <= 1.3f
    if (!line.isUnsettled && !line.done) {
        if (line.food == null) Notice("Your server didn’t find a food in this one. Choose one, or keep it as text.")
        else if (line.isUnsure) Notice("Your server wasn’t sure how to split this one. Check each field.")
    }
    val amount = @Composable { modifier: Modifier ->
        OutlinedTextField(
            value = line.quantity,
            onValueChange = { onEvent(CheckIntent.QuantityChanged(it)) },
            label = { Text("Amount", maxLines = 1) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = modifier,
        )
    }
    val unit = @Composable { modifier: Modifier ->
        PickerAnchor(state, check, CheckPicker.Unit, onEvent, modifier, width = 280.dp) {
            PickerField(
                label = if (line.unit != null && line.unit?.id == null) "Unit (new)" else "Unit",
                value = line.unit?.name ?: if (line.unitIsMissing) "Choose a unit" else "No unit",
                modifier = Modifier.fillMaxWidth(),
                attention = line.unitIsMissing,
            ) {
                onEvent(RecipeEditIntent.LoadUnits)
                onEvent(CheckIntent.PickerOpened(CheckPicker.Unit))
            }
        }
    }
    val food = @Composable { modifier: Modifier ->
        PickerAnchor(state, check, CheckPicker.Food, onEvent, modifier) {
            PickerField(
                label = if (line.food != null && line.food?.id == null) "Food (new)" else "Food",
                value = line.food?.name ?: "Choose a food",
                modifier = Modifier.fillMaxWidth(),
                attention = line.food == null,
            ) { onEvent(CheckIntent.PickerOpened(CheckPicker.Food)) }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (oneRow) {
            amount(Modifier.width(104.dp))
            unit(Modifier.width(216.dp))
            food(Modifier.weight(1f))
        } else {
            amount(Modifier.width(112.dp * fontScale.coerceIn(1f, 1.4f)))
            unit(Modifier.weight(1f))
        }
    }
    if (line.unitIsMissing) Notice("“${line.missingUnit}” isn’t one of your units yet.") {
        if (setup.canCreate) NoticeButton("Create unit", create = true) { onEvent(CheckIntent.UnitCreated()) }
        NoticeButton("Use no unit") { onEvent(CheckIntent.UnitPicked(null)) }
    }
    if (!oneRow) food(Modifier.fillMaxWidth())
    if (line.foodIsMissing) {
        val suggestion = check.suggestion
        Notice("“${line.missingFood}” isn’t one of your foods yet.") {
            if (suggestion != null) NoticeButton("Use ${suggestion.food.name.lowercase()}") { onEvent(CheckIntent.SuggestionUsed) }
            if (setup.canCreate) NoticeButton("Create food", create = true) { onEvent(CheckIntent.FoodCreated()) }
            if (suggestion == null) NoticeButton("Keep as text") { onEvent(CheckIntent.KeepAsText) }
        }
    }
    val standsInFor = line.standsInFor
    if (standsInFor != null && setup.canCreate) Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = line.remember, role = Role.Checkbox) { onEvent(CheckIntent.RememberToggled) },
    ) {
        Checkbox(checked = line.remember, onCheckedChange = null)
        Text("Next time, read “$standsInFor” as ${line.food?.name?.lowercase()}", style = MaterialTheme.typography.bodyMedium)
    }
    OutlinedTextField(
        value = line.note,
        onValueChange = { onEvent(CheckIntent.NoteChanged(it)) },
        label = { Text("Note") },
        placeholder = { Text("chopped, room temperature…") },
        modifier = Modifier.fillMaxWidth(),
    )
    line.leftover?.let { leftover ->
        OutlinedButton(onClick = { onEvent(CheckIntent.LeftoverAdded) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Add “$leftover” to the note", Modifier.padding(start = 6.dp))
        }
    }
    SubstitutionsBlock(
        substitutions = line.substitutions,
        onAdd = { onEvent(CheckIntent.SubstitutionAdded) },
        onPickFood = { onEvent(CheckIntent.PickerOpened(CheckPicker.Substitute(it))) },
        onNoteChange = { index, text -> onEvent(CheckIntent.SubstitutionNoteChanged(index, text)) },
        onRemove = { onEvent(CheckIntent.SubstitutionRemoved(it)) },
        // Upwards, away from the end of the dialog.
        foodAnchor = { index, modifier, field ->
            PickerAnchor(state, check, CheckPicker.Substitute(index), onEvent, modifier, width = 320.dp, above = true) { field() }
        },
    )
    ShowsAs(line.preview())
}

@Composable
private fun Notice(text: String, actions: (@Composable FlowRowScope.() -> Unit)? = null) {
    val [container, content] = amber()
    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            actions?.let { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), content = it) }
        }
    }
}

@Composable
private fun NoticeButton(text: String, create: Boolean = false, onClick: () -> Unit) {
    val content = amber().second
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = content),
        border = BorderStroke(1.dp, content.copy(alpha = 0.5f)),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        if (create) Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
        Text(text)
    }
}

// Pickers

@Composable
private fun ColumnScope.CheckPickerScreen(
    state: RecipeEditState,
    check: CheckState,
    picker: CheckPicker,
    onEvent: (RecipeEditIntent) -> Unit,
) {
    PickerHeader(picker.title, onBack = { onEvent(CheckIntent.PickerClosed) })
    PickerContent(state, check, picker, onEvent)
}

internal val CheckPicker.title: String
    get() = when (this) {
        CheckPicker.Unit -> "Choose a unit"
        CheckPicker.Food -> "Choose a food"
        is CheckPicker.Substitute -> "Substitute food"
    }

/** The search field, what it finds and "Create …", for the phone's screen and the dropdowns. */
@Composable
internal fun ColumnScope.PickerContent(
    state: RecipeEditState,
    check: CheckState,
    picker: CheckPicker,
    onEvent: (RecipeEditIntent) -> Unit,
    searchModifier: Modifier = Modifier.padding(horizontal = 24.dp),
) {
    val line = check.current ?: return
    val wide = LocalEditLayout.current.wide
    val typed = check.query.isNotBlank()
    SearchField(
        value = check.query,
        onChange = { onEvent(CheckIntent.QueryChanged(it)) },
        placeholder = if (picker == CheckPicker.Unit) "Search units" else "Search foods",
        loading = check.book == null && picker != CheckPicker.Unit && state.isSearchingFoods,
        modifier = searchModifier,
    )
    // Without the full list, a name the server just found isn't new either.
    val known = if (picker == CheckPicker.Unit) state.units.map { it.name } else state.foodResults.map { it.name }
    val creatable = check.creatableName?.takeIf { name ->
        state.checkSetup.canCreate && (check.book != null || known.none { it.equals(name, ignoreCase = true) })
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
        if (picker == CheckPicker.Unit) {
            pickerTitle(if (typed) "Results" else "All units")
            if (!typed) item {
                PickOption("No unit", "For things you count, like 2 lemons".takeUnless { wide }, line.unit == null && !line.unitIsMissing) {
                    onEvent(CheckIntent.UnitPicked(null))
                }
            }
            items(check.units(state.units)) { unit ->
                PickOption(unit.name, unit.abbreviation.takeIf { it.isNotBlank() && it != unit.name }, line.unit == unit) {
                    onEvent(CheckIntent.UnitPicked(unit))
                }
            }
        } else {
            val selected = if (picker is CheckPicker.Substitute) line.substitutions.getOrNull(picker.index)?.food else line.food
            val choices = check.foodChoices(state.foodResults)
            val pick: (KnownFood) -> Unit = { onEvent(CheckIntent.FoodPicked(it.food)) }
            if (choices.closest.isNotEmpty()) {
                pickerTitle("Closest matches")
                items(choices.closest) { FoodRow(it, it.food == selected, pick) }
            }
            if (picker is CheckPicker.Substitute && !typed || choices.others.isNotEmpty()) pickerTitle(if (typed) "Results" else "All foods")
            if (picker is CheckPicker.Substitute && !typed) item {
                PickOption("No food, just the note", null, selected == null) { onEvent(CheckIntent.FoodPicked(null)) }
            }
            items(choices.others) { FoodRow(it, it.food == selected, pick) }
        }
    }
    if (creatable != null) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val kind = if (picker == CheckPicker.Unit) "unit" else "food"
        CreateRow(creatable, "Adds a $kind for everyone when you save".takeUnless { wide }) {
            onEvent(if (picker == CheckPicker.Unit) CheckIntent.UnitCreated(creatable) else CheckIntent.FoodCreated(creatable))
        }
    }
}

/** The units to pick from: the ones read with the ingredients, or the editor's own if those didn't load. */
private fun CheckState.units(loaded: List<EditUnit>): List<EditUnit> =
    if (book != null) unitChoices else loaded.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }

/** A [PickRow], or on wide layouts a single line that fits more of them in a dropdown. */
@Composable
private fun PickOption(label: String, sub: String?, selected: Boolean, onClick: () -> Unit) {
    if (!LocalEditLayout.current.wide) {
        PickRow(label, sub, selected, onClick)
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().selectable(selected, onClick = onClick).heightIn(min = 48.dp)
            .padding(horizontal = 24.dp, vertical = 4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}

private fun LazyListScope.pickerTitle(title: String) = item {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun FoodRow(known: KnownFood, selected: Boolean, onPick: (KnownFood) -> Unit) {
    val count = known.recipeCount
    PickOption(known.food.name, if (count > 0) "$count ${if (count == 1) "recipe" else "recipes"}" else null, selected) { onPick(known) }
}

// Reading again

/**
 * [button] with the ways to read again: a sheet on a phone, a menu beside the button on wide
 * layouts. [all] starts over; otherwise only the current line is replaced.
 */
@Composable
internal fun ReadAgain(
    all: Boolean,
    check: CheckState,
    setup: CheckSetup,
    onEvent: (RecipeEditIntent) -> Unit,
    button: @Composable (open: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val title = if (all) "Read all again" else "Read this one again"
    val text = if (all) "Starts over, so changes you made here are replaced." else "Replaces what’s in the fields for this ingredient."
    val options = @Composable {
        ReaderOptions(setup, check.reader) { reader ->
            open = false
            onEvent(if (all) CheckIntent.ReadAllAgain(reader) else CheckIntent.ReadOneAgain(reader))
        }
    }
    Box {
        button { open = true }
        if (open) {
            if (LocalEditLayout.current.wide) ReaderMenu(title, text, onDismiss = { open = false }) { options() }
            else EditBottomSheet(onDismiss = { open = false }) {
                SheetTitle(title, text)
                options()
            }
        }
    }
}

@Composable
private fun ReaderOptions(setup: CheckSetup, current: IngredientReader, onPick: (IngredientReader) -> Unit) {
    Column {
        setup.readers.forEach { reader ->
            val [icon, label, text] = when (reader) {
                IngredientReader.Standard ->
                    Triple(Icons.Outlined.Description, "Standard", "Built into your server. Best with recipes in English.")
                IngredientReader.Simple ->
                    Triple(Icons.Outlined.Translate, "Simple", "Built into your server. Works in any language, but misses more.")
                IngredientReader.Ai -> {
                    val name = setup.aiProvider.orEmpty()
                    val to = if (name.isBlank()) "the AI provider your group set up" else "$name, the AI provider your group set up"
                    Triple(Icons.Outlined.AutoAwesome, "AI", "Sends the text to $to.")
                }
            }
            ListItem(
                onClick = { onPick(reader) },
                leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                supportingContent = { Text(text) },
                trailingContent = if (reader == current) {
                    { Text("Used last", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else null,
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.padding(horizontal = 8.dp),
            ) { Text(label) }
        }
    }
}
