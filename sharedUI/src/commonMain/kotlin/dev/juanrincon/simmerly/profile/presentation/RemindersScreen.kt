package dev.juanrincon.simmerly.profile.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.compose.AsyncImage
import dev.juanrincon.simmerly.core.presentation.OutlinedSurface
import dev.juanrincon.simmerly.core.presentation.rememberAppHaptics
import dev.juanrincon.simmerly.core.presentation.rememberIs24HourClock
import dev.juanrincon.simmerly.core.presentation.rememberNotificationPermissionRequest
import dev.juanrincon.simmerly.mealplan.domain.MealType
import dev.juanrincon.simmerly.mealplan.presentation.label
import dev.juanrincon.simmerly.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.simmerly.reminders.domain.NotificationStatus
import dev.juanrincon.simmerly.reminders.domain.formatClock
import dev.juanrincon.simmerly.reminders.domain.formatMinutes
import dev.juanrincon.simmerly.settings.domain.ReminderSettings
import dev.juanrincon.simmerly.settings.presentation.RemindersUiState
import dev.juanrincon.simmerly.settings.presentation.RemindersViewModel
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.*

/** Reminders as its own phone screen. */
@Composable
fun RemindersScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RemindersViewModel = koinViewModel(),
) {
    SubScreenScaffold(
        title = stringResource(Res.string.profile_row_reminders),
        onBack = onBack,
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        RemindersContent(
            viewModel,
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        )
    }
}

/** The Reminders setting without a header, so the two-pane layout can supply its own. */
@Composable
fun RemindersContent(
    viewModel: RemindersViewModel = koinViewModel(),
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    val requestPermission = rememberNotificationPermissionRequest { viewModel.onResume() }
    // Turning a reminder on is the moment to ask; a "no" leaves it on and shows the banner.
    val askIfNeeded: (Boolean) -> Unit = { on ->
        if (on && state.notifications == NotificationStatus.NotAsked) {
            viewModel.onPermissionRequested()
            requestPermission()
        }
    }
    RemindersBody(
        state = state,
        callbacks = RemindersCallbacks(
            onMealEnabled = { askIfNeeded(it); viewModel.onMealEnabledChanged(it) },
            onMealTime = viewModel::onMealTimeChanged,
            onMealType = viewModel::onMealTypeSelected,
            onNudge = viewModel::onNudgeChanged,
            onCookEnabled = { askIfNeeded(it); viewModel.onCookEnabledChanged(it) },
            onReadyBy = viewModel::onReadyByChanged,
            onPlanEnabled = { askIfNeeded(it); viewModel.onPlanEnabledChanged(it) },
            onPlanDay = viewModel::onPlanDaySelected,
            onPlanTime = viewModel::onPlanTimeChanged,
            onFixNotifications = {
                if (state.notifications == NotificationStatus.NotAsked) {
                    viewModel.onPermissionRequested()
                    requestPermission()
                } else {
                    viewModel.onOpenSystemSettings()
                }
            },
        ),
        modifier = modifier,
    )
}

internal class RemindersCallbacks(
    val onMealEnabled: (Boolean) -> Unit = {},
    val onMealTime: (LocalTime) -> Unit = {},
    val onMealType: (MealType) -> Unit = {},
    val onNudge: (Boolean) -> Unit = {},
    val onCookEnabled: (Boolean) -> Unit = {},
    val onReadyBy: (LocalTime) -> Unit = {},
    val onPlanEnabled: (Boolean) -> Unit = {},
    val onPlanDay: (DayOfWeek) -> Unit = {},
    val onPlanTime: (LocalTime) -> Unit = {},
    val onFixNotifications: () -> Unit = {},
)

@Composable
internal fun RemindersBody(
    state: RemindersUiState,
    callbacks: RemindersCallbacks,
    modifier: Modifier = Modifier,
) {
    val is24 = rememberIs24HourClock()
    val format: (LocalTime) -> String = { formatTime(it, is24) }
    val r = state.reminders
    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.fillMaxWidth().padding(bottom = 32.dp),
    ) {
        if (state.blocked) {
            BlockedBanner(state.notifications, callbacks.onFixNotifications)
        }

        NotificationPreview(state, r, format, Modifier.alpha(if (state.blocked) 0.5f else 1f))

        ReminderCard(
            icon = Icons.Rounded.Restaurant,
            title = stringResource(r.meal.meal.reminderTitle()),
            subtitle = if (r.meal.enabled) {
                stringResource(Res.string.reminders_every_day_at, format(r.meal.time))
            } else {
                stringResource(Res.string.reminders_off)
            },
            checked = r.meal.enabled,
            onCheckedChange = callbacks.onMealEnabled,
        ) {
            TimeRow(stringResource(Res.string.reminders_time), r.meal.time, is24, format, callbacks.onMealTime)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(Res.string.reminders_about),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MealChips(r.meal.meal, callbacks.onMealType)
            }
            NudgeRow(r.meal.nudgeWhenEmpty, callbacks.onNudge)
        }

        ReminderCard(
            icon = Icons.Rounded.SoupKitchen,
            title = stringResource(Res.string.reminders_cook_title),
            subtitle = stringResource(
                if (r.cook.enabled) Res.string.reminders_cook_on_sub else Res.string.reminders_cook_off_sub
            ),
            checked = r.cook.enabled,
            onCheckedChange = callbacks.onCookEnabled,
            spacing = 8,
        ) {
            TimeRow(stringResource(Res.string.reminders_ready_by), r.cook.readyBy, is24, format, callbacks.onReadyBy)
            Caption(
                state.cookTonight?.let {
                    stringResource(Res.string.reminders_cook_tonight, format(it.at), it.recipeName, formatMinutes(it.minutes))
                } ?: stringResource(Res.string.reminders_cook_none)
            )
        }

        ReminderCard(
            icon = Icons.Rounded.EditCalendar,
            title = stringResource(Res.string.reminders_plan_title),
            subtitle = if (r.plan.enabled) {
                stringResource(Res.string.reminders_plan_sub, r.plan.day.plural(), format(r.plan.time))
            } else {
                stringResource(Res.string.reminders_off)
            },
            checked = r.plan.enabled,
            onCheckedChange = callbacks.onPlanEnabled,
        ) {
            Caption(stringResource(Res.string.reminders_plan_week_start))
            WeekdayRow(state.firstDayOfWeek, r.plan.day, callbacks.onPlanDay)
            TimeRow(stringResource(Res.string.reminders_time), r.plan.time, is24, format, callbacks.onPlanTime)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
            Icon(
                Icons.Rounded.Info,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Caption(stringResource(Res.string.reminders_footnote))
        }
    }
}

@Composable
private fun BlockedBanner(status: NotificationStatus, onFix: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.primaryContainer.copy(alpha = 0.35f))
            .border(1.dp, scheme.primaryContainer, RoundedCornerShape(12.dp))
            .padding(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconCircle(Icons.Rounded.NotificationsOff, on = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(Res.string.reminders_blocked_title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onPrimaryContainer,
                )
                Text(
                    stringResource(
                        if (status == NotificationStatus.NotAsked) Res.string.reminders_not_asked_body
                        else Res.string.reminders_blocked_body
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Button(
            onClick = onFix,
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            modifier = Modifier.align(Alignment.End),
        ) {
            if (status == NotificationStatus.NotAsked) {
                Text(stringResource(Res.string.reminders_allow))
            } else {
                Text(stringResource(Res.string.reminders_open_settings))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(ButtonDefaults.IconSize))
            }
        }
    }
}

/** A mock notification: the next real planned meal when there is one, else sample copy. */
@Composable
private fun NotificationPreview(
    state: RemindersUiState,
    reminders: ReminderSettings,
    format: (LocalTime) -> String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val preview = state.preview
    val (sampleTitle, sampleBody) = reminders.meal.meal.sample()
    val title = preview?.title ?: stringResource(sampleTitle)
    val body = preview?.body ?: stringResource(sampleBody)
    val previewLabel = stringResource(Res.string.reminders_preview_label)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(scheme.primaryContainer, scheme.surfaceContainerHigh)))
            .padding(16.dp)
            .semantics { contentDescription = "$previewLabel. $title. $body" },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(2.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.surface.copy(alpha = 0.92f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(scheme.primary),
                ) {
                    Icon(Icons.Rounded.SoupKitchen, null, tint = scheme.onPrimary, modifier = Modifier.size(14.dp))
                }
                Text(
                    stringResource(Res.string.reminders_preview_app),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(format(reminders.meal.time), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                val imageModifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                if (preview == null) {
                    androidx.compose.foundation.Image(
                        painterResource(Res.drawable.recipe_3),
                        null,
                        contentScale = ContentScale.Crop,
                        modifier = imageModifier,
                    )
                } else if (preview.imageUrl != null) {
                    AsyncImage(preview.imageUrl, null, contentScale = ContentScale.Crop, modifier = imageModifier)
                }
            }
            if (preview == null || preview.recipeId != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 2.dp)) {
                    ActionLabel(stringResource(Res.string.reminders_preview_view_recipe))
                    if (preview == null || preview.addToList) {
                        ActionLabel(stringResource(Res.string.reminders_preview_add_to_list))
                    }
                }
            }
        }
        Text(
            stringResource(Res.string.reminders_preview_caption),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ActionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** A reminder's switch row, with its options below while it's on. */
@Composable
private fun ReminderCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    spacing: Int = 12,
    options: @Composable () -> Unit,
) {
    val haptics = rememberAppHaptics()
    OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = checked,
                        role = Role.Switch,
                        onValueChange = {
                            haptics.toggle(it)
                            onCheckedChange(it)
                        },
                    )
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                IconCircle(icon, on = checked)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    thumbContent = if (checked) {
                        { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                    } else null,
                )
            }
            AnimatedVisibility(checked) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(spacing.dp),
                    modifier = Modifier.fillMaxWidth().padding(start = 72.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                ) {
                    options()
                }
            }
        }
    }
}

@Composable
private fun IconCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (on) scheme.primaryContainer else scheme.surfaceContainerHighest),
    ) {
        Icon(icon, null, tint = if (on) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    }
}

/** A label with a time chip that opens a time picker. */
@Composable
private fun TimeRow(
    label: String,
    time: LocalTime,
    is24: Boolean,
    format: (LocalTime) -> String,
    onPick: (LocalTime) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Surface(
            onClick = { picking = true },
            shape = CircleShape,
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            modifier = Modifier.semantics { contentDescription = "$label, ${format(time)}" },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.heightIn(min = 36.dp).padding(start = 10.dp, end = 14.dp),
            ) {
                Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp))
                Text(format(time), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (picking) {
        TimePickerDialog(
            initial = time,
            is24 = is24,
            onDismiss = { picking = false },
            onConfirm = {
                picking = false
                onPick(it)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    initial: LocalTime,
    is24: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val pickerState = rememberTimePickerState(initial.hour, initial.minute, is24Hour = is24)
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.Start) {
                Text(
                    stringResource(Res.string.reminders_pick_time),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 20.dp),
                )
                TimePicker(pickerState, Modifier.align(Alignment.CenterHorizontally))
                Row(Modifier.align(Alignment.End)) {
                    TextButton(onClick = onDismiss) { Text(stringResource(Res.string.profile_cancel)) }
                    TextButton(onClick = { onConfirm(LocalTime(pickerState.hour, pickerState.minute)) }) {
                        Text(stringResource(Res.string.reminders_ok))
                    }
                }
            }
        }
    }
}

@Composable
private fun MealChips(selected: MealType, onSelect: (MealType) -> Unit) {
    val haptics = rememberAppHaptics()
    // Wraps like the design's chip row when the pane is narrow.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
        REMINDER_MEALS.forEach { meal ->
            FilterChip(
                selected = meal == selected,
                onClick = {
                    if (meal != selected) haptics.tick()
                    onSelect(meal)
                },
                label = { Text(meal.label()) },
                leadingIcon = if (meal == selected) {
                    { Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else null,
            )
        }
    }
}

@Composable
private fun NudgeRow(checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = rememberAppHaptics()
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = {
                    haptics.toggle(it)
                    onChange(it)
                },
            )
            .padding(vertical = 4.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.size(24.dp))
        Column {
            Text(stringResource(Res.string.reminders_nudge), style = MaterialTheme.typography.bodyMedium)
            Caption(stringResource(Res.string.reminders_nudge_sub))
        }
    }
}

/** Seven day circles, starting on the household's first day of the week. */
@Composable
private fun WeekdayRow(firstDay: DayOfWeek, selected: DayOfWeek, onSelect: (DayOfWeek) -> Unit) {
    val haptics = rememberAppHaptics()
    val scheme = MaterialTheme.colorScheme
    val days = (0 until 7).map { DayOfWeek.entries[(firstDay.ordinal + it) % 7] }
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().selectableGroup(),
    ) {
        days.forEach { day ->
            val on = day == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .then(
                        if (on) Modifier.background(scheme.primary)
                        else Modifier.border(1.dp, scheme.outline, CircleShape)
                    )
                    .selectable(
                        selected = on,
                        role = Role.RadioButton,
                        onClick = {
                            if (!on) haptics.tick()
                            onSelect(day)
                        },
                    )
                    .semantics { contentDescription = day.fullName() },
            ) {
                Text(
                    day.fullName().take(1),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (on) scheme.onPrimary else scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

private val REMINDER_MEALS = listOf(MealType.Breakfast, MealType.Lunch, MealType.Dinner)

private fun MealType.reminderTitle() = when (this) {
    MealType.Breakfast -> Res.string.reminders_meal_breakfast
    MealType.Lunch -> Res.string.reminders_meal_lunch
    else -> Res.string.reminders_meal_dinner
}

private fun MealType.sample() = when (this) {
    MealType.Breakfast -> Res.string.reminders_sample_breakfast_title to Res.string.reminders_sample_breakfast_body
    MealType.Lunch -> Res.string.reminders_sample_lunch_title to Res.string.reminders_sample_lunch_body
    else -> Res.string.reminders_sample_dinner_title to Res.string.reminders_sample_dinner_body
}

private fun DayOfWeek.fullName(): String = name.lowercase().replaceFirstChar { it.uppercase() }

private fun DayOfWeek.plural(): String = fullName() + "s"

internal fun formatTime(time: LocalTime, is24: Boolean): String =
    if (is24) "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
    else formatClock(time)
