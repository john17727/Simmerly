package dev.juanrincon.opensimmer.recipes.presentation.edit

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
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.domain.markdownToPlainText
import dev.juanrincon.opensimmer.recipes.edit.domain.CheckLine
import dev.juanrincon.opensimmer.recipes.edit.domain.IngredientReader
import dev.juanrincon.opensimmer.recipes.edit.domain.KnownFood
import dev.juanrincon.opensimmer.recipes.edit.domain.amountText
import dev.juanrincon.opensimmer.recipes.edit.domain.displayText
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckPhase
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckPicker
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckSetup
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.CheckState
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.ParseMode
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.opensimmer.recipes.edit.presentation.orbit.RecipeEditState
import dev.juanrincon.opensimmer.theme.amber
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.check_add_as_plain_text
import opensimmer.shared.generated.resources.check_add_ingredients
import opensimmer.shared.generated.resources.check_add_to_the_note
import opensimmer.shared.generated.resources.check_adds_food
import opensimmer.shared.generated.resources.check_adds_unit
import opensimmer.shared.generated.resources.check_all_foods
import opensimmer.shared.generated.resources.check_all_units
import opensimmer.shared.generated.resources.check_amount
import opensimmer.shared.generated.resources.check_back_to_all_ingredients
import opensimmer.shared.generated.resources.check_built_into_your_server_best_with
import opensimmer.shared.generated.resources.check_built_into_your_server_works_in
import opensimmer.shared.generated.resources.check_check
import opensimmer.shared.generated.resources.check_check_ingredient
import opensimmer.shared.generated.resources.check_choose_a_food
import opensimmer.shared.generated.resources.check_choose_a_unit
import opensimmer.shared.generated.resources.check_chopped_room_temperature
import opensimmer.shared.generated.resources.check_closest_matches
import opensimmer.shared.generated.resources.check_create_food
import opensimmer.shared.generated.resources.check_create_unit
import opensimmer.shared.generated.resources.check_edit_ingredient
import opensimmer.shared.generated.resources.check_food
import opensimmer.shared.generated.resources.check_food_new
import opensimmer.shared.generated.resources.check_food_not_yours
import opensimmer.shared.generated.resources.check_for_things_you_count_like_2
import opensimmer.shared.generated.resources.check_from_the_recipe
import opensimmer.shared.generated.resources.check_ingredients_title
import opensimmer.shared.generated.resources.check_keep_as_text
import opensimmer.shared.generated.resources.check_needs_a_look
import opensimmer.shared.generated.resources.check_new_food
import opensimmer.shared.generated.resources.check_new_unit
import opensimmer.shared.generated.resources.check_no_food_found
import opensimmer.shared.generated.resources.check_no_food_just_the_note
import opensimmer.shared.generated.resources.check_no_unit
import opensimmer.shared.generated.resources.check_not_sure_about_this_one
import opensimmer.shared.generated.resources.check_note
import opensimmer.shared.generated.resources.check_position
import opensimmer.shared.generated.resources.check_put_it_back
import opensimmer.shared.generated.resources.check_read_again
import opensimmer.shared.generated.resources.check_read_all_again
import opensimmer.shared.generated.resources.check_read_another_way
import opensimmer.shared.generated.resources.check_read_this_one_again
import opensimmer.shared.generated.resources.check_read_without_problems
import opensimmer.shared.generated.resources.check_reader_ai
import opensimmer.shared.generated.resources.check_reader_ai_note
import opensimmer.shared.generated.resources.check_reader_ai_note_named
import opensimmer.shared.generated.resources.check_reading
import opensimmer.shared.generated.resources.check_reading_ingredients
import opensimmer.shared.generated.resources.check_ready
import opensimmer.shared.generated.resources.check_ready_for_your_ok
import opensimmer.shared.generated.resources.check_remember_alias
import opensimmer.shared.generated.resources.check_removed
import opensimmer.shared.generated.resources.check_replaces_whats_in_the_fields_for
import opensimmer.shared.generated.resources.check_results
import opensimmer.shared.generated.resources.check_search_foods
import opensimmer.shared.generated.resources.check_search_units
import opensimmer.shared.generated.resources.check_simple
import opensimmer.shared.generated.resources.check_skip_the_rest
import opensimmer.shared.generated.resources.check_split_it_up_instead
import opensimmer.shared.generated.resources.check_standard
import opensimmer.shared.generated.resources.check_starts_over_so_changes_you_made
import opensimmer.shared.generated.resources.check_stays_as_plain_text
import opensimmer.shared.generated.resources.check_stays_exactly_as_written_it_wont
import opensimmer.shared.generated.resources.check_substitute_food
import opensimmer.shared.generated.resources.check_sure
import opensimmer.shared.generated.resources.check_the_ingredients_couldnt_be_read
import opensimmer.shared.generated.resources.check_this_one_is_left_out_of
import opensimmer.shared.generated.resources.check_to_check
import opensimmer.shared.generated.resources.check_unit
import opensimmer.shared.generated.resources.check_unit_new
import opensimmer.shared.generated.resources.check_unit_not_yours
import opensimmer.shared.generated.resources.check_use
import opensimmer.shared.generated.resources.check_use_no_unit
import opensimmer.shared.generated.resources.check_use_these
import opensimmer.shared.generated.resources.check_used_last
import opensimmer.shared.generated.resources.check_you_checked_these
import opensimmer.shared.generated.resources.check_your_server_didnt_find_a_food
import opensimmer.shared.generated.resources.check_your_server_didnt_finish_nothing_in
import opensimmer.shared.generated.resources.check_your_server_is_splitting_each_line
import opensimmer.shared.generated.resources.check_your_server_wasnt_sure_how_to
import opensimmer.shared.generated.resources.common_back
import opensimmer.shared.generated.resources.common_cancel
import opensimmer.shared.generated.resources.common_done
import opensimmer.shared.generated.resources.common_next
import opensimmer.shared.generated.resources.common_recipes
import opensimmer.shared.generated.resources.common_remove
import opensimmer.shared.generated.resources.common_try_again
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
    val pane = stringResource(Res.string.check_ingredients_title)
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
                    .semantics { paneTitle = pane },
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

internal val CheckState.closeLabel: String
    @Composable get() = if (mode == ParseMode.Paste) stringResource(Res.string.common_back) else stringResource(Res.string.common_cancel)

// Reading

@Composable
private fun ColumnScope.ReadingScreen(check: CheckState, onClose: () -> Unit) {
    PanelTitle(stringResource(Res.string.check_ingredients_title))
    ReadingMessage(check)
    Footer { TextButton(onClick = onClose) { Text(check.closeLabel) } }
}

@Composable
internal fun ColumnScope.ReadingMessage(check: CheckState) = Message(
    title = pluralStringResource(Res.plurals.check_reading_ingredients, check.sources.size, check.sources.size),
    text = stringResource(Res.string.check_your_server_is_splitting_each_line),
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
    PanelTitle(stringResource(Res.string.check_ingredients_title))
    FailedMessage(check, setup, onEvent)
    Footer {
        TextButton(onClick = onClose) { Text(check.closeLabel) }
        Spacer(Modifier.weight(1f))
        if (check.mode == ParseMode.Paste) TextButton(onClick = onAddAsText) { Text(stringResource(Res.string.check_add_as_plain_text)) }
    }
}

@Composable
internal fun ColumnScope.FailedMessage(check: CheckState, setup: CheckSetup, onEvent: (RecipeEditIntent) -> Unit) = Message(
    title = stringResource(Res.string.check_the_ingredients_couldnt_be_read),
    text = stringResource(Res.string.check_your_server_didnt_finish_nothing_in),
    icon = {
        Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
    },
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        ReadAgain(all = true, check, setup, onEvent) { open -> OutlinedButton(onClick = open) { Text(stringResource(Res.string.check_read_another_way)) } }
        Button(onClick = { onEvent(CheckIntent.ReadAllAgain()) }) { Text(stringResource(Res.string.common_try_again)) }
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
    PanelTitle(stringResource(Res.string.check_ingredients_title)) { ReadAgain(all = true, check, setup, onEvent) { open -> ReadAgainButton(stringResource(Res.string.check_read_again), open) } }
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
            TextButton(onClick = onApply) { Text(stringResource(Res.string.check_skip_the_rest)) }
            Button(onClick = { onEvent(CheckIntent.Start) }) { Text(stringResource(Res.string.check_check, left)) }
        } else {
            Button(onClick = onApply) { Text(check.applyLabel) }
        }
    }
}

internal val CheckState.applyLabel: String
    @Composable get() = when {
        keptCount == 0 -> stringResource(Res.string.common_done)
        mode == ParseMode.Paste -> pluralStringResource(Res.plurals.check_add_ingredients, keptCount, keptCount)
        else -> stringResource(Res.string.check_use_these, keptCount)
    }

@Composable
internal fun CheckCounts(check: CheckState, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val left = check.leftToCheck
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        CountChip(stringResource(Res.string.check_ready, check.lines.size - left), Icons.Outlined.CheckCircle, scheme.tertiaryContainer, scheme.onTertiaryContainer)
        if (left > 0) {
            val [container, content] = amber()
            CountChip(stringResource(Res.string.check_to_check, left), Icons.Outlined.ErrorOutline, container, content)
        }
    }
}

/** Both groups of lines. With [selecting] the open one is marked, as it shows beside the list. */
internal fun LazyListScope.lines(check: CheckState, onEvent: (RecipeEditIntent) -> Unit, selecting: Boolean = false) {
    val open = if (selecting) check.current?.key else null
    lines(if (check.leftToCheck > 0) Res.string.check_needs_a_look else Res.string.check_you_checked_these, check.flagged, onEvent, selecting, open)
    lines(Res.string.check_read_without_problems, check.ready, onEvent, selecting, open)
}

private fun LazyListScope.lines(
    title: StringResource,
    lines: List<CheckLine>,
    onEvent: (RecipeEditIntent) -> Unit,
    selecting: Boolean,
    open: String?,
) {
    if (lines.isEmpty()) return
    item(key = title.key) {
        Text(
            stringResource(title),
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
                item?.substitutionText?.let { Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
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

@Composable
private fun CheckLine.status(): String = when {
    removed -> stringResource(Res.string.check_removed)
    asText -> stringResource(Res.string.check_stays_as_plain_text)
    !needsCheck -> input
    foodIsMissing -> stringResource(Res.string.check_new_food, missingFood.orEmpty())
    unitIsMissing -> stringResource(Res.string.check_new_unit, missingUnit.orEmpty())
    food == null -> stringResource(Res.string.check_no_food_found)
    isUnsure -> stringResource(Res.string.check_not_sure_about_this_one)
    else -> stringResource(Res.string.check_ready_for_your_ok)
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
    PickerHeader(line.title, backLabel = stringResource(Res.string.check_back_to_all_ingredients), onBack = { onEvent(CheckIntent.BackToList) }) {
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
        Button(onClick = { onEvent(CheckIntent.Next) }) { Text(if (check.hasNext) stringResource(Res.string.common_next) else stringResource(Res.string.common_done)) }
    }
}

internal val CheckLine.title: String
    @Composable get() = if (flagged) stringResource(Res.string.check_check_ingredient) else stringResource(Res.string.check_edit_ingredient)

/** "2 of 4", among the ones that needed a look. */
@Composable
internal fun CheckState.position(line: CheckLine): String = stringResource(Res.string.check_position, flagged.indexOfFirst { it.key == line.key } + 1, flagged.size)

@Composable
internal fun LeaveOutButtons(onEvent: (RecipeEditIntent) -> Unit) {
    TextButton(onClick = { onEvent(CheckIntent.KeepAsText) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
        Icon(Icons.Outlined.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(Res.string.check_keep_as_text), Modifier.padding(start = 6.dp))
    }
    TextButton(
        onClick = { onEvent(CheckIntent.Remove) },
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(Res.string.common_remove), Modifier.padding(start = 6.dp))
    }
}

/** The line as it was written, and how sure the server is about it. */
@Composable
internal fun SourceCard(check: CheckState, line: CheckLine, setup: CheckSetup, onEvent: (RecipeEditIntent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surfaceContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(Res.string.check_from_the_recipe), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Text(line.input, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic, modifier = Modifier.padding(end = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                line.confidence?.let { confidence ->
                    val color = if (line.isUnsure) amber().second else scheme.onSurfaceVariant
                    Icon(
                        if (line.isUnsure) Icons.AutoMirrored.Outlined.HelpOutline else Icons.Outlined.CheckCircle,
                        contentDescription = null, tint = color, modifier = Modifier.size(18.dp),
                    )
                    Text(stringResource(Res.string.check_sure, (confidence * 100).roundToInt()), style = MaterialTheme.typography.bodySmall, color = color)
                }
                Spacer(Modifier.weight(1f))
                if (check.isRereading) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(stringResource(Res.string.check_reading), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 8.dp))
                } else ReadAgain(all = false, check, setup, onEvent) { open -> ReadAgainButton(stringResource(Res.string.check_read_again), open) }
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
                if (line.removed) stringResource(Res.string.check_this_one_is_left_out_of)
                else stringResource(Res.string.check_stays_exactly_as_written_it_wont),
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = onRestore) { Text(if (line.removed) stringResource(Res.string.check_put_it_back) else stringResource(Res.string.check_split_it_up_instead)) }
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
        if (line.food == null) Notice(stringResource(Res.string.check_your_server_didnt_find_a_food))
        else if (line.isUnsure) Notice(stringResource(Res.string.check_your_server_wasnt_sure_how_to))
    }
    val amount = @Composable { modifier: Modifier ->
        SyncedOutlinedTextField(
            value = line.quantity,
            onValueChange = { onEvent(CheckIntent.QuantityChanged(it)) },
            label = { Text(stringResource(Res.string.check_amount), maxLines = 1) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = modifier,
        )
    }
    val unit = @Composable { modifier: Modifier ->
        PickerAnchor(state, check, CheckPicker.Unit, onEvent, modifier, width = 280.dp) {
            PickerField(
                label = if (line.unit != null && line.unit?.id == null) stringResource(Res.string.check_unit_new) else stringResource(Res.string.check_unit),
                value = line.unit?.name ?: if (line.unitIsMissing) stringResource(Res.string.check_choose_a_unit) else stringResource(Res.string.check_no_unit),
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
                label = if (line.food != null && line.food?.id == null) stringResource(Res.string.check_food_new) else stringResource(Res.string.check_food),
                value = line.food?.name ?: stringResource(Res.string.check_choose_a_food),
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
    if (line.unitIsMissing) Notice(stringResource(Res.string.check_unit_not_yours, line.missingUnit.orEmpty())) {
        if (setup.canCreate) NoticeButton(stringResource(Res.string.check_create_unit), create = true) { onEvent(CheckIntent.UnitCreated()) }
        NoticeButton(stringResource(Res.string.check_use_no_unit)) { onEvent(CheckIntent.UnitPicked(null)) }
    }
    if (!oneRow) food(Modifier.fillMaxWidth())
    if (line.foodIsMissing) {
        val suggestion = check.suggestion
        Notice(stringResource(Res.string.check_food_not_yours, line.missingFood.orEmpty())) {
            if (suggestion != null) NoticeButton(stringResource(Res.string.check_use, suggestion.food.name.lowercase())) { onEvent(CheckIntent.SuggestionUsed) }
            if (setup.canCreate) NoticeButton(stringResource(Res.string.check_create_food), create = true) { onEvent(CheckIntent.FoodCreated()) }
            if (suggestion == null) NoticeButton(stringResource(Res.string.check_keep_as_text)) { onEvent(CheckIntent.KeepAsText) }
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
        Text(stringResource(Res.string.check_remember_alias, standsInFor, line.food?.name?.lowercase().orEmpty()), style = MaterialTheme.typography.bodyMedium)
    }
    SyncedOutlinedTextField(
        value = line.note,
        onValueChange = { onEvent(CheckIntent.NoteChanged(it)) },
        label = { Text(stringResource(Res.string.check_note)) },
        placeholder = { Text(stringResource(Res.string.check_chopped_room_temperature)) },
        modifier = Modifier.fillMaxWidth(),
    )
    line.leftover?.let { leftover ->
        OutlinedButton(onClick = { onEvent(CheckIntent.LeftoverAdded) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(Res.string.check_add_to_the_note, leftover), Modifier.padding(start = 6.dp))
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
    @Composable get() = when (this) {
        CheckPicker.Unit -> stringResource(Res.string.check_choose_a_unit)
        CheckPicker.Food -> stringResource(Res.string.check_choose_a_food)
        is CheckPicker.Substitute -> stringResource(Res.string.check_substitute_food)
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
        placeholder = if (picker == CheckPicker.Unit) stringResource(Res.string.check_search_units) else stringResource(Res.string.check_search_foods),
        loading = check.book == null && picker != CheckPicker.Unit && state.isSearchingFoods,
        modifier = searchModifier,
    )
    val creatable = state.checkCreatableName
    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
        if (picker == CheckPicker.Unit) {
            pickerTitle(if (typed) Res.string.check_results else Res.string.check_all_units)
            if (!typed) item {
                PickOption(stringResource(Res.string.check_no_unit), stringResource(Res.string.check_for_things_you_count_like_2).takeUnless { wide }, line.unit == null && !line.unitIsMissing) {
                    onEvent(CheckIntent.UnitPicked(null))
                }
            }
            items(state.checkUnits) { unit ->
                PickOption(unit.name, unit.abbreviation.takeIf { it.isNotBlank() && it != unit.name }, line.unit == unit) {
                    onEvent(CheckIntent.UnitPicked(unit))
                }
            }
        } else {
            val selected = if (picker is CheckPicker.Substitute) line.substitutions.getOrNull(picker.index)?.food else line.food
            val choices = check.foodChoices(state.foodResults)
            val pick: (KnownFood) -> Unit = { onEvent(CheckIntent.FoodPicked(it.food)) }
            if (choices.closest.isNotEmpty()) {
                pickerTitle(Res.string.check_closest_matches)
                items(choices.closest) { FoodRow(it, it.food == selected, pick) }
            }
            if (picker is CheckPicker.Substitute && !typed || choices.others.isNotEmpty()) pickerTitle(if (typed) Res.string.check_results else Res.string.check_all_foods)
            if (picker is CheckPicker.Substitute && !typed) item {
                PickOption(stringResource(Res.string.check_no_food_just_the_note), null, selected == null) { onEvent(CheckIntent.FoodPicked(null)) }
            }
            items(choices.others) { FoodRow(it, it.food == selected, pick) }
        }
    }
    if (creatable != null) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val note = if (picker == CheckPicker.Unit) stringResource(Res.string.check_adds_unit)
        else stringResource(Res.string.check_adds_food)
        CreateRow(creatable, note.takeUnless { wide }) {
            onEvent(if (picker == CheckPicker.Unit) CheckIntent.UnitCreated(creatable) else CheckIntent.FoodCreated(creatable))
        }
    }
}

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

private fun LazyListScope.pickerTitle(title: StringResource) = item {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun FoodRow(known: KnownFood, selected: Boolean, onPick: (KnownFood) -> Unit) {
    val count = known.recipeCount
    PickOption(known.food.name, if (count > 0) pluralStringResource(Res.plurals.common_recipes, count, count) else null, selected) { onPick(known) }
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
    val title = if (all) stringResource(Res.string.check_read_all_again) else stringResource(Res.string.check_read_this_one_again)
    val text = if (all) stringResource(Res.string.check_starts_over_so_changes_you_made) else stringResource(Res.string.check_replaces_whats_in_the_fields_for)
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
                    Triple(Icons.Outlined.Description, stringResource(Res.string.check_standard), stringResource(Res.string.check_built_into_your_server_best_with))
                IngredientReader.Simple ->
                    Triple(Icons.Outlined.Translate, stringResource(Res.string.check_simple), stringResource(Res.string.check_built_into_your_server_works_in))
                IngredientReader.Ai -> {
                    val name = setup.aiProvider.orEmpty()
                    val note = if (name.isBlank()) stringResource(Res.string.check_reader_ai_note)
                    else stringResource(Res.string.check_reader_ai_note_named, name)
                    Triple(Icons.Outlined.AutoAwesome, stringResource(Res.string.check_reader_ai), note)
                }
            }
            ListItem(
                onClick = { onPick(reader) },
                leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                supportingContent = { Text(text) },
                trailingContent = if (reader == current) {
                    { Text(stringResource(Res.string.check_used_last), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else null,
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.padding(horizontal = 8.dp),
            ) { Text(label) }
        }
    }
}
