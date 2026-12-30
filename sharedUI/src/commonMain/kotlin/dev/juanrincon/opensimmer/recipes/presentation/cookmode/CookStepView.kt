package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.theme.LocalRecipeTextScale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.juanrincon.opensimmer.core.presentation.OpenSimmerMarkdown
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookStepUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeIntent
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeState
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookPhase
import dev.juanrincon.opensimmer.recipes.presentation.shared.IngredientChipRow
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.cook_end
import opensimmer.shared.generated.resources.cook_keep_cooking_in_bar
import opensimmer.shared.generated.resources.cook_finish
import opensimmer.shared.generated.resources.cook_next
import opensimmer.shared.generated.resources.cook_next_step
import opensimmer.shared.generated.resources.cook_previous_step
import opensimmer.shared.generated.resources.cook_step_of_text
import kotlin.time.Duration.Companion.minutes
import androidx.compose.foundation.lazy.items
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.StepTimerUi

private const val MAX_PROGRESS_SEGMENTS = 10

/**
 * A single cooking step (design frames 03 and 05 — the same composable, the only difference is
 * whether [CookModeState.timers] is empty). Renders whichever of image / ingredient chips /
 * detected-duration card the step actually has; a bare text-only step degrades cleanly.
 */
@Composable
internal fun CookStepView(
    state: CookModeState,
    onEvent: (CookModeIntent) -> Unit,
    onExit: () -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = state.steps
    val step = state.currentStep ?: return
    val recipe = state.recipe
    val isLastStep = state.stepIndex == steps.lastIndex
    val nextStepName = steps.getOrNull(state.stepIndex + 1)?.instruction?.summary?.asString()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        // The sheet hosting this screen draws edge-to-edge with its own insets zeroed out (see
        // CookModeSheet), so topBar/bottomBar below pad themselves against the status
        // and navigation bars directly instead of relying on Scaffold's automatic accounting.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp)
                ) {
                    IconButton(onClick = onExit) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(Res.string.cook_keep_cooking_in_bar))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.cook_step_of_text, state.stepIndex + 1, steps.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            recipe.title.asString(),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(onClick = onEnd, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(stringResource(Res.string.cook_end))
                    }
                }
                StepProgress(
                    current = state.stepIndex,
                    total = steps.size,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(12.dp))
                TimerRail(
                    timers = state.timers,
                    nowMillis = state.nowMillis,
                    onTimerClick = { onEvent(CookModeIntent.ShowTimerList) },
                    onAddTimerClick = { onEvent(CookModeIntent.ShowNewTimerSheet) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(4.dp))
            }
        },
        bottomBar = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                OutlinedIconButton(
                    onClick = { onEvent(CookModeIntent.PreviousStep) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.cook_previous_step))
                }
                Button(
                    onClick = { onEvent(CookModeIntent.NextStep) },
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(
                        text = when {
                            isLastStep -> stringResource(Res.string.cook_finish)
                            nextStepName != null -> stringResource(Res.string.cook_next, nextStepName)
                            else -> stringResource(Res.string.cook_next_step)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        if (isLastStep) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    ) { paddingValues ->
        StepBody(
            step = step,
            timers = state.currentStepTimers,
            onEvent = onEvent,
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        )
    }
}

@Composable
private fun StepProgress(current: Int, total: Int, modifier: Modifier = Modifier) {
    if (total <= MAX_PROGRESS_SEGMENTS) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier.height(4.dp)) {
            repeat(total) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(percent = 50))
                        .background(
                            if (index <= current) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                )
            }
        }
    } else {
        LinearProgressIndicator(
            progress = { (current + 1) / total.toFloat() },
            modifier = modifier.height(4.dp).clip(RoundedCornerShape(percent = 50)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            // Same stop-indicator suppression as MiseEnPlaceView's checklist bar - see there.
            drawStopIndicator = {}
        )
    }
}

@Composable
private fun StepBody(
    step: CookStepUi,
    timers: List<StepTimerUi>,
    onEvent: (CookModeIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
    ) {
        val image = step.instruction.images.firstOrNull()
        if (image != null) {
            item {
                AsyncImage(
                    model = image,
                    contentDescription = null,
                    // Full width, natural height - matches the step-image convention in
                    // RecipeDetailsSections.kt's InstructionEntry, rather than cropping to a
                    // fixed box that could cut off the parts of the photo that show the step.
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                )
            }
        }
        item {
            Text(
                step.instruction.summary.asString(),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (step.ingredients.isNotEmpty()) {
            item { IngredientChipRow(step.ingredients, modifier = Modifier.fillMaxWidth()) }
        }
        item {
            OpenSimmerMarkdown(
                step.instruction.text,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 18.sp * LocalRecipeTextScale.current,
                    lineHeight = 28.sp * LocalRecipeTextScale.current,
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(timers, key = { it.slot }) { timer ->
            StepTimerCard(timer, onEvent, modifier = Modifier.fillMaxWidth())
        }
    }
}

// region Previews

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun CookStepDetectedRangeLightPreview() {
    OpenSimmerTheme {
        CookStepView(
            state = CookModeState(loading = false, recipe = previewCookRecipe, phase = CookPhase.STEPS, stepIndex = 0),
            onEvent = {},
            onExit = {},
            onEnd = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun CookStepDetectedRangeDarkPreview() {
    OpenSimmerTheme(darkTheme = true) {
        CookStepView(
            state = CookModeState(loading = false, recipe = previewCookRecipe, phase = CookPhase.STEPS, stepIndex = 0),
            onEvent = {},
            onExit = {},
            onEnd = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun CookStepNoTimersLightPreview() {
    OpenSimmerTheme {
        CookStepView(
            state = CookModeState(loading = false, recipe = previewCookRecipe, phase = CookPhase.STEPS, stepIndex = 1),
            onEvent = {},
            onExit = {},
            onEnd = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun CookStepNoTimersDarkPreview() {
    OpenSimmerTheme(darkTheme = true) {
        CookStepView(
            state = CookModeState(loading = false, recipe = previewCookRecipe, phase = CookPhase.STEPS, stepIndex = 1),
            onEvent = {},
            onExit = {},
            onEnd = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun CookStepWithTimersLightPreview() {
    OpenSimmerTheme {
        CookStepView(
            state = CookModeState(
                loading = false,
                recipe = previewCookRecipe,
                phase = CookPhase.STEPS,
                stepIndex = 2,
                nowMillis = 1_000_000L,
                timers = listOf(
                    CookTimerUi(
                        id = "timer-1",
                        label = UiText.Dynamic("Step 2"),
                        total = 9.minutes,
                        deadlineEpochMillis = 1_000_000L + 372_000L
                    ),
                    CookTimerUi(
                        id = "timer-2",
                        label = UiText.Dynamic("Guanciale rest"),
                        total = 3.minutes,
                        deadlineEpochMillis = 1_000_000L + 108_000L
                    ),
                    CookTimerUi(
                        id = "timer-3",
                        label = UiText.Dynamic("Warm the plates"),
                        total = 10.minutes,
                        pausedRemainingMillis = 384_000L
                    ),
                    CookTimerUi(
                        id = "timer-4",
                        label = UiText.Dynamic("Rice"),
                        total = 15.minutes,
                        deadlineEpochMillis = 1_000_000L - 130_000L
                    )
                )
            ),
            onEvent = {},
            onExit = {},
            onEnd = {}
        )
    }
}

// endregion
