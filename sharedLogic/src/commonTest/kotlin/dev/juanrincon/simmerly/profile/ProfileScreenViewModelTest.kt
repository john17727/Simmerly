package dev.juanrincon.simmerly.profile

import dev.juanrincon.simmerly.auth.domain.LoginMethod
import dev.juanrincon.simmerly.offline.domain.OfflineFootprint
import dev.juanrincon.simmerly.offline.domain.OfflineUsage
import app.tracktion.core.domain.util.DataError
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import dev.juanrincon.simmerly.auth.FakeAuthRepository
import dev.juanrincon.simmerly.profile.domain.ProfileSnapshot
import dev.juanrincon.simmerly.profile.domain.ProfileStats
import dev.juanrincon.simmerly.profile.presentation.ProfileScreenViewModel
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileIntent
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRow
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileSection
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileSideEffect
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileState
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileStatus
import dev.juanrincon.simmerly.recipes.domain.model.User
import dev.juanrincon.simmerly.recipes.domain.model.UserPermissions
import dev.juanrincon.simmerly.settings.FakeSettingsRepository
import dev.juanrincon.simmerly.shoppinglists.awaitSideEffectSkippingStates
import dev.juanrincon.simmerly.shoppinglists.awaitStateMatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private typealias Ctx =
    OrbitScopedTestContextInternal<ProfileState, ProfileState, ProfileSideEffect, ProfileScreenViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileScreenViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeProfileRepository
    private lateinit var settings: FakeSettingsRepository
    private lateinit var auth: FakeAuthRepository
    private lateinit var viewModel: ProfileScreenViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repo = FakeProfileRepository()
        settings = FakeSettingsRepository()
        auth = FakeAuthRepository()
        viewModel = ProfileScreenViewModel(repo, settings, auth, OfflineUsage { offlineFootprint })
    }

    private var offlineFootprint = OfflineFootprint(0, 0)

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun test(block: suspend Ctx.() -> Unit) = runTest(dispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            block()
            cancelAndIgnoreRemainingItems()
        }
    }

    private fun user(
        admin: Boolean = false,
        permissions: UserPermissions = UserPermissions(),
    ) = User(
        id = "u1", username = "juan", admin = admin, fullName = "Juan Rincon", image = "",
        householdName = "Home", permissions = permissions,
    )

    private fun snapshot(version: String = "v3.31.0", latest: String? = null) = ProfileSnapshot(
        stats = ProfileStats(18, 8, 7, 0),
        serverAddress = "https://mealie.home.lan",
        serverHost = "mealie.home.lan",
        serverVersion = version,
        latestVersion = latest,
        lastSyncedAt = null,
    )

    private fun cached(
        admin: Boolean = false,
        permissions: UserPermissions = UserPermissions(),
        version: String = "v3.31.0",
        latest: String? = null,
    ) {
        repo.emitUser(user(admin, permissions))
        repo.emitSnapshot(snapshot(version, latest))
    }

    // region Status

    @Test
    fun successfulRefreshIsReady() {
        cached()
        test {
            val state = awaitStateMatching { it.status == ProfileStatus.Ready && it.stats != null && it.account != null }
            assertThat(state.account?.name).isEqualTo("Juan Rincon")
            assertThat(state.account?.initials).isEqualTo("JR")
            assertThat(state.stats?.recipes).isEqualTo(18)
        }
    }

    @Test
    fun failedRefreshWithCachedProfileIsOffline() {
        cached()
        repo.refreshError = DataError.NetworkError.NoInternet
        test {
            val state = awaitStateMatching { it.status == ProfileStatus.Offline }
            assertThat(state.isOnline).isFalse()
        }
    }

    @Test
    fun failedRefreshWithNothingCachedIsError() {
        repo.refreshError = DataError.NetworkError.ServerError
        test { awaitStateMatching { it.status == ProfileStatus.Error } }
    }

    @Test
    fun retryAfterErrorRecovers() {
        repo.refreshError = DataError.NetworkError.ServerError
        test {
            awaitStateMatching { it.status == ProfileStatus.Error }
            repo.refreshError = null
            cached()
            viewModel.onEvent(ProfileIntent.OnRefresh)
            awaitStateMatching { it.status == ProfileStatus.Ready }
        }
    }

    // endregion

    // region Sections and permissions

    @Test
    fun usersWithoutPermissionsDoNotSeeGatedRows() {
        cached()
        test {
            val state = awaitStateMatching { it.status == ProfileStatus.Ready }
            val rows = state.sections.flatMap { it.rows }
            assertThat(rows).doesNotContain(ProfileRow.Webhooks)
            assertThat(rows).doesNotContain(ProfileRow.Notifiers)
            assertThat(rows).doesNotContain(ProfileRow.ManageData)
            assertThat(rows).doesNotContain(ProfileRow.DataMigrations)
            // Members, and Household and Group settings (read-only), are visible to everyone.
            assertThat(rows).contains(ProfileRow.Members)
            assertThat(rows).contains(ProfileRow.HouseholdSettings)
            assertThat(rows).contains(ProfileRow.GroupSettings)
        }
    }

    @Test
    fun groupSectionShowsOnlyGroupSettingsWithoutPermissions() {
        cached()
        test {
            val state = awaitStateMatching { it.status == ProfileStatus.Ready }
            val group = state.sections.single { it.section == ProfileSection.Group }
            assertThat(group.rows).isEqualTo(listOf(ProfileRow.GroupSettings))
        }
    }

    @Test
    fun permissionsRevealTheirRows() {
        cached(permissions = UserPermissions(canManage = true, canManageHousehold = true, canOrganize = true))
        test {
            val state = awaitStateMatching { it.status == ProfileStatus.Ready && it.permissions.canManage }
            val rows = state.sections.flatMap { it.rows }
            assertThat(rows).contains(ProfileRow.HouseholdSettings)
            assertThat(rows).contains(ProfileRow.Webhooks)
            assertThat(rows).contains(ProfileRow.Notifiers)
            assertThat(rows).contains(ProfileRow.GroupSettings)
            assertThat(rows).contains(ProfileRow.DataMigrations)
            assertThat(rows).contains(ProfileRow.ManageData)
        }
    }

    @Test
    fun errorStateHidesHouseholdAndGroup() {
        // A user is cached but there is no stats snapshot, so this is an error, not offline.
        repo.emitUser(user(permissions = UserPermissions(canManage = true, canManageHousehold = true)))
        repo.refreshError = DataError.NetworkError.ServerError
        test {
            val state = awaitStateMatching { it.status == ProfileStatus.Error }
            val sections = state.sections.map { it.section }
            assertThat(sections).doesNotContain(ProfileSection.Household)
            assertThat(sections).doesNotContain(ProfileSection.Group)
            assertThat(sections).contains(ProfileSection.Device)
        }
    }

    @Test
    fun headerButtonRowsAreNotListedInSections() {
        cached()
        test {
            val rows = awaitStateMatching { it.status == ProfileStatus.Ready }.sections.flatMap { it.rows }
            assertThat(rows).doesNotContain(ProfileRow.EditProfile)
            assertThat(rows).doesNotContain(ProfileRow.Invite)
        }
    }

    // endregion

    // region Update available

    @Test
    fun adminSeesUpdateUntilDismissed() {
        cached(admin = true, latest = "v3.32.0")
        test {
            awaitStateMatching { it.showUpdate }
            viewModel.onEvent(ProfileIntent.OnUpdateDismissed)
            val state = awaitStateMatching { !it.showUpdate }
            assertThat(state.settings.dismissedUpdateVersion).isEqualTo("v3.32.0")
        }
    }

    @Test
    fun nonAdminNeverSeesUpdate() {
        cached(admin = false, latest = "v3.32.0")
        test {
            val state = awaitStateMatching { it.status == ProfileStatus.Ready && it.server != null }
            assertThat(state.showUpdate).isFalse()
        }
    }

    @Test
    fun upToDateServerShowsNoUpdate() {
        cached(admin = true, version = "3.31.0", latest = "v3.31.0")
        test {
            val state = awaitStateMatching { it.status == ProfileStatus.Ready && it.server != null }
            assertThat(state.showUpdate).isFalse()
        }
    }

    // endregion

    // region Intents

    @Test
    fun togglingASettingPersistsIt() {
        cached()
        test {
            awaitStateMatching { it.status == ProfileStatus.Ready }
            viewModel.onEvent(ProfileIntent.OnSettingToggled(ProfileRow.KeepScreenOn, false))
            viewModel.onEvent(ProfileIntent.OnSettingToggled(ProfileRow.CheckedToBottom, false))
            val state = awaitStateMatching { !it.settings.keepScreenOn && !it.settings.checkedToBottom }
            assertThat(state.settings.haptics).isTrue()
            assertThat(settings.current.value.keepScreenOn).isFalse()
        }
    }

    @Test
    fun linkRowEmitsOpenRow() {
        cached()
        test {
            viewModel.onEvent(ProfileIntent.OnRowClicked(ProfileRow.Appearance))
            assertThat(awaitSideEffectSkippingStates()).isEqualTo(ProfileSideEffect.OpenRow(ProfileRow.Appearance))
        }
    }

    @Test
    fun webRowEmitsOpenWeb() {
        cached()
        test {
            viewModel.onEvent(ProfileIntent.OnRowClicked(ProfileRow.Webhooks))
            assertThat(awaitSideEffectSkippingStates()).isEqualTo(ProfileSideEffect.OpenWeb("/household/webhooks"))
        }
    }

    @Test
    fun signOutAsksForConfirmationThenLogsOut() {
        cached()
        test {
            awaitStateMatching { it.status == ProfileStatus.Ready }
            viewModel.onEvent(ProfileIntent.OnRowClicked(ProfileRow.SignOut))
            awaitStateMatching { it.confirmSignOut }
            assertThat(auth.logoutCallCount).isEqualTo(0)

            viewModel.onEvent(ProfileIntent.OnSignOutDismissed)
            awaitStateMatching { !it.confirmSignOut }
            assertThat(auth.logoutCallCount).isEqualTo(0)

            viewModel.onEvent(ProfileIntent.OnRowClicked(ProfileRow.SignOut))
            awaitStateMatching { it.confirmSignOut }
            viewModel.onEvent(ProfileIntent.OnSignOutConfirmed)
            // The dialog stays, busy, until the session ends and navigation leaves the profile.
            awaitStateMatching { it.signOut?.busy == true }
            assertThat(auth.logoutCallCount).isEqualTo(1)
        }
    }

    @Test
    fun signOutDialogSaysWhatLeavesThisDevice() {
        cached()
        offlineFootprint = OfflineFootprint(count = 18, bytes = 42_000_000)
        auth.method = LoginMethod.ApiToken
        test {
            awaitStateMatching { it.status == ProfileStatus.Ready }
            viewModel.onEvent(ProfileIntent.OnRowClicked(ProfileRow.SignOut))
            val dialog = awaitStateMatching { it.signOut != null }.signOut!!

            assertThat(dialog.offlineCount).isEqualTo(18)
            assertThat(dialog.offlineBytes).isEqualTo(42_000_000L)
            assertThat(dialog.apiToken).isEqualTo(true)
            assertThat(dialog.offline).isEqualTo(false)
            assertThat(dialog.busy).isEqualTo(false)
        }
    }

    @Test
    fun aBusySignOutCannotBeDismissed() {
        cached()
        auth.shouldDelayLogout = true
        test {
            awaitStateMatching { it.status == ProfileStatus.Ready }
            viewModel.onEvent(ProfileIntent.OnRowClicked(ProfileRow.SignOut))
            awaitStateMatching { it.confirmSignOut }
            viewModel.onEvent(ProfileIntent.OnSignOutConfirmed)
            awaitStateMatching { it.signOut?.busy == true }

            viewModel.onEvent(ProfileIntent.OnSignOutDismissed)
            viewModel.onEvent(ProfileIntent.OnSignOutConfirmed)
            auth.releaseLogout()

            assertThat(viewModel.container.stateFlow.value.signOut?.busy).isEqualTo(true)
            assertThat(auth.logoutCallCount).isEqualTo(1)
        }
    }

    // endregion
}
