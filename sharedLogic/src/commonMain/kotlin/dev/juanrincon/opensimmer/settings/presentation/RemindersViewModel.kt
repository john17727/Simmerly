package dev.juanrincon.opensimmer.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanRepository
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.reminders.domain.NotificationAccess
import dev.juanrincon.opensimmer.reminders.domain.NotificationStatus
import dev.juanrincon.opensimmer.reminders.domain.ReminderContent
import dev.juanrincon.opensimmer.reminders.domain.REMINDER_HORIZON_DAYS
import dev.juanrincon.opensimmer.reminders.domain.ReminderPlanner
import dev.juanrincon.opensimmer.settings.domain.CookReminder
import dev.juanrincon.opensimmer.settings.domain.MealReminder
import dev.juanrincon.opensimmer.settings.domain.PlanReminder
import dev.juanrincon.opensimmer.settings.domain.ReminderSettings
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

data class RemindersUiState(
    val reminders: ReminderSettings = ReminderSettings(),
    val notifications: NotificationStatus = NotificationStatus.Allowed,
    /** The weekday row starts here. */
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    /** The next planned [MealReminder.meal] as it'd be announced; null shows sample copy instead. */
    val preview: ReminderContent? = null,
    /** Tonight's cooking nudge, for the caption; null when no dinner tonight has a total time. */
    val cookTonight: CookTonight? = null,
) {
    /** Shown when something is on but can't be delivered. */
    val blocked: Boolean get() = reminders.anyEnabled && notifications != NotificationStatus.Allowed
}

data class CookTonight(val at: LocalTime, val recipeName: String, val minutes: Int)

/** The Reminders setting. */
class RemindersViewModel(
    private val repository: SettingsRepository,
    private val mealPlan: MealPlanRepository,
    private val notificationAccess: NotificationAccess,
    private val clock: Clock = Clock.System,
    private val zone: () -> TimeZone = { TimeZoneContext.System.currentTimeZone() },
) : ViewModel() {

    private val today: LocalDate = clock.now().toLocalDateTime(zone()).date

    val state: StateFlow<RemindersUiState> = combine(
        repository.observe().map { it.reminders },
        notificationAccess.status,
        mealPlan.observeFirstDayOfWeek(),
        mealPlan.observeCached(today, ReminderPlanner.horizon(today).endInclusive),
    ) { reminders, status, firstDay, entries ->
        val cook = ReminderPlanner.cookFor(today, zone(), reminders.cook.readyBy, entries)
        RemindersUiState(
            reminders = reminders,
            notifications = status,
            firstDayOfWeek = firstDay,
            preview = (0 until REMINDER_HORIZON_DAYS).firstNotNullOfOrNull { offset ->
                val day = today.plus(offset, DateTimeUnit.DAY)
                if (ReminderPlanner.mealsOn(day, reminders.meal.meal, entries).isEmpty()) null
                else ReminderPlanner.mealContent(day, reminders.meal, entries)
            },
            cookTonight = cook?.let {
                CookTonight(
                    at = it.fireAt.toLocalDateTime(zone()).time,
                    recipeName = it.recipeName,
                    minutes = it.minutes,
                )
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RemindersUiState())

    fun onMealEnabledChanged(value: Boolean) = updateMeal { it.copy(enabled = value) }
    fun onMealTimeChanged(value: LocalTime) = updateMeal { it.copy(time = value) }
    fun onMealTypeSelected(value: MealType) = updateMeal { it.copy(meal = value) }
    fun onNudgeChanged(value: Boolean) = updateMeal { it.copy(nudgeWhenEmpty = value) }

    fun onCookEnabledChanged(value: Boolean) = updateCook { it.copy(enabled = value) }
    fun onReadyByChanged(value: LocalTime) = updateCook { it.copy(readyBy = value) }

    fun onPlanEnabledChanged(value: Boolean) = updatePlan { it.copy(enabled = value) }
    fun onPlanDaySelected(value: DayOfWeek) = updatePlan { it.copy(day = value) }
    fun onPlanTimeChanged(value: LocalTime) = updatePlan { it.copy(time = value) }

    /** The system prompt is about to show. */
    fun onPermissionRequested() = notificationAccess.markAsked()

    /** Back from the system prompt or settings. */
    fun onResume() = notificationAccess.refresh()

    fun onOpenSystemSettings() = notificationAccess.openSystemSettings()

    private fun updateMeal(change: (MealReminder) -> MealReminder) {
        viewModelScope.launch {
            repository.setMealReminder(change(current().meal))
        }
    }

    private fun updateCook(change: (CookReminder) -> CookReminder) {
        viewModelScope.launch {
            repository.setCookReminder(change(current().cook))
        }
    }

    private fun updatePlan(change: (PlanReminder) -> PlanReminder) {
        viewModelScope.launch {
            repository.setPlanReminder(change(current().plan))
        }
    }

    private suspend fun current(): ReminderSettings = repository.observe().first().reminders
}
