package dev.juanrincon.simmerly.reminders.domain

import dev.juanrincon.simmerly.auth.domain.SessionDataStore
import dev.juanrincon.simmerly.auth.domain.isSignedIn
import dev.juanrincon.simmerly.auth.domain.observeSignedIn
import dev.juanrincon.simmerly.mealplan.domain.MealPlanEntry
import dev.juanrincon.simmerly.mealplan.domain.MealPlanRepository
import dev.juanrincon.simmerly.settings.domain.ReminderSettings
import dev.juanrincon.simmerly.settings.domain.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Clock

/**
 * Keeps the device alarms in step with the Reminders settings and the meal plan saved on this
 * device, and words each notification when its alarm goes off. Nothing is scheduled while signed
 * out.
 */
class Reminders(
    private val settings: SettingsRepository,
    private val mealPlan: MealPlanRepository,
    private val session: SessionDataStore,
    private val alarms: ReminderAlarms,
    private val clock: Clock = Clock.System,
    private val zone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) {

    /**
     * Re-plans whenever the settings, the cached plan or the sign-in change, for as long as
     * [scope] lives. A plan edit moves tonight's cooking nudge with it.
     */
    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) {
        val today = today()
        combine(
            settings.observe().map { it.reminders }.distinctUntilChanged(),
            mealPlan.observeCached(today, ReminderPlanner.horizon(today).endInclusive),
            session.observeSignedIn(),
        ) { reminders, entries, signedIn -> Triple(reminders, entries, signedIn) }
            .debounce(DEBOUNCE)
            .onEach { [reminders, entries, signedIn] -> apply(reminders, entries, signedIn) }
            .launchIn(scope)
    }

    /** Re-plans once from what's saved now; used after an alarm fires, a reboot or a sync. */
    suspend fun reschedule() {
        val today = today()
        apply(
            reminders = settings.observe().first().reminders,
            entries = cachedEntries(today),
            signedIn = session.isSignedIn(),
        )
    }

    /** The notification [kind] shows now, or null when it shouldn't show (e.g. a quiet empty day). */
    suspend fun content(kind: ReminderKind, formatTime: (LocalTime) -> String = ::formatClock): ReminderContent? {
        if (!session.isSignedIn()) return null
        val reminders = settings.observe().first().reminders
        val now = clock.now()
        val today = now.toLocalDateTime(zone()).date
        val entries = cachedEntries(today)
        return when (kind) {
            ReminderKind.Meal -> reminders.meal.takeIf { it.enabled }
                ?.let { ReminderPlanner.mealContent(today, it, entries) }

            ReminderKind.Cook -> reminders.cook.takeIf { it.enabled }
                ?.let { ReminderPlanner.cookFor(today, zone(), it.readyBy, entries) }
                ?.let { ReminderPlanner.cookContent(it, formatTime(reminders.cook.readyBy)) }

            ReminderKind.Plan -> reminders.plan.takeIf { it.enabled }?.let {
                ReminderPlanner.planContent(today, mealPlan.observeFirstDayOfWeek().first(), entries)
            }
        }
    }

    /** Re-downloads the coming days of the plan; the background sync calls this. */
    suspend fun refreshPlan(): Boolean {
        if (!session.isSignedIn()) return true
        val today = today()
        return mealPlan.refresh(today, ReminderPlanner.horizon(today).endInclusive).isRight()
    }

    private suspend fun cachedEntries(today: LocalDate): List<MealPlanEntry> =
        mealPlan.observeCached(today, ReminderPlanner.horizon(today).endInclusive).first()

    private suspend fun apply(reminders: ReminderSettings, entries: List<MealPlanEntry>, signedIn: Boolean) {
        if (alarms.wordsAhead) {
            val worded = if (signedIn) {
                ReminderPlanner.upcoming(
                    now = clock.now(),
                    zone = zone(),
                    reminders = reminders,
                    entries = entries,
                    firstDay = if (reminders.plan.enabled) mealPlan.observeFirstDayOfWeek().first() else DayOfWeek.MONDAY,
                    formatTime = alarms::formatTime,
                )
            } else emptyList()
            alarms.applyWorded(worded, syncDaily = signedIn && reminders.anyEnabled)
            return
        }
        if (!signedIn) {
            alarms.apply(ReminderSchedule(), syncDaily = false)
            return
        }
        val schedule = ReminderPlanner.schedule(
            now = clock.now(),
            zone = zone(),
            meal = reminders.meal,
            cook = reminders.cook,
            plan = reminders.plan,
            entries = entries,
        )
        alarms.apply(schedule, syncDaily = reminders.anyEnabled)
    }

    private fun today(): LocalDate = clock.now().toLocalDateTime(zone()).date

    private companion object {
        val DEBOUNCE = 500.milliseconds
    }
}

/** "6:30 PM". Platforms pass their own, locale-aware formatter where they have one. */
fun formatClock(time: LocalTime): String {
    val hour12 = if (time.hour % 12 == 0) 12 else time.hour % 12
    val suffix = if (time.hour < 12) "AM" else "PM"
    return "$hour12:${time.minute.toString().padStart(2, '0')} $suffix"
}
