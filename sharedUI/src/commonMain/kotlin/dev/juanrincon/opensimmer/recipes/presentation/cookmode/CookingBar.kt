package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeIntent
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeState
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookPhase
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.cook_add_minute
import opensimmer.shared.generated.resources.cook_add_minute_to
import opensimmer.shared.generated.resources.cook_all_steps_done
import opensimmer.shared.generated.resources.cook_back_to_cooking
import opensimmer.shared.generated.resources.cook_back_to_cooking_recipe
import opensimmer.shared.generated.resources.cook_dismiss_timer
import opensimmer.shared.generated.resources.cook_mise_en_place
import opensimmer.shared.generated.resources.cook_open
import opensimmer.shared.generated.resources.cook_pause
import opensimmer.shared.generated.resources.cook_resume
import opensimmer.shared.generated.resources.cook_step_of
import opensimmer.shared.generated.resources.cook_timer_is_done
import opensimmer.shared.generated.resources.cook_timers_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What's being cooked, on every screen outside cook mode: the step, and the timer that matters most
 * with its pause button. Turns dark once that timer is done. Tapping it goes back to cook mode.
 */
@Composable
internal fun CookingBar(
    state: CookModeState,
    onEvent: (CookModeIntent) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timers = state.barTimers
    val timer = timers.firstOrNull()
    val finished = timer?.isFinished(state.nowMillis) == true
    val scheme = MaterialTheme.colorScheme
    val content = if (finished) scheme.inverseOnSurface else scheme.onSurface
    val supporting = if (finished) content.copy(alpha = 0.85f) else scheme.onSurfaceVariant

    Surface(
        color = if (finished) scheme.inverseSurface else scheme.surface,
        contentColor = content,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(Modifier.height(64.dp)) {
            if (!finished) HorizontalDivider(color = scheme.outlineVariant)
            if (timer != null && !finished) {
                Box(
                    Modifier
                        .fillMaxWidth(1f - timer.remainingFraction(state.nowMillis))
                        .height(3.dp)
                        .background(if (timer.isPaused) scheme.outline else scheme.primary)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 4.dp)) {
                BackToCooking(
                    state = state,
                    title = if (timer != null && finished) {
                        stringResource(Res.string.cook_timer_is_done, timer.label.asString())
                    } else {
                        state.recipe.title.asString()
                    },
                    line = if (finished) state.recipe.title.asString() else state.barLine(timers.size),
                    supporting = supporting,
                    onOpen = onOpen,
                    modifier = Modifier.padding(start = 12.dp),
                )
                when {
                    timer == null -> Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, tint = supporting)
                    }
                    finished -> {
                        AddMinuteButton(timer, content, onEvent)
                        ClearButton(timer, content, onEvent)
                    }
                    else -> {
                        Text(
                            timerReadout(timer, state.nowMillis),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                        IconButton(onClick = { onEvent(timer.toggleIntent()) }) {
                            Icon(timer.toggleIcon(), contentDescription = timer.toggleLabel())
                        }
                    }
                }
            }
        }
    }
}

/** The bar on a foldable or a desktop window, with room for every timer and its own controls. */
@Composable
internal fun WideCookingBar(
    state: CookModeState,
    onEvent: (CookModeIntent) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.height(72.dp)) {
            val timersMaxWidth = maxWidth * 0.55f
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp),
            ) {
                BackToCooking(
                    state = state,
                    title = state.recipe.title.asString(),
                    line = state.barLine(timerCount = 0),
                    supporting = MaterialTheme.colorScheme.onSurfaceVariant,
                    onOpen = onOpen,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.widthIn(max = timersMaxWidth).horizontalScroll(rememberScrollState()),
                ) {
                    state.barTimers.forEach { timer ->
                        key(timer.id) { BarTimer(timer, state.nowMillis, onEvent) }
                    }
                }
                FilledTonalButton(onClick = onOpen, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
                    Icon(Icons.Default.OpenInFull, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(if (isTwoPaneWidth()) Res.string.cook_back_to_cooking else Res.string.cook_open),
                        maxLines = 1,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.BackToCooking(
    state: CookModeState,
    title: String,
    line: String,
    supporting: Color,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(Res.string.cook_back_to_cooking_recipe, state.recipe.title.asString())
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(onClickLabel = label, role = Role.Button, onClick = onOpen)
            .then(modifier),
    ) {
        AsyncImage(
            model = state.recipe.image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(44.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainer),
        )
        Column {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                line,
                style = MaterialTheme.typography.bodySmall,
                color = supporting,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BarTimer(timer: CookTimerUi, nowMillis: Long, onEvent: (CookModeIntent) -> Unit) {
    val finished = timer.isFinished(nowMillis)
    val scheme = MaterialTheme.colorScheme
    val content = if (finished) scheme.inverseOnSurface else scheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(48.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (finished) scheme.inverseSurface else scheme.surfaceContainer)
            .padding(horizontal = 4.dp),
    ) {
        if (finished) {
            Icon(
                Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = scheme.inversePrimary,
                modifier = Modifier.padding(horizontal = 8.dp).size(22.dp),
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(CircleShape)
                    .clickable(role = Role.Button) { onEvent(timer.toggleIntent()) },
            ) {
                TimerRing(
                    fraction = timer.remainingFraction(nowMillis),
                    color = if (timer.isPaused) scheme.outline else scheme.primary,
                    trackColor = scheme.outlineVariant,
                    modifier = Modifier.size(32.dp),
                )
                Icon(timer.toggleIcon(), contentDescription = timer.toggleLabel(), modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.padding(start = 4.dp).widthIn(max = 160.dp)) {
            Text(
                timerReadout(timer, nowMillis),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
            )
            Text(
                timer.label.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = if (finished) content.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AddMinuteButton(timer, content, onEvent)
        if (finished) ClearButton(timer, content, onEvent)
    }
}

@Composable
private fun AddMinuteButton(timer: CookTimerUi, color: Color, onEvent: (CookModeIntent) -> Unit) {
    val label = stringResource(Res.string.cook_add_minute_to, timer.label.asString())
    TextButton(
        onClick = { onEvent(CookModeIntent.AddMinute(timer.id)) },
        colors = ButtonDefaults.textButtonColors(contentColor = color),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier.semantics { contentDescription = label },
    ) {
        Text(stringResource(Res.string.cook_add_minute), maxLines = 1, modifier = Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun ClearButton(timer: CookTimerUi, color: Color, onEvent: (CookModeIntent) -> Unit) {
    IconButton(onClick = { onEvent(CookModeIntent.RemoveTimer(timer.id)) }, modifier = Modifier.width(40.dp)) {
        Icon(
            Icons.Default.Close,
            contentDescription = stringResource(Res.string.cook_dismiss_timer, timer.label.asString()),
            tint = color,
        )
    }
}

private fun CookTimerUi.toggleIntent(): CookModeIntent =
    if (isPaused) CookModeIntent.ResumeTimer(id) else CookModeIntent.PauseTimer(id)

private fun CookTimerUi.toggleIcon() = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause

@Composable
private fun CookTimerUi.toggleLabel(): String =
    stringResource(if (isPaused) Res.string.cook_resume else Res.string.cook_pause, label.asString())

/** Where the cook is. With several timers going, how many takes the place of the step's name. */
@Composable
private fun CookModeState.barLine(timerCount: Int): String = when (phase) {
    CookPhase.MISE_EN_PLACE -> stringResource(Res.string.cook_mise_en_place)
    CookPhase.DONE -> stringResource(Res.string.cook_all_steps_done)
    CookPhase.STEPS -> {
        val step = stringResource(Res.string.cook_step_of, stepIndex + 1, recipe.instructions.size)
        val rest = if (timerCount > 1) {
            pluralStringResource(Res.plurals.cook_timers_count, timerCount, timerCount)
        } else {
            recipe.instructions.getOrNull(stepIndex)?.summary?.asString().orEmpty()
        }
        if (rest.isBlank()) step else "$step · $rest"
    }
}
