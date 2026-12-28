package dev.juanrincon.opensimmer.reminders

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.mealplan.FakeMealPlanRepository
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.mealplan.domain.PlannedRecipe
import dev.juanrincon.opensimmer.reminders.domain.NotificationAccess
import dev.juanrincon.opensimmer.reminders.domain.NotificationStatus
import dev.juanrincon.opensimmer.settings.FakeSettingsRepository
import dev.juanrincon.opensimmer.settings.presentation.RemindersViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class RemindersViewModelTest {

    private class FakeAccess : NotificationAccess {
        override val status = MutableStateFlow(NotificationStatus.Allowed)
        var asked = false
        var refreshed = 0
        var openedSettings = false
        override fun refresh() { refreshed++ }
        override fun markAsked() { asked = true }
        override fun openSystemSettings() { openedSettings = true }
    }

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var settings: FakeSettingsRepository
    private lateinit var mealPlan: FakeMealPlanRepository
    private lateinit var access: FakeAccess
    private lateinit var viewModel: RemindersViewModel

    /** Thursday 2026-12-10, noon UTC. */
    private val clock = object : Clock {
        override fun now(): Instant = Instant.parse("2026-12-10T12:00:00Z")
    }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        settings = FakeSettingsRepository()
        mealPlan = FakeMealPlanRepository()
        access = FakeAccess()
        viewModel = RemindersViewModel(settings, mealPlan, access, clock) { TimeZone.UTC }
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `everything starts off`() {
        val reminders = viewModel.state.value.reminders
        assertThat(reminders.meal.enabled).isFalse()
        assertThat(reminders.cook.enabled).isFalse()
        assertThat(reminders.plan.enabled).isFalse()
    }

    @Test
    fun `changes are saved`() = runTest {
        viewModel.onMealEnabledChanged(true)
        viewModel.onMealTimeChanged(LocalTime(17, 15))
        viewModel.onMealTypeSelected(MealType.Lunch)
        viewModel.onNudgeChanged(false)
        viewModel.onCookEnabledChanged(true)
        viewModel.onReadyByChanged(LocalTime(19, 0))
        viewModel.onPlanEnabledChanged(true)
        viewModel.onPlanDaySelected(DayOfWeek.SATURDAY)
        viewModel.onPlanTimeChanged(LocalTime(9, 30))

        val saved = settings.current.value.reminders
        assertThat(saved.meal.enabled).isTrue()
        assertThat(saved.meal.time).isEqualTo(LocalTime(17, 15))
        assertThat(saved.meal.meal).isEqualTo(MealType.Lunch)
        assertThat(saved.meal.nudgeWhenEmpty).isFalse()
        assertThat(saved.cook.enabled).isTrue()
        assertThat(saved.cook.readyBy).isEqualTo(LocalTime(19, 0))
        assertThat(saved.plan.enabled).isTrue()
        assertThat(saved.plan.day).isEqualTo(DayOfWeek.SATURDAY)
        assertThat(saved.plan.time).isEqualTo(LocalTime(9, 30))
        assertThat(viewModel.state.value.reminders).isEqualTo(saved)
    }

    @Test
    fun `blocked shows only when something is on`() {
        access.status.value = NotificationStatus.Blocked
        assertThat(viewModel.state.value.blocked).isFalse()
        viewModel.onPlanEnabledChanged(true)
        assertThat(viewModel.state.value.blocked).isTrue()
    }

    @Test
    fun `cooking caption and preview come from tonight's plan`() {
        mealPlan.cached.value = listOf(
            MealPlanEntry(
                id = 1, groupId = "g", userId = "u", date = LocalDate(2026, 12, 10), endDate = null,
                type = MealType.Dinner, title = "", text = "",
                recipe = PlannedRecipe("r1", "Sheet Pan Chicken", 4.0, "", "40 min"),
                recipeScale = 1.0,
            ),
        )
        val state = viewModel.state.value
        assertThat(state.cookTonight).isNotNull()
        assertThat(state.cookTonight!!.at).isEqualTo(LocalTime(17, 50))
        assertThat(state.preview!!.title).isEqualTo(uiText(StringKey.ReminderDinnerTitle, "Sheet Pan Chicken"))
    }

    @Test
    fun `no plan means sample preview and no caption`() {
        assertThat(viewModel.state.value.preview).isNull()
        assertThat(viewModel.state.value.cookTonight).isNull()
    }

    @Test
    fun `permission plumbing reaches the platform`() {
        viewModel.onPermissionRequested()
        viewModel.onResume()
        viewModel.onOpenSystemSettings()
        assertThat(access.asked).isTrue()
        assertThat(access.refreshed).isEqualTo(1)
        assertThat(access.openedSettings).isTrue()
    }
}
