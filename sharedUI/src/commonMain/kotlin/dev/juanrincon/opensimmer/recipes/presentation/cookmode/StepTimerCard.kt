package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.recipes.domain.ParsedDuration
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.StepTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeIntent
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.cook_from_this_step
import opensimmer.shared.generated.resources.cook_range_minutes
import opensimmer.shared.generated.resources.cook_range_seconds
import opensimmer.shared.generated.resources.cook_set_for_this_step
import opensimmer.shared.generated.resources.cook_start
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/**
 * A time the step names, ready to start as a timer. A range such as "25 to 30 minutes" can't be
 * reduced to one number, so it adds a chip for each length worth offering (see
 * [suggestedTimerOptions][dev.juanrincon.opensimmer.recipes.domain.suggestedTimerOptions]).
 */
@Composable
internal fun StepTimerCard(
    timer: StepTimerUi,
    onEvent: (CookModeIntent) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
    contentPadding: PaddingValues = PaddingValues(12.dp),
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(containerColor)
            .border(1.dp, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium)
            .padding(contentPadding)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Default.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(timeLabel(timer.time), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (timer.setByHand) {
                        stringResource(Res.string.cook_set_for_this_step)
                    } else {
                        stringResource(Res.string.cook_from_this_step)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { onEvent(CookModeIntent.StartStepTimer(timer)) },
                shape = CircleShape,
                modifier = Modifier.height(40.dp)
            ) {
                Text(stringResource(Res.string.cook_start, formatPresetLength(timer.selected)))
            }
        }
        if (timer.options.size > 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.selectableGroup()
            ) {
                timer.options.forEach { option ->
                    LengthChip(
                        length = option,
                        selected = option == timer.selected,
                        onClick = { onEvent(CookModeIntent.SelectRangeOption(timer.slot, option)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LengthChip(length: Duration, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(40.dp)
            .clip(shape)
            .background(if (selected) scheme.primary else scheme.surface)
            .border(1.dp, if (selected) scheme.primary else scheme.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            formatPresetLength(length),
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) scheme.onPrimary else scheme.onSurface
        )
    }
}

/** "5 min" or "25 to 30 min". */
@Composable
private fun timeLabel(time: ParsedDuration): String {
    val upper = time.upperBound?.takeIf { time.isRange } ?: return formatPresetLength(time.duration)
    val wholeMinutes = time.duration.inWholeSeconds % 60 == 0L && upper.inWholeSeconds % 60 == 0L
    return if (wholeMinutes) {
        stringResource(Res.string.cook_range_minutes, time.duration.inWholeMinutes, upper.inWholeMinutes)
    } else {
        stringResource(Res.string.cook_range_seconds, time.duration.inWholeSeconds, upper.inWholeSeconds)
    }
}
