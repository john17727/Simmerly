package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.juanrincon.opensimmer.core.presentation.Eyebrow
import dev.juanrincon.opensimmer.core.presentation.StepperPill
import dev.juanrincon.opensimmer.core.presentation.StepperPillSize
import dev.juanrincon.opensimmer.core.presentation.VerticalScrollbar
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookStepUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.TimerOrigin
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeIntent
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeState
import dev.juanrincon.opensimmer.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.opensimmer.theme.LocalAmountFormat
import dev.juanrincon.opensimmer.theme.OpenSimmer
import dev.juanrincon.opensimmer.theme.dmSerifDisplayFontFamily
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_fewer_servings
import opensimmer.shared.generated.resources.common_more_servings
import opensimmer.shared.generated.resources.cook_add_timer
import opensimmer.shared.generated.resources.cook_dismiss_timer
import opensimmer.shared.generated.resources.cook_ingredients
import opensimmer.shared.generated.resources.cook_no_timers_running
import opensimmer.shared.generated.resources.cook_of_ready
import opensimmer.shared.generated.resources.cook_pause_timer
import opensimmer.shared.generated.resources.cook_resume_timer
import opensimmer.shared.generated.resources.cook_this_step
import opensimmer.shared.generated.resources.cook_timers

/**
 * The console's right-hand column: every running timer, then the full ingredient list with
 * check-off. On the phone both of these are behind sheets or stranded on the mise en place screen —
 * here they stay in view while the cook works through the steps.
 */
@Composable
internal fun DesktopCookSidebar(
    state: CookModeState,
    step: CookStepUi,
    onEvent: (CookModeIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val recipe = state.recipe
    val stepName = state.currentStep?.instruction?.summary?.asString().orEmpty()
    val stepIngredientIds = step.ingredients.mapTo(mutableSetOf()) { it.referenceId }

    Column(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 18.dp, bottom = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Eyebrow(stringResource(Res.string.cook_timers))
                Text(
                    stringResource(Res.string.cook_add_timer),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onEvent(CookModeIntent.ShowNewTimerSheet(stepName)) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            if (state.timers.isEmpty()) {
                Text(
                    stringResource(Res.string.cook_no_timers_running),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 10.dp)
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(end = 10.dp)
                ) {
                    state.timers.forEach { timer ->
                        DesktopTimerCard(
                            timer = timer,
                            nowMillis = state.nowMillis,
                            onToggle = {
                                onEvent(
                                    if (timer.isPaused) {
                                        CookModeIntent.ResumeTimer(timer.id)
                                    } else {
                                        CookModeIntent.PauseTimer(timer.id)
                                    }
                                )
                            },
                            onDismiss = { onEvent(CookModeIntent.CancelTimer(timer.id)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Eyebrow(stringResource(Res.string.cook_ingredients))
                Text(
                    stringResource(Res.string.cook_of_ready, state.readyIngredientCount, recipe.ingredients.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (recipe.isParsed) {
                StepperPill(
                    label = recipe.formattedServings.asString(),
                    canDecrease = recipe.servings > 1,
                    onDecrease = { onEvent(CookModeIntent.RemoveServing) },
                    onIncrease = { onEvent(CookModeIntent.AddServing) },
                    decreaseDescription = stringResource(Res.string.common_fewer_servings),
                    increaseDescription = stringResource(Res.string.common_more_servings),
                    size = StepperPillSize.Compact,
                    labelMinWidth = 72.dp,
                )
            }
        }

        val ingredientListState = rememberLazyListState()
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                state = ingredientListState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(recipe.ingredients, key = { it.referenceId }) { ingredient ->
                    SidebarIngredientRow(
                        ingredient = ingredient,
                        checked = ingredient.referenceId in state.checkedIngredientIds,
                        usedInThisStep = ingredient.referenceId in stepIngredientIds,
                        onToggle = {
                            onEvent(CookModeIntent.ToggleIngredient(ingredient.referenceId))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            VerticalScrollbar(
                ingredientListState,
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
            )
        }
    }
}

@Composable
private fun DesktopTimerCard(
    timer: CookTimerUi,
    nowMillis: Long,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finished = timer.isFinished(nowMillis)
    val fromStep = timer.origin == TimerOrigin.DETECTED

    // A finished timer inverts to the dark card, which is the only alert desktop gets — there is
    // no CookTimerAlerts implementation on the JVM target.
    val container = when {
        finished -> MaterialTheme.colorScheme.inverseSurface
        fromStep -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surface
    }
    val onContainer =
        if (finished) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface
    val border = when {
        finished -> MaterialTheme.colorScheme.inverseSurface
        fromStep -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val accent = when {
        finished -> MaterialTheme.colorScheme.primary
        fromStep -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(container)
            .border(1.dp, border, MaterialTheme.shapes.medium)
            .padding(12.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
            TimerRing(
                progress = timer.progress(nowMillis),
                color = accent,
                trackColor = if (finished) {
                    MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                modifier = Modifier.size(40.dp)
            )
            Icon(
                imageVector = when {
                    finished -> Icons.Default.NotificationsActive
                    timer.isPaused -> Icons.Default.Pause
                    else -> Icons.Default.Timer
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                formatTimer(timer.remaining(nowMillis)),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = dmSerifDisplayFontFamily(),
                    fontSize = 27.sp,
                    lineHeight = 31.sp
                ),
                color = if (!finished && timer.isPaused) OpenSimmer.Neutral500 else onContainer
            )
            Text(
                timerSubtitle(timer, finished),
                style = MaterialTheme.typography.bodySmall,
                color = if (finished) {
                    MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        if (!finished) {
            IconButton(onClick = onToggle) {
                Icon(
                    if (timer.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = if (timer.isPaused) stringResource(Res.string.cook_resume_timer) else stringResource(Res.string.cook_pause_timer),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onDismiss) {
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(Res.string.cook_dismiss_timer),
                tint = if (finished) {
                    MaterialTheme.colorScheme.inverseOnSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun SidebarIngredientRow(
    ingredient: IngredientUi,
    checked: Boolean,
    usedInThisStep: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(
                if (usedInThisStep) {
                    MaterialTheme.colorScheme.surfaceContainerLow
                } else {
                    Color.Transparent
                }
            )
            .clickable(onClick = onToggle)
            .padding(10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .then(
                    if (checked) {
                        Modifier.background(MaterialTheme.colorScheme.primary)
                    } else {
                        Modifier.border(
                            2.dp,
                            MaterialTheme.colorScheme.outline,
                            MaterialTheme.shapes.extraSmall
                        )
                    }
                )
        ) {
            if (checked) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ingredient.formattedQuantity(LocalAmountFormat.current)?.let { quantity ->
                    Text(
                        quantity,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (checked) {
                            OpenSimmer.Neutral500
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        textDecoration = if (checked) TextDecoration.LineThrough else null
                    )
                }
                Text(
                    ingredient.plainDisplay,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (checked) OpenSimmer.Neutral500 else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (checked) TextDecoration.LineThrough else null
                )
            }
            ingredient.plainNote?.takeIf { it.isNotBlank() }?.let { note ->
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = OpenSimmer.Neutral500
                )
            }
            ingredient.substitutionText?.let {
                Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = OpenSimmer.Neutral500)
            }
        }
        if (usedInThisStep) {
            Text(
                stringResource(Res.string.cook_this_step),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                ),
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        Spacer(modifier = Modifier.height(0.dp))
    }
}
