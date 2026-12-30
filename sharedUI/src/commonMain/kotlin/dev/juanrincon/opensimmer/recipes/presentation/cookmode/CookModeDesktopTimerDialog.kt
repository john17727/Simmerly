package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.compose.ui.semantics.Role
import dev.juanrincon.opensimmer.core.presentation.SelectableChip
import dev.juanrincon.opensimmer.core.presentation.Eyebrow
import dev.juanrincon.opensimmer.core.presentation.SyncedOutlinedTextField
import dev.juanrincon.opensimmer.core.presentation.rememberSyncedText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.TimerPreset
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.NewTimerDraft
import dev.juanrincon.opensimmer.theme.OpenSimmer
import dev.juanrincon.opensimmer.theme.dmSerifDisplayFontFamily
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_cancel
import opensimmer.shared.generated.resources.common_close
import opensimmer.shared.generated.resources.common_minutes_unit
import opensimmer.shared.generated.resources.common_seconds_unit
import opensimmer.shared.generated.resources.cook_enter_to_start_esc_to_close
import opensimmer.shared.generated.resources.cook_fewer
import opensimmer.shared.generated.resources.cook_from_this_recipe
import opensimmer.shared.generated.resources.cook_more
import opensimmer.shared.generated.resources.cook_name
import opensimmer.shared.generated.resources.cook_new_timer
import opensimmer.shared.generated.resources.cook_runs_alongside_your_other_timers_step
import opensimmer.shared.generated.resources.cook_start
import kotlin.time.Duration
import opensimmer.shared.generated.resources.common_hours_unit
import opensimmer.shared.generated.resources.cook_timer_name_hint

/**
 * The desktop replacement for [NewTimerSheet]. Same draft, same intents — but the sheet's looping
 * scroll wheels are a touch idiom that is miserable with a mouse, so the duration is typed or
 * stepped here instead.
 */
@Composable
internal fun DesktopNewTimerDialog(
    draft: NewTimerDraft,
    presets: List<TimerPreset>,
    stepNumber: Int,
    onDraftChange: (NewTimerDraft) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val canStart = draft.total > Duration.ZERO

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.width(496.dp).onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Enter, Key.NumPadEnter -> if (canStart) onConfirm() else return@onPreviewKeyEvent false
                    Key.Escape -> onDismiss()
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
        ) {
            Column(modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.cook_new_timer),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = dmSerifDisplayFontFamily(),
                                fontSize = 30.sp,
                                lineHeight = 36.sp
                            )
                        )
                        Text(
                            stringResource(Res.string.cook_runs_alongside_your_other_timers_step, stepNumber),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.common_close))
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 22.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                        .padding(vertical = 20.dp)
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    DurationField(
                        value = draft.hours,
                        unit = stringResource(Res.string.common_hours_unit),
                        max = 23,
                        wraps = false,
                        onValueChange = { onDraftChange(draft.copy(hours = it)) },
                        step = 1
                    )
                    DurationColon()
                    DurationField(
                        value = draft.minutes,
                        unit = stringResource(Res.string.common_minutes_unit),
                        max = 59,
                        onValueChange = { onDraftChange(draft.copy(minutes = it)) },
                        step = 1
                    )
                    DurationColon()
                    DurationField(
                        value = draft.seconds,
                        unit = stringResource(Res.string.common_seconds_unit),
                        max = 59,
                        onValueChange = { onDraftChange(draft.copy(seconds = it)) },
                        step = 5
                    )
                    Spacer(modifier = Modifier.weight(1f))
                }

                if (presets.isNotEmpty()) {
                    val names = presets.map { it.name?.asString().orEmpty() }
                    Eyebrow(stringResource(Res.string.cook_from_this_recipe), modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEachIndexed { index, preset ->
                            SelectableChip(
                                label = preset.label.asString(),
                                selected = draft.matches(preset, names[index]),
                                role = Role.RadioButton,
                                onClick = { onDraftChange(draft.withPreset(preset, names[index], names)) }
                            )
                        }
                    }
                }

                Eyebrow(stringResource(Res.string.cook_name), modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                SyncedOutlinedTextField(
                    value = draft.label,
                    onValueChange = { onDraftChange(draft.copy(label = it)) },
                    placeholder = { Text(stringResource(Res.string.cook_timer_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
                ) {
                    Text(
                        stringResource(Res.string.cook_enter_to_start_esc_to_close),
                        style = MaterialTheme.typography.bodySmall,
                        color = OpenSimmer.Neutral500,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text(stringResource(Res.string.common_cancel))
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = canStart,
                        shape = CircleShape,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                        Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                        Text(stringResource(Res.string.cook_start, formatTimer(draft.total)))
                    }
                }
            }
        }
    }
}

@Composable
private fun DurationColon() {
    Text(
        ":",
        style = MaterialTheme.typography.displaySmall.copy(
            fontFamily = dmSerifDisplayFontFamily(),
            fontSize = 40.sp
        ),
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(bottom = 22.dp)
    )
}

/**
 * A number from 0 to [max], always written with two digits. What's typed pushes the older digits
 * out, so typing 4 and then 5 reads 04, then 45. The arrows go round past either end if it [wraps].
 */
@Composable
private fun DurationField(
    value: Int,
    unit: String,
    max: Int,
    onValueChange: (Int) -> Unit,
    step: Int,
    modifier: Modifier = Modifier,
    wraps: Boolean = true,
) {
    // The input transformation already leaves the text in its final form, so what comes back as
    // `value` is what was sent. Stepper arrows and preset chips change it from outside the field.
    val state = rememberSyncedText(formatDuration(value)) { text -> text.toIntOrNull()?.let(onValueChange) }.field
    fun stepped(by: Int) = if (wraps) (value + by).mod(max + 1) else (value + by).coerceIn(0, max)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        StepperButton(
            onClick = { onValueChange(stepped(step)) },
            contentDescription = stringResource(Res.string.cook_more, unit),
            icon = Icons.Default.KeyboardArrowUp
        )
        // A BasicTextField in a plain bordered box rather than an OutlinedTextField: M3's decoration
        // box reserves room for a label and its own vertical padding, which clips a 48sp glyph
        // inside the artboard's 76dp-tall field. The artboard's control has no label anyway.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 96.dp, height = 76.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
        ) {
            BasicTextField(
                state = state,
                inputTransformation = {
                    val typed = asCharSequence().filter { it.isDigit() }.takeLast(2).toString().toIntOrNull() ?: 0
                    replace(0, length, formatDuration(if (typed > max) typed % 10 else typed))
                    placeCursorAtEnd()
                },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = dmSerifDisplayFontFamily(),
                    fontSize = 48.sp,
                    lineHeight = 56.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            )
        }
        Text(
            unit.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp
            ),
            color = OpenSimmer.Neutral500
        )
        StepperButton(
            onClick = { onValueChange(stepped(-step)) },
            contentDescription = stringResource(Res.string.cook_fewer, unit),
            icon = Icons.Default.KeyboardArrowDown
        )
    }
}

private fun formatDuration(value: Int): String = value.toString().padStart(2, '0')

@Composable
private fun StepperButton(
    onClick: () -> Unit,
    contentDescription: String,
    icon: ImageVector
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 32.dp, height = 26.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

