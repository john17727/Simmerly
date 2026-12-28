package dev.juanrincon.opensimmer.recipes.presentation.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import dev.juanrincon.opensimmer.recipes.edit.domain.CheckLine
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckPhase
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckPicker
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckState
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.ParseMode
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditState
import dev.juanrincon.opensimmer.theme.amber
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.check_add_as_plain_text
import opensimmer.shared.generated.resources.check_check
import opensimmer.shared.generated.resources.check_ctrl_enter_or_enter_on_a
import opensimmer.shared.generated.resources.check_everythings_checked
import opensimmer.shared.generated.resources.check_ingredients_title
import opensimmer.shared.generated.resources.check_pick_any_ingredient_to_change_it
import opensimmer.shared.generated.resources.check_read_all_again
import opensimmer.shared.generated.resources.check_skip_the_rest
import opensimmer.shared.generated.resources.check_still_need_choice
import opensimmer.shared.generated.resources.common_done
import opensimmer.shared.generated.resources.common_next

/** Below this the title and buttons step aside, for the keyboard on a phone held sideways. */
private val TIGHT_HEIGHT = 320.dp

/**
 * [CheckIngredients] on the foldable and desktop: the list on the left, the open ingredient on the
 * right. A window of its own, so the rail behind it can't be used to leave by accident.
 */
@Composable
internal fun CheckDialog(
    state: RecipeEditState,
    check: CheckState,
    onEvent: (RecipeEditIntent) -> Unit,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onDone: () -> Unit,
) {
    val desk = LocalEditLayout.current == EditLayout.Desk
    val line = check.current
    val pane = stringResource(Res.string.check_ingredients_title)
    val canGoNext = check.phase == CheckPhase.Ready && line != null && check.leftToCheck > 0
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        // Keys only arrive while something in the dialog has the focus, and what had it may have
        // gone: the last line's fields, or a button that settled something.
        val focus = remember { FocusRequester() }
        if (desk) LaunchedEffect(line?.key, line?.isUnsettled, line?.asText, line?.removed, line?.substitutions?.size, check.phase, check.picker == null) {
            if (check.picker == null) focus.requestFocus()
        }
        val shortcuts = if (!desk) Modifier else Modifier.focusRequester(focus).onPreviewKeyEvent { event ->
            val next = event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                (event.isCtrlPressed || event.isMetaPressed)
            if (next && canGoNext) onEvent(CheckIntent.Next)
            next
        }.focusable()
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().then(shortcuts), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.padding(16.dp).widthIn(max = if (desk) 1120.dp else 960.dp).heightIn(max = if (desk) 800.dp else 872.dp)
                    .fillMaxSize().semantics { paneTitle = pane },
            ) {
                BoxWithConstraints {
                    val tight = maxHeight < TIGHT_HEIGHT
                    Column(Modifier.fillMaxSize()) {
                        if (!tight) DialogHeader(state, check, onEvent)
                        when (check.phase) {
                            CheckPhase.Reading -> ReadingMessage(check)
                            CheckPhase.Failed -> FailedMessage(check, state.checkSetup, onEvent)
                            CheckPhase.Ready -> Row(Modifier.weight(1f)) {
                                LinesPane(check, onEvent, Modifier.width(if (desk) 384.dp else 344.dp).fillMaxHeight())
                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                if (line == null) NothingOpen(check, Modifier.weight(1f))
                                else key(line.key) { LinePane(state, check, line, onEvent, Modifier.weight(1f)) }
                            }
                        }
                        if (!tight) DialogFooter(check, canGoNext, onEvent, onClose, onDone)
                    }
                    SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
                }
            }
        }
    }
}

@Composable
private fun DialogHeader(state: RecipeEditState, check: CheckState, onEvent: (RecipeEditIntent) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.heightIn(min = 72.dp).padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Text(stringResource(Res.string.check_ingredients_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
        if (check.phase == CheckPhase.Ready) {
            CheckCounts(check)
            ReadAgain(all = true, check, state.checkSetup, onEvent) { open -> ReadAgainButton(stringResource(Res.string.check_read_all_again), open) }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun DialogFooter(
    check: CheckState,
    canGoNext: Boolean,
    onEvent: (RecipeEditIntent) -> Unit,
    onClose: () -> Unit,
    onDone: () -> Unit,
) {
    val apply = {
        onEvent(CheckIntent.Apply)
        onDone()
    }
    val left = check.leftToCheck
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        TextButton(onClick = onClose) { Text(check.closeLabel) }
        Spacer(Modifier.weight(1f))
        when (check.phase) {
            CheckPhase.Reading -> Unit
            CheckPhase.Failed -> if (check.mode == ParseMode.Paste) {
                TextButton(
                    onClick = {
                        onEvent(CheckIntent.AddAsText)
                        onDone()
                    },
                ) { Text(stringResource(Res.string.check_add_as_plain_text)) }
            }
            CheckPhase.Ready -> {
                if (left > 0) TextButton(onClick = apply) { Text(stringResource(Res.string.check_skip_the_rest)) }
                when {
                    canGoNext -> NextButton(if (check.hasNext) stringResource(Res.string.common_next) else stringResource(Res.string.common_done)) { onEvent(CheckIntent.Next) }
                    left > 0 -> Button(onClick = { onEvent(CheckIntent.Start) }) { Text(stringResource(Res.string.check_check, left)) }
                    else -> Button(onClick = apply) { Text(check.applyLabel) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RowScope.NextButton(label: String, onClick: () -> Unit) {
    if (LocalEditLayout.current != EditLayout.Desk) {
        Button(onClick = onClick) { Text(label) }
        return
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(stringResource(Res.string.check_ctrl_enter_or_enter_on_a, label)) } },
        state = rememberTooltipState(),
    ) { Button(onClick = onClick) { Text(label) } }
}

@Composable
private fun LinesPane(check: CheckState, onEvent: (RecipeEditIntent) -> Unit, modifier: Modifier) {
    val listState = rememberLazyListState()
    val open = check.current?.key
    // "Next" can open one that has scrolled out of the list.
    LaunchedEffect(open) {
        if (open == null) return@LaunchedEffect
        val layout = listState.layoutInfo
        val shown = layout.visibleItemsInfo.any {
            it.key == open && it.offset >= layout.viewportStartOffset && it.offset + it.size <= layout.viewportEndOffset
        }
        if (!shown) listState.animateScrollToItem(check.listPosition(open))
    }
    LazyColumn(state = listState, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp), modifier = modifier) {
        lines(check, onEvent, selecting = true)
    }
}

/** Where the line with [key] is in the list, counting the group titles. */
private fun CheckState.listPosition(key: String): Int {
    val inFlagged = flagged.indexOfFirst { it.key == key }
    if (inFlagged >= 0) return inFlagged + 1
    val before = if (flagged.isEmpty()) 0 else flagged.size + 1
    return before + 1 + ready.indexOfFirst { it.key == key }.coerceAtLeast(0)
}

@Composable
private fun LinePane(state: RecipeEditState, check: CheckState, line: CheckLine, onEvent: (RecipeEditIntent) -> Unit, modifier: Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(line.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
            if (line.flagged) Text(
                check.position(line),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SourceCard(check, line, state.checkSetup, onEvent)
        if (line.asText || line.removed) OutCard(line, onRestore = { onEvent(CheckIntent.Restore) })
        else {
            LineFields(state, check, line, onEvent)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) { LeaveOutButtons(onEvent) }
        }
    }
}

@Composable
private fun NothingOpen(check: CheckState, modifier: Modifier) {
    val left = check.leftToCheck
    Column(modifier.fillMaxHeight()) {
        if (left == 0) Message(
            title = stringResource(Res.string.check_everythings_checked),
            text = stringResource(Res.string.check_pick_any_ingredient_to_change_it),
            icon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(40.dp)) },
        ) else Message(
            title = null,
            text = pluralStringResource(Res.plurals.check_still_need_choice, left, left),
            icon = { Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = amber().second, modifier = Modifier.size(40.dp)) },
        )
    }
}

// Dropdowns

/**
 * Holds a picker [field]. On wide layouts its picker opens beside it, as wide as the field unless
 * [width] says otherwise; on a phone the picker is a screen of its own and this adds nothing.
 */
@Composable
internal fun PickerAnchor(
    state: RecipeEditState,
    check: CheckState,
    picker: CheckPicker,
    onEvent: (RecipeEditIntent) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    above: Boolean = false,
    field: @Composable () -> Unit,
) {
    val layout = LocalEditLayout.current
    if (!layout.wide) {
        Box(modifier) { field() }
        return
    }
    val pickerPane = picker.title
    BoxWithConstraints(modifier) {
        field()
        if (check.picker == picker) {
            AnchoredPopup(above = above, onDismiss = { onEvent(CheckIntent.PickerClosed) }) {
                // On a touch screen the keyboard would cover the closest matches.
                val focus = remember { FocusRequester() }
                if (layout == EditLayout.Desk) LaunchedEffect(Unit) { focus.requestFocus() }
                Column(
                    Modifier.width(width ?: maxWidth.coerceAtLeast(280.dp)).heightIn(max = 320.dp).padding(top = 8.dp)
                        .semantics { paneTitle = pickerPane },
                ) {
                    PickerContent(state, check, picker, onEvent, searchModifier = Modifier.padding(horizontal = 12.dp).focusRequester(focus))
                }
            }
        }
    }
}

/** The ways to read again, beside their button. */
@Composable
internal fun ReaderMenu(title: String, text: String, onDismiss: () -> Unit, options: @Composable ColumnScope.() -> Unit) {
    AnchoredPopup(alignEnd = true, onDismiss = onDismiss) {
        Column(Modifier.width(380.dp).verticalScroll(rememberScrollState()).padding(bottom = 8.dp).semantics { paneTitle = title }) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Hint(text)
            }
            options()
        }
    }
}

@Composable
private fun AnchoredPopup(above: Boolean = false, alignEnd: Boolean = false, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    Popup(
        popupPositionProvider = remember(above, alignEnd, density) { BesideAnchor(above, alignEnd, density) },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            content = content,
        )
    }
}

/** Under the anchor, or over it if [above] or when only that fits; never past the window's edges. */
private class BesideAnchor(private val above: Boolean, private val alignEnd: Boolean, density: Density) : PopupPositionProvider {
    private val gap = with(density) { 4.dp.roundToPx() }

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val atEnd = alignEnd == (layoutDirection == LayoutDirection.Ltr)
        val x = if (atEnd) anchorBounds.right - popupContentSize.width else anchorBounds.left
        val over = anchorBounds.top - gap - popupContentSize.height
        val under = anchorBounds.bottom + gap
        val overFits = over >= 0
        val underFits = under + popupContentSize.height <= windowSize.height
        val y = if (if (above) overFits || !underFits else overFits && !underFits) over else under
        return IntOffset(
            x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
        )
    }
}
