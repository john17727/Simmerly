package dev.juanrincon.opensimmer.mealplan.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import dev.juanrincon.opensimmer.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.core.presentation.shortDayLabel
import dev.juanrincon.opensimmer.core.presentation.weekRangeLabel
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanAddArgs
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanAddIntent
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanAddSideEffect
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanAddState
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_add
import opensimmer.shared.generated.resources.common_cancel
import opensimmer.shared.generated.resources.common_close
import opensimmer.shared.generated.resources.meal_plan_add_to_meal_plan
import opensimmer.shared.generated.resources.meal_plan_meal
import opensimmer.shared.generated.resources.meal_plan_plan_for_the_whole_week
import opensimmer.shared.generated.resources.meal_plan_when_any_day
import opensimmer.shared.generated.resources.meal_plan_when_day
import opensimmer.shared.generated.resources.meal_plan_when_today
import kotlin.time.Clock

/**
 * "Add to meal plan" from a recipe's details: the recipe is fixed, so only when, which meal and
 * servings are asked. A bottom sheet on a phone, the two-column add layout on wider windows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeMealPlanSheet(
    recipeId: String,
    onDismiss: () -> Unit,
    onAdded: (MealPlanEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { Clock.System.todayIn(TimeZoneContext.System.currentTimeZone()) }
    val args = remember(recipeId) { MealPlanAddArgs(date = today, type = MealType.Dinner, recipeId = recipeId) }
    val viewModel: MealPlanAddViewModel = koinViewModel(key = "recipe-meal-plan-${recipeId}") { parametersOf(args) }
    val state by viewModel.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    viewModel.collectSideEffect { effect ->
        when (effect) {
            is MealPlanAddSideEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message.asStringSuspend())
            is MealPlanAddSideEffect.Saved -> onAdded(effect.entry)
        }
    }
    val title = stringResource(Res.string.meal_plan_add_to_meal_plan)
    when {
        isTwoPaneWidth() -> Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(880.dp).heightIn(max = 720.dp),
            ) {
                Box {
                    MealPlanAddWide(state, viewModel::onEvent, state.plannedDays(), onDismiss, title)
                    SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
                }
            }
        }
        isMediumWidthOrWider() -> ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
            sheetMaxWidth = 880.dp,
            modifier = modifier,
        ) {
            Box(Modifier.fillMaxHeight(0.94f)) {
                MealPlanAddWide(state, viewModel::onEvent, state.plannedDays(), onDismiss, title)
                SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
            }
        }
        else -> ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
            modifier = modifier,
        ) {
            Box(Modifier.fillMaxHeight(0.94f)) {
                RecipeMealPlanPhone(state, viewModel::onEvent, onDismiss)
                SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
            }
        }
    }
}

/** Days with something planned, for the calendar dots. */
private fun MealPlanAddState.plannedDays() = weekEntries.filter { !it.isWholeWeek }.map { it.date }.toSet()

@Composable
private fun RecipeMealPlanPhone(
    state: MealPlanAddState,
    onEvent: (MealPlanAddIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val scheme = MaterialTheme.colorScheme
    var month by remember { mutableStateOf(state.date) }
    val recipe = state.allRecipes.firstOrNull { it.id == state.selectedRecipeId }
    Column(Modifier.fillMaxWidth().imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 24.dp, end = 8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.meal_plan_add_to_meal_plan), style = MaterialTheme.typography.headlineSmall)
                if (recipe != null) {
                    Text(recipe.name, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1)
                }
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.common_close)) }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            MonthCalendar(
                month = month,
                firstDay = state.firstDay,
                selected = state.date,
                today = state.today,
                plannedDays = state.plannedDays(),
                onSelect = { month = it; onEvent(MealPlanAddIntent.SetDate(it)) },
                onMonthChange = { month = it },
            )
            val days = state.date.weekDays(state.firstDay)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.meal_plan_plan_for_the_whole_week), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(weekRangeLabel(days.first(), days.last()), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Switch(
                    checked = state.wholeWeek,
                    onCheckedChange = {
                        haptics.toggle(it)
                        onEvent(MealPlanAddIntent.SetWholeWeek(it))
                    },
                    thumbContent = if (state.wholeWeek) {
                        { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }
                    } else null,
                )
            }
            HorizontalDivider(color = scheme.outlineVariant)
            Text(stringResource(Res.string.meal_plan_meal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MealType.entries.forEach { type ->
                    PlanFilterChip(
                        selected = state.type == type,
                        onClick = { onEvent(MealPlanAddIntent.SetType(type)) },
                        label = { Text(type.label()) },
                        leadingIcon = { Icon(type.icon(), null, modifier = Modifier.size(18.dp)) },
                    )
                }
            }
            LockedRecipe(state)
            RecipeExtras(state, onEvent)
        }
        HorizontalDivider(color = scheme.outlineVariant)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding()) {
            Text(
                when {
                    state.wholeWeek -> stringResource(Res.string.meal_plan_when_any_day, state.type.label())
                    state.date == state.today -> stringResource(Res.string.meal_plan_when_today, state.type.label(), state.date.shortDayLabel())
                    else -> stringResource(Res.string.meal_plan_when_day, state.type.label(), state.date.shortDayLabel())
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) }
                Button(onClick = { onEvent(MealPlanAddIntent.Save) }, enabled = state.canSave) { Text(stringResource(Res.string.common_add)) }
            }
        }
    }
}
