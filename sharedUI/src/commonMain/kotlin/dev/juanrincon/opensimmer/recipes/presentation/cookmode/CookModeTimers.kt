package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.compose.ui.semantics.Role
import dev.juanrincon.opensimmer.core.presentation.SelectableChip
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.TimerPreset
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.NewTimerDraft
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_cancel
import opensimmer.shared.generated.resources.common_minutes_short
import opensimmer.shared.generated.resources.common_minutes_unit
import opensimmer.shared.generated.resources.common_seconds_short
import opensimmer.shared.generated.resources.common_seconds_unit
import opensimmer.shared.generated.resources.cook_add_timer
import opensimmer.shared.generated.resources.cook_from_this_recipe_text
import opensimmer.shared.generated.resources.cook_name
import opensimmer.shared.generated.resources.cook_new_timer
import opensimmer.shared.generated.resources.cook_no_timers_running_text
import opensimmer.shared.generated.resources.cook_no_timers_yet
import opensimmer.shared.generated.resources.cook_pause
import opensimmer.shared.generated.resources.cook_resume
import opensimmer.shared.generated.resources.cook_start_text
import opensimmer.shared.generated.resources.cook_timer_paused
import opensimmer.shared.generated.resources.cook_timers
import opensimmer.shared.generated.resources.cook_timers_keep_running_if_you_leave
import kotlin.math.roundToInt
import kotlin.time.Duration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.juanrincon.opensimmer.core.presentation.clockLabel
import dev.juanrincon.opensimmer.core.presentation.rememberIs24HourClock
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.inDisplayOrder
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeIntent
import dev.juanrincon.opensimmer.theme.OpenSimmer
import dev.juanrincon.opensimmer.theme.dmSerifDisplayFontFamily
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import opensimmer.shared.generated.resources.common_hours_unit
import opensimmer.shared.generated.resources.common_undo
import opensimmer.shared.generated.resources.cook_add_minute
import opensimmer.shared.generated.resources.cook_add_minute_to
import opensimmer.shared.generated.resources.cook_dismiss_timer
import opensimmer.shared.generated.resources.cook_remove_timer
import opensimmer.shared.generated.resources.cook_timer_done
import opensimmer.shared.generated.resources.cook_timer_just_now
import opensimmer.shared.generated.resources.cook_timer_minutes_ago
import opensimmer.shared.generated.resources.cook_timer_name_hint
import opensimmer.shared.generated.resources.cook_timer_removed
import opensimmer.shared.generated.resources.cook_timer_until
import opensimmer.shared.generated.resources.cook_unnamed_timer_removed
import opensimmer.shared.generated.resources.duration_minutes_seconds

// region Rail

/** The row of timer chips pinned above every step, plus the "add timer" affordance. Shows a "No
 * timers running" line instead of an empty rail. A finished timer comes to the front. */
@Composable
fun TimerRail(
    timers: List<CookTimerUi>,
    nowMillis: Long,
    onTimerClick: (String) -> Unit,
    onAddTimerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shown = timers.filterNot { it.isRemoved }.inDisplayOrder(nowMillis)
    val listState = rememberLazyListState()
    val finishedIds = shown.filter { it.isFinished(nowMillis) }.map { it.id }
    // The row holds its place by key, which would leave a timer that moves to the front out of sight.
    LaunchedEffect(finishedIds) { if (finishedIds.isNotEmpty()) listState.animateScrollToItem(0) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        if (shown.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    Icons.Default.TimerOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    stringResource(Res.string.cook_no_timers_running_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(shown, key = { it.id }) { timer ->
                    TimerChip(timer = timer, nowMillis = nowMillis, onClick = { onTimerClick(timer.id) })
                }
            }
        }
        AddTimerButton(onClick = onAddTimerClick)
    }
}

@Composable
private fun AddTimerButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(40.dp)
            .dashedBorder(MaterialTheme.colorScheme.outline, cornerRadius = 8.dp)
            .clickable(onClick = onClick)
    ) {
        Icon(
            Icons.Default.Add,
            contentDescription = stringResource(Res.string.cook_add_timer),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TimerChip(
    timer: CookTimerUi,
    nowMillis: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finished = timer.isFinished(nowMillis)
    val colors = timerColors(timer, finished)
    val shape = MaterialTheme.shapes.small

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(shape)
            .background(colors.container)
            .border(1.dp, if (finished) colors.container else colors.track, shape)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, top = 8.dp, end = 12.dp, bottom = 8.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(24.dp)) {
            if (finished) {
                Icon(
                    Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                TimerRing(
                    fraction = timer.remainingFraction(nowMillis),
                    color = colors.accent,
                    trackColor = colors.track,
                    modifier = Modifier.size(24.dp)
                )
                if (timer.isPaused) {
                    Icon(
                        Icons.Default.Pause,
                        contentDescription = stringResource(Res.string.cook_timer_paused),
                        tint = colors.supporting,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.widthIn(max = 200.dp)) {
            Text(
                timerReadout(timer, nowMillis),
                style = MaterialTheme.typography.labelLarge,
                color = colors.content
            )
            Text(
                timer.label.asString(),
                style = MaterialTheme.typography.labelSmall,
                color = colors.supporting,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// endregion

// region Timer list sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerListSheet(
    timers: List<CookTimerUi>,
    nowMillis: Long,
    onDismiss: () -> Unit,
    onAddTimer: () -> Unit,
    onEvent: (CookModeIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            ) {
                Text(stringResource(Res.string.cook_timers), style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = onAddTimer) { Text(stringResource(Res.string.cook_add_timer)) }
            }
            Spacer(Modifier.height(12.dp))

            if (timers.isEmpty()) {
                Text(
                    stringResource(Res.string.cook_no_timers_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp)
                )
            } else {
                timers.inDisplayOrder(nowMillis).forEach { timer ->
                    key(timer.id) {
                        TimerRow(
                            timer = timer,
                            nowMillis = nowMillis,
                            onEvent = onEvent,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Icon(
                    Icons.Default.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    stringResource(Res.string.cook_timers_keep_running_if_you_leave),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * A timer with everything that can be done to it, for the Timers sheet and the desktop sidebar.
 * [compact] is the sidebar's: smaller, with the status under the name instead of beside it.
 *
 * Its color says what it is doing: coral runs, gray is paused, dark is done.
 */
@Composable
internal fun TimerRow(
    timer: CookTimerUi,
    nowMillis: Long,
    onEvent: (CookModeIntent) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val finished = timer.isFinished(nowMillis)
    val colors = timerColors(timer, finished)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(colors.container)
            .padding(
                start = 12.dp,
                end = if (compact) 6.dp else 8.dp,
                top = if (compact) 10.dp else 12.dp,
                bottom = if (compact) 10.dp else 12.dp,
            )
            // The same height with Undo in it as with the timer.
            .heightIn(min = if (compact) 44.dp else 48.dp)
    ) {
        if (timer.isRemoved) {
            RemovedTimer(
                timer = timer,
                undoColor = if (compact) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                onUndo = { onEvent(CookModeIntent.UndoRemoveTimer(timer.id)) },
            )
        } else {
            val name = timer.label.asString()
            TimerToggle(timer, finished, nowMillis, colors, size = if (compact) 44.dp else 48.dp, onEvent = onEvent)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    timerReadout(timer, nowMillis),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = dmSerifDisplayFontFamily(),
                        lineHeight = 30.sp,
                    ),
                    color = if (timer.isPaused) colors.supporting else colors.content,
                    maxLines = 1,
                )
                TimerCaption(name, timerStatus(timer, finished, nowMillis), colors.supporting, stacked = compact)
            }
            val addDescription = stringResource(Res.string.cook_add_minute_to, name)
            OutlinedButton(
                onClick = { onEvent(CookModeIntent.AddMinute(timer.id)) },
                border = BorderStroke(1.dp, colors.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.content),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(36.dp).semantics { contentDescription = addDescription }
            ) {
                Text(stringResource(Res.string.cook_add_minute), maxLines = 1, modifier = Modifier.clearAndSetSemantics {})
            }
            IconButton(
                onClick = { onEvent(CookModeIntent.RemoveTimer(timer.id)) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = if (finished) {
                        stringResource(Res.string.cook_dismiss_timer, name)
                    } else {
                        stringResource(Res.string.cook_remove_timer, name)
                    },
                    tint = colors.supporting
                )
            }
        }
    }
}

@Composable
private fun RowScope.RemovedTimer(timer: CookTimerUi, undoColor: Color, onUndo: () -> Unit) {
    Text(
        if (timer.isUnnamed) {
            stringResource(Res.string.cook_unnamed_timer_removed)
        } else {
            stringResource(Res.string.cook_timer_removed, timer.label.asString())
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
    )
    TextButton(onClick = onUndo, colors = ButtonDefaults.textButtonColors(contentColor = undoColor)) {
        Text(stringResource(Res.string.common_undo), fontWeight = FontWeight.SemiBold)
    }
}

/** The ring is the pause button. A finished timer has nothing to pause, so it shows a bell. */
@Composable
private fun TimerToggle(
    timer: CookTimerUi,
    finished: Boolean,
    nowMillis: Long,
    colors: TimerColors,
    size: Dp,
    onEvent: (CookModeIntent) -> Unit,
) {
    if (finished) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
            Icon(
                Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(28.dp)
            )
        }
        return
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(role = Role.Button) {
                onEvent(
                    if (timer.isPaused) CookModeIntent.ResumeTimer(timer.id) else CookModeIntent.PauseTimer(timer.id)
                )
            }
    ) {
        TimerRing(
            fraction = timer.remainingFraction(nowMillis),
            color = colors.accent,
            trackColor = colors.track,
            modifier = Modifier.size(size)
        )
        Icon(
            if (timer.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
            contentDescription = if (timer.isPaused) {
                stringResource(Res.string.cook_resume, timer.label.asString())
            } else {
                stringResource(Res.string.cook_pause, timer.label.asString())
            },
            tint = colors.accent,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** The timer's name and what it's up to. Only the name gives way when there's no room for both. */
@Composable
private fun TimerCaption(name: String, status: String, color: Color, stacked: Boolean) {
    val style = MaterialTheme.typography.bodySmall
    if (stacked) {
        Text(name, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(status, style = style, color = color, maxLines = 1)
    } else {
        Row {
            Text(
                name,
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(" · $status", style = style, color = color, maxLines = 1)
        }
    }
}

// endregion

// region New timer sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewTimerSheet(
    draft: NewTimerDraft,
    presets: List<TimerPreset>,
    onDraftChange: (NewTimerDraft) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Leaving PartiallyExpanded out of enabledValues: this sheet's content (wheel + name
    // field + presets + buttons) is taller than the default partial-expand threshold, which
    // was cutting the bottom off on first open. No handle and no drag-to-dismiss either —
    // Cancel/Start are the only way out.
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val scope = rememberCoroutineScope()

    // Cancel/Start mutate CookModeState to unmount this composable, which would otherwise cut
    // the sheet's hide animation short. Play it out first and only then tell the caller.
    fun dismissAnimated(after: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { after() }
    }

    ModalBottomSheet(
        onDismissRequest = { dismissAnimated(onDismiss) },
        sheetState = sheetState,
        dragHandle = null,
        sheetGesturesEnabled = false,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(stringResource(Res.string.cook_new_timer), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(vertical = 16.dp))

            DurationWheelRow(
                hours = draft.hours,
                minutes = draft.minutes,
                seconds = draft.seconds,
                onHoursChange = { onDraftChange(draft.copy(hours = it)) },
                onMinutesChange = { onDraftChange(draft.copy(minutes = it)) },
                onSecondsChange = { onDraftChange(draft.copy(seconds = it)) },
                modifier = Modifier.fillMaxWidth().height(188.dp)
            )

            SyncedOutlinedTextField(
                value = draft.label,
                onValueChange = { onDraftChange(draft.copy(label = it)) },
                label = { Text(stringResource(Res.string.cook_name)) },
                placeholder = { Text(stringResource(Res.string.cook_timer_name_hint)) },
                // Leaves room for the hint while the field is empty.
                labelPosition = TextFieldLabelPosition.Cutout(isAlwaysMinimized = true),
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (presets.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(Res.string.cook_from_this_recipe_text),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                PresetChipRow(
                    presets = presets,
                    onPresetSelected = { preset, name, names -> onDraftChange(draft.withPreset(preset, name, names)) }
                )
            }

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { dismissAnimated(onDismiss) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(Res.string.common_cancel))
                }
                Button(
                    onClick = { dismissAnimated(onConfirm) },
                    enabled = draft.total > Duration.ZERO,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.cook_start_text))
                }
            }
        }
    }
}

@Composable
private fun PresetChipRow(
    presets: List<TimerPreset>,
    onPresetSelected: (preset: TimerPreset, name: String, presetNames: List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val names = presets.map { it.name?.asString().orEmpty() }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        presets.forEachIndexed { index, preset ->
            SelectableChip(
                label = preset.label.asString(),
                selected = false,
                onClick = { onPresetSelected(preset, names[index], names) },
                role = Role.Button,
            )
        }
    }
}

@Composable
private fun DurationWheelRow(
    hours: Int,
    minutes: Int,
    seconds: Int,
    onHoursChange: (Int) -> Unit,
    onMinutesChange: (Int) -> Unit,
    onSecondsChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 48.dp
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), MaterialTheme.shapes.medium)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSizeCompat()
        ) {
            WheelColumn(
                range = 0..23,
                value = hours,
                itemHeight = itemHeight,
                onValueChange = onHoursChange,
                modifier = Modifier.width(56.dp).fillMaxHeight()
            )
            Text(
                stringResource(Res.string.common_hours_unit),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            WheelColumn(
                range = 0..59,
                value = minutes,
                itemHeight = itemHeight,
                onValueChange = onMinutesChange,
                modifier = Modifier.width(56.dp).fillMaxHeight()
            )
            Text(
                stringResource(Res.string.common_minutes_unit),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            WheelColumn(
                range = 0..59,
                value = seconds,
                itemHeight = itemHeight,
                onValueChange = onSecondsChange,
                modifier = Modifier.width(56.dp).fillMaxHeight()
            )
            Text(
                stringResource(Res.string.common_seconds_unit),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

/** Number of times the value range repeats in the backing list, so the wheel can scroll through
 * a boundary (e.g. seconds 59 -> 00) without running out of neighbors. Hours/minutes/seconds are
 * modular quantities, so looping is the correct behavior here, not just a visual patch: at 2000
 * loops a user would have to spin through roughly a thousand full wraps in either direction to
 * reach a true edge, which never happens in practice. */
private const val WHEEL_LOOP_COUNT = 2000

@Composable
private fun WheelColumn(
    range: IntRange,
    value: Int,
    itemHeight: Dp,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val values = remember(range) { range.toList() }
    val loopStart = remember(values) { WHEEL_LOOP_COUNT / 2 * values.size }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = loopStart + (value - range.first).coerceIn(0, values.lastIndex)
    )
    val flingBehavior = rememberSnapFlingBehavior(listState)
    val density = LocalDensity.current

    val centerIndex by remember {
        derivedStateOf {
            val itemHeightPx = with(density) { itemHeight.toPx() }
            val offsetItems = (listState.firstVisibleItemScrollOffset / itemHeightPx).roundToInt()
            listState.firstVisibleItemIndex + offsetItems
        }
    }

    // What the wheel sent out that hasn't come back as the value yet, oldest first.
    val sent = remember { ArrayDeque<Int>() }
    LaunchedEffect(centerIndex) {
        val centeredValue = values[centerIndex.mod(values.size)]
        if (centeredValue != (sent.lastOrNull() ?: value)) {
            sent.addLast(centeredValue)
            onValueChange(centeredValue)
        }
    }
    // Turns the wheel when a preset changes the value from outside.
    LaunchedEffect(value) {
        val echo = sent.indexOf(value)
        if (echo >= 0) {
            repeat(echo + 1) { sent.removeFirst() }
        } else {
            sent.clear()
            val offset = values.indexOf(value) - centerIndex.mod(values.size)
            if (value in range && offset != 0) listState.scrollToItem(centerIndex + offset)
        }
    }

    BoxWithConstraints(modifier = modifier) {
        // Content padding must leave exactly half a viewport above/below the item list so that
        // *any* item - including whichever one starts centered - can snap into true visual
        // center under the highlight band. The previous flat `itemHeight` padding under-padded
        // this (188dp viewport, 48dp item -> needs 70dp, not 48dp), which combined with a
        // non-looping list is what left a blank cell above a wheel sitting on a boundary value.
        val sidePadding = ((maxHeight - itemHeight) / 2).coerceAtLeast(0.dp)
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = sidePadding),
            modifier = Modifier.fillMaxSize()
        ) {
            items(count = WHEEL_LOOP_COUNT * values.size) { index ->
                val item = values[index.mod(values.size)]
                val isCenter = index == centerIndex
                Box(modifier = Modifier.height(itemHeight).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = item.toString().padStart(2, '0'),
                        style = if (isCenter) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                        color = if (isCenter) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        }
                    )
                }
            }
        }
    }
}

// endregion

// region shared helpers

@Composable
internal fun TimerRing(
    fraction: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 3.dp
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
        drawArc(color = trackColor, startAngle = -90f, sweepAngle = 360f, useCenter = false, style = stroke)
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * fraction.coerceIn(0f, 1f),
            useCenter = false,
            style = stroke
        )
    }
}

private fun Modifier.dashedBorder(color: Color, cornerRadius: Dp): Modifier = drawWithContent {
    drawContent()
    val stroke = Stroke(
        width = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
    )
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = stroke
    )
}

private fun Modifier.fillMaxSizeCompat(): Modifier = this.then(Modifier.fillMaxWidth().fillMaxHeight())

/** "3:07", or "1:04:30" from an hour up. Part of a second counts as a whole one, so a running
 * timer never reads 0:00. */
internal fun formatTimer(duration: Duration): String {
    val total = duration.inWholeMilliseconds.coerceAtLeast(0).let { (it + 999) / 1000 }
    val seconds = (total % 60).toString().padStart(2, '0')
    val minutes = total / 60 % 60
    val hours = total / 3600
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$seconds" else "$minutes:$seconds"
}

/** "8 min", "45 sec" or "1 min 30 sec". */
@Composable
internal fun formatPresetLength(duration: Duration): String {
    val minutes = duration.inWholeMinutes
    val seconds = duration.inWholeSeconds % 60
    return when {
        minutes == 0L -> stringResource(Res.string.common_seconds_short, seconds)
        seconds == 0L -> stringResource(Res.string.common_minutes_short, minutes)
        else -> stringResource(Res.string.duration_minutes_seconds, minutes, seconds)
    }
}

/** What's left on the timer, or "Done". */
@Composable
internal fun timerReadout(timer: CookTimerUi, nowMillis: Long): String =
    if (timer.isFinished(nowMillis)) stringResource(Res.string.cook_timer_done) else formatTimer(timer.remaining(nowMillis))

/** "2 min ago", "paused" or "until 6:31 PM". */
@Composable
private fun timerStatus(timer: CookTimerUi, finished: Boolean, nowMillis: Long): String {
    val deadline = timer.deadlineEpochMillis ?: return stringResource(Res.string.cook_timer_paused)
    if (finished) {
        val minutes = timer.minutesSinceFinished(nowMillis)
        return if (minutes == 0) {
            stringResource(Res.string.cook_timer_just_now)
        } else {
            stringResource(Res.string.cook_timer_minutes_ago, minutes)
        }
    }
    val is24Hour = rememberIs24HourClock()
    val time = remember(deadline, is24Hour) {
        Instant.fromEpochMilliseconds(deadline).toLocalDateTime(TimeZoneContext.System.currentTimeZone()).time.clockLabel(is24Hour)
    }
    return stringResource(Res.string.cook_timer_until, time)
}

private class TimerColors(
    val container: Color,
    val content: Color,
    val supporting: Color,
    val accent: Color,
    val track: Color,
    val outline: Color,
)

@Composable
private fun timerColors(timer: CookTimerUi, finished: Boolean): TimerColors {
    val scheme = MaterialTheme.colorScheme
    return when {
        timer.isRemoved || timer.isPaused -> TimerColors(
            container = scheme.surfaceContainer,
            content = scheme.onSurface,
            supporting = scheme.onSurfaceVariant,
            accent = OpenSimmer.Neutral500,
            track = scheme.outlineVariant,
            outline = scheme.outline,
        )
        finished -> TimerColors(
            container = scheme.inverseSurface,
            content = scheme.inverseOnSurface,
            supporting = scheme.inverseOnSurface.copy(alpha = 0.85f),
            accent = scheme.inversePrimary,
            track = scheme.inverseSurface,
            outline = OpenSimmer.Neutral500,
        )
        else -> TimerColors(
            container = scheme.primary.copy(alpha = 0.08f),
            content = scheme.onSurface,
            supporting = scheme.onSurfaceVariant,
            accent = scheme.primary,
            track = scheme.primaryContainer,
            outline = scheme.outline,
        )
    }
}

// endregion
