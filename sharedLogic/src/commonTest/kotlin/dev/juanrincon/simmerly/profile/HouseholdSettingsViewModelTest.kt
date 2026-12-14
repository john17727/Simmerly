package dev.juanrincon.simmerly.profile

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.simmerly.profile.domain.HouseholdDetails
import dev.juanrincon.simmerly.profile.domain.HouseholdPreferences
import dev.juanrincon.simmerly.profile.domain.HouseholdRepository
import dev.juanrincon.simmerly.profile.presentation.HouseholdSettingsViewModel
import dev.juanrincon.simmerly.profile.presentation.orbit.HouseholdChange
import dev.juanrincon.simmerly.profile.presentation.orbit.HouseholdSettingsIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.HouseholdSettingsState
import dev.juanrincon.simmerly.profile.presentation.orbit.HouseholdSwitch
import dev.juanrincon.simmerly.recipes.domain.model.User
import dev.juanrincon.simmerly.recipes.domain.model.UserPermissions
import dev.juanrincon.simmerly.shoppinglists.awaitStateMatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.DayOfWeek
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private typealias HouseholdCtx =
    OrbitScopedTestContextInternal<HouseholdSettingsState, HouseholdSettingsState, Nothing, HouseholdSettingsViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class HouseholdSettingsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var household: FakeHouseholdRepository
    private lateinit var profile: FakeProfileRepository
    private lateinit var viewModel: HouseholdSettingsViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        household = FakeHouseholdRepository()
        profile = FakeProfileRepository()
        viewModel = HouseholdSettingsViewModel(household, profile)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun user(manage: Boolean = true, admin: Boolean = false) = User(
        id = "u1", username = "juan", admin = admin, fullName = "Juan", image = "",
        permissions = UserPermissions(canManageHousehold = manage),
    )

    private fun test(block: suspend HouseholdCtx.() -> Unit) = runTest(dispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            viewModel.onEvent(HouseholdSettingsIntent.Opened)
            block()
            cancelAndIgnoreRemainingItems()
        }
    }

    private suspend fun HouseholdCtx.loaded() = awaitStateMatching { it.loaded }

    @Test
    fun managersCanEditAndMembersOnlyView() {
        profile.emitUser(user(manage = false))
        test {
            val state = loaded()
            assertThat(state.canEdit).isFalse()
            viewModel.onEvent(HouseholdSettingsIntent.Toggled(HouseholdSwitch.ShowNutrition, true))
            assertThat(household.saves).isEqualTo(0)
            profile.emitUser(user(manage = true))
            assertThat(awaitStateMatching { it.canManage }.canEdit).isTrue()
        }
    }

    @Test
    fun aToggleSavesAndShowsAtOnce() {
        profile.emitUser(user())
        test {
            loaded()
            viewModel.onEvent(HouseholdSettingsIntent.Toggled(HouseholdSwitch.ShowNutrition, true))
            val state = awaitStateMatching { it.preferences.recipeShowNutrition }
            assertThat(state.failedChange).isNull()
            assertThat(household.saves).isEqualTo(1)
        }
    }

    @Test
    fun aRefusedToggleGoesBackAndCanBeRetried() {
        profile.emitUser(user())
        household.saveError = DataError.NetworkError.ServerError
        test {
            loaded()
            viewModel.onEvent(HouseholdSettingsIntent.Toggled(HouseholdSwitch.PrivateHousehold, true))
            val failed = awaitStateMatching { it.failedChange != null }
            assertThat(failed.preferences.privateHousehold).isFalse()
            assertThat(failed.failedChange).isEqualTo(HouseholdChange.Toggle(HouseholdSwitch.PrivateHousehold, true))

            household.saveError = null
            viewModel.onEvent(HouseholdSettingsIntent.RetryClicked)
            val saved = awaitStateMatching { it.preferences.privateHousehold }
            assertThat(saved.failedChange).isNull()
        }
    }

    @Test
    fun privateHouseholdLocksThePublicDefaultOff() {
        profile.emitUser(user())
        household.emit(preferences = HouseholdPreferences(privateHousehold = true, recipePublic = true))
        test {
            val state = loaded()
            assertThat(state.isOn(HouseholdSwitch.RecipePublic)).isFalse()
            viewModel.onEvent(HouseholdSettingsIntent.Toggled(HouseholdSwitch.RecipePublic, false))
            assertThat(household.saves).isEqualTo(0)
        }
    }

    @Test
    fun pickingAWeekStartSavesItAndClosesThePicker() {
        profile.emitUser(user())
        test {
            loaded()
            viewModel.onEvent(HouseholdSettingsIntent.WeekPickerOpened)
            awaitStateMatching { it.weekPickerOpen }
            viewModel.onEvent(HouseholdSettingsIntent.WeekStartPicked(DayOfWeek.MONDAY))
            val state = awaitStateMatching { it.preferences.firstDayOfWeek == DayOfWeek.MONDAY }
            assertThat(state.weekPickerOpen).isFalse()
        }
    }

    @Test
    fun offlineLocksEditing() {
        profile.emitUser(user())
        household.refreshError = DataError.NetworkError.NoInternet
        test {
            val state = awaitStateMatching { it.loaded && it.isOffline }
            assertThat(state.canEdit).isFalse()
            viewModel.onEvent(HouseholdSettingsIntent.WeekPickerOpened)
            assertThat(household.saves).isEqualTo(0)
        }
    }

    @Test
    fun onlyAdminsRenameAndAFailureKeepsTheDialogOpen() {
        profile.emitUser(user(admin = true))
        household.renameError = DataError.NetworkError.ServerError
        test {
            loaded()
            viewModel.onEvent(HouseholdSettingsIntent.RenameClicked)
            awaitStateMatching { it.renameDialog != null }
            viewModel.onEvent(HouseholdSettingsIntent.RenameChanged("Casa"))
            viewModel.onEvent(HouseholdSettingsIntent.RenameConfirmed)
            assertThat(awaitStateMatching { it.renameDialog?.failed == true }.name).isEqualTo("Home")

            household.renameError = null
            viewModel.onEvent(HouseholdSettingsIntent.RenameConfirmed)
            // The new name arrives from the repository; the dialog closes once the save returns.
            awaitStateMatching { it.renameDialog == null && it.name == "Casa" }
        }
    }

    @Test
    fun membersCannotOpenRename() {
        profile.emitUser(user(admin = false))
        test {
            loaded()
            viewModel.onEvent(HouseholdSettingsIntent.RenameClicked)
            assertThat(viewModel.stateFlow.value.renameDialog).isNull()
        }
    }
}

class FakeHouseholdRepository : HouseholdRepository {
    private val flow = MutableStateFlow<HouseholdDetails?>(details(HouseholdPreferences(privateHousehold = false)))

    var refreshError: DataError.NetworkError<Unit>? = null
    var saveError: DataError.NetworkError<Unit>? = null
    var renameError: DataError.NetworkError<Unit>? = null
    var saves = 0
        private set

    fun emit(preferences: HouseholdPreferences) {
        flow.value = details(preferences)
    }

    override fun observe(): Flow<HouseholdDetails?> = flow

    override suspend fun refresh(): Either<DataError.NetworkError<Unit>, Unit> =
        refreshError?.left() ?: Unit.right()

    override suspend fun updatePreferences(
        change: (HouseholdPreferences) -> HouseholdPreferences,
    ): Either<DataError.NetworkError<Unit>, Unit> {
        saves++
        val saved = flow.value ?: return DataError.NetworkError.Unknown.left()
        flow.value = saved.copy(preferences = change(saved.preferences))
        return saveError?.let {
            flow.value = saved
            it.left()
        } ?: Unit.right()
    }

    override suspend fun rename(name: String): Either<DataError.NetworkError<Unit>, Unit> =
        renameError?.left() ?: run {
            flow.value = flow.value?.copy(name = name)
            Unit.right()
        }

    private fun details(preferences: HouseholdPreferences) = HouseholdDetails(
        id = "h1", name = "Home", groupName = "Rincon family", memberCount = 3,
        preferences = preferences, lastSyncedAt = null,
    )
}
