package dev.juanrincon.opensimmer.profile

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.profile.domain.EmailOutcome
import dev.juanrincon.opensimmer.profile.domain.Household
import dev.juanrincon.opensimmer.profile.domain.HouseholdMember
import dev.juanrincon.opensimmer.profile.domain.HouseholdMembers
import dev.juanrincon.opensimmer.profile.domain.Invite
import dev.juanrincon.opensimmer.profile.domain.InviteRepository
import dev.juanrincon.opensimmer.profile.domain.InviteSetup
import dev.juanrincon.opensimmer.profile.domain.MembersRepository
import dev.juanrincon.opensimmer.profile.presentation.MembersViewModel
import dev.juanrincon.opensimmer.profile.presentation.orbit.MemberPermission
import dev.juanrincon.opensimmer.profile.presentation.orbit.MembersIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.MembersMessage
import dev.juanrincon.opensimmer.profile.presentation.orbit.MembersState
import dev.juanrincon.opensimmer.profile.presentation.orbit.PermissionChange
import dev.juanrincon.opensimmer.recipes.domain.model.User
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private typealias MembersCtx =
    OrbitScopedTestContextInternal<MembersState, MembersState, Nothing, MembersViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class MembersViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var members: FakeMembersRepository
    private lateinit var profile: FakeProfileRepository
    private lateinit var invites: MembersFakeInvites
    private lateinit var viewModel: MembersViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        members = FakeMembersRepository()
        profile = FakeProfileRepository()
        invites = MembersFakeInvites()
        viewModel = MembersViewModel(members, profile, invites)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun me(manageGroup: Boolean = true, admin: Boolean = false, invite: Boolean = false) = User(
        id = "me", username = "juan", admin = admin, fullName = "Juan Rincon", image = "",
        householdName = "Home",
        permissions = UserPermissions(canManage = manageGroup, canInvite = invite),
    )

    private fun test(block: suspend MembersCtx.() -> Unit) = runTest(dispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            viewModel.onEvent(MembersIntent.Opened)
            block()
            cancelAndIgnoreRemainingItems()
        }
    }

    private suspend fun MembersCtx.loaded() = awaitStateMatching { it.loaded && it.members.isNotEmpty() }

    @Test
    fun withoutManageGroupOnlyNamesLoadAndNobodyOpens() {
        profile.emitUser(me(manageGroup = false))
        test {
            val state = awaitStateMatching { it.members.isNotEmpty() && it.members.none { m -> m.detailed } }
            assertThat(members.detailedRefreshes).containsExactly(false)
            assertThat(state.members.all { !it.detailed }).isTrue()
            assertThat(state.canEditPermissions).isFalse()
            viewModel.onEvent(MembersIntent.MemberClicked("maria"))
            assertThat(viewModel.container.stateFlow.value.openMemberId).isNull()
        }
    }

    @Test
    fun managersOpenAMemberAndChangeAPermission() {
        profile.emitUser(me())
        test {
            loaded()
            assertThat(members.detailedRefreshes).containsExactly(true)
            viewModel.onEvent(MembersIntent.MemberClicked("maria"))
            viewModel.onEvent(MembersIntent.PermissionToggled(MemberPermission.Invite, true))
            val state = awaitStateMatching { it.member("maria")?.permissions?.canInvite == true }
            assertThat(state.failedPermission).isNull()
            assertThat(members.saved).isEqualTo(1)
        }
    }

    @Test
    fun yourOwnPermissionsCannotChange() {
        profile.emitUser(me())
        test {
            loaded()
            viewModel.onEvent(MembersIntent.MemberClicked("me"))
            viewModel.onEvent(MembersIntent.PermissionToggled(MemberPermission.ManageGroup, false))
            assertThat(members.saved).isEqualTo(0)
        }
    }

    @Test
    fun aRefusedPermissionGoesBackAndCanBeRetried() {
        profile.emitUser(me())
        members.permissionError = DataError.NetworkError.ServerError
        test {
            loaded()
            viewModel.onEvent(MembersIntent.MemberClicked("maria"))
            viewModel.onEvent(MembersIntent.PermissionToggled(MemberPermission.Organize, true))
            val failed = awaitStateMatching { it.failedPermission != null }
            assertThat(failed.failedPermission).isEqualTo(PermissionChange("maria", MemberPermission.Organize, true))
            assertThat(failed.member("maria")?.permissions?.canOrganize).isEqualTo(false)

            members.permissionError = null
            viewModel.onEvent(MembersIntent.RetryPermission)
            val saved = awaitStateMatching { it.member("maria")?.permissions?.canOrganize == true }
            assertThat(saved.failedPermission).isNull()
        }
    }

    @Test
    fun offlineShowsSavedMembersAndLocksEdits() {
        profile.emitUser(me())
        members.refreshError = DataError.NetworkError.NoInternet
        test {
            val state = awaitStateMatching { it.isOffline && it.members.isNotEmpty() }
            assertThat(state.canEditPermissions).isFalse()
        }
    }

    @Test
    fun onlyAdminsMoveSomeoneAndTheCurrentHouseholdCannotBePicked() {
        profile.emitUser(me(admin = true))
        test {
            loaded()
            viewModel.onEvent(MembersIntent.MemberClicked("maria"))
            viewModel.onEvent(MembersIntent.MoveClicked)
            awaitStateMatching { it.move?.loading == false }
            viewModel.onEvent(MembersIntent.DestinationPicked("h1"))
            assertThat(viewModel.container.stateFlow.value.move?.destinationId).isNull()
            viewModel.onEvent(MembersIntent.DestinationPicked("h2"))
            viewModel.onEvent(MembersIntent.MoveConfirmed)
            val moved = awaitStateMatching { it.message != null && it.members.size == 2 }
            assertThat(moved.message).isEqualTo(MembersMessage.Moved("Maria Lopez", "Cabin"))
            assertThat(moved.move).isNull()
            assertThat(moved.openMemberId).isNull()
            assertThat(moved.members.map { it.id }).containsExactly("me", "sam")
        }
    }

    @Test
    fun aFailedMoveKeepsTheDialogForAnotherTry() {
        profile.emitUser(me(admin = true))
        members.moveError = DataError.NetworkError.ServerError
        test {
            loaded()
            viewModel.onEvent(MembersIntent.MemberClicked("maria"))
            viewModel.onEvent(MembersIntent.MoveClicked)
            awaitStateMatching { it.move?.loading == false }
            viewModel.onEvent(MembersIntent.DestinationPicked("h2"))
            viewModel.onEvent(MembersIntent.MoveConfirmed)
            val failed = awaitStateMatching { it.move?.failed == true }
            assertThat(failed.move?.moving).isEqualTo(false)
            assertThat(failed.members.map { it.id }).containsExactly("me", "maria", "sam")
        }
    }

    @Test
    fun managersWhoAreNotAdminsCannotMoveOrDelete() {
        profile.emitUser(me(admin = false))
        test {
            loaded()
            viewModel.onEvent(MembersIntent.MemberClicked("maria"))
            viewModel.onEvent(MembersIntent.MoveClicked)
            viewModel.onEvent(MembersIntent.DeleteClicked)
            val state = viewModel.container.stateFlow.value
            assertThat(state.move).isNull()
            assertThat(state.delete).isNull()
        }
    }

    @Test
    fun deletingNeedsTheUsernameTypedOrTheEmailWithoutOne() {
        profile.emitUser(me(admin = true))
        test {
            loaded()
            viewModel.onEvent(MembersIntent.MemberClicked("sam"))
            viewModel.onEvent(MembersIntent.DeleteClicked)
            viewModel.onEvent(MembersIntent.DeleteTyped("sam"))
            viewModel.onEvent(MembersIntent.DeleteConfirmed)
            assertThat(members.deleted).isEqualTo(emptyList())

            viewModel.onEvent(MembersIntent.DeleteTyped("sam@m.test "))
            viewModel.onEvent(MembersIntent.DeleteConfirmed)
            val deleted = awaitStateMatching { it.message != null && it.members.size == 2 }
            assertThat(deleted.message).isEqualTo(MembersMessage.Deleted("Sam"))
            assertThat(members.deleted).containsExactly("sam")
            assertThat(deleted.delete).isNull()
        }
    }

    @Test
    fun aFailedDeleteKeepsTheDialog() {
        profile.emitUser(me(admin = true))
        members.deleteError = DataError.NetworkError.ServerError
        test {
            loaded()
            viewModel.onEvent(MembersIntent.MemberClicked("maria"))
            viewModel.onEvent(MembersIntent.DeleteClicked)
            viewModel.onEvent(MembersIntent.DeleteTyped("maria"))
            viewModel.onEvent(MembersIntent.DeleteConfirmed)
            val failed = awaitStateMatching { it.delete?.failed == true }
            assertThat(failed.delete?.deleting).isEqualTo(false)
            assertThat(failed.member("maria")).isNotNull()
        }
    }

    @Test
    fun invitersSeeOpenInvites() {
        profile.emitUser(me(invite = true))
        invites.setup = InviteSetup(
            ownHouseholdName = "Home",
            households = emptyList(),
            openInvites = listOf(Invite("t1", 3, "h1", "https://m.test/register?token=t1")),
            isAdmin = false,
            canEmail = false,
        )
        test {
            val state = awaitStateMatching { it.openInvites.isNotEmpty() }
            assertThat(state.latestOpenInvite?.usesLeft).isEqualTo(3)
        }
    }
}

private fun member(
    id: String,
    name: String,
    username: String = id,
    email: String = "$id@m.test",
    admin: Boolean = false,
    permissions: UserPermissions = UserPermissions(),
    detailed: Boolean = true,
) = HouseholdMember(id, name, username, email, admin, permissions, detailed)

private class FakeMembersRepository : MembersRepository {
    private val detailed = listOf(
        member("me", "Juan Rincon", admin = true, permissions = UserPermissions(canManage = true)),
        member("maria", "Maria Lopez"),
        member("sam", "Sam", username = ""),
    )
    private val list = MutableStateFlow(detailed)

    var refreshError: DataError.NetworkError<Unit>? = null
    var permissionError: DataError.NetworkError<Unit>? = null
    var moveError: DataError.NetworkError<Unit>? = null
    var deleteError: DataError.NetworkError<Unit>? = null

    val detailedRefreshes = mutableListOf<Boolean>()
    var saved = 0
    val deleted = mutableListOf<String>()

    override fun observe(): Flow<HouseholdMembers> = list.map { HouseholdMembers(it, null) }

    override suspend fun refresh(detailed: Boolean): Either<DataError.NetworkError<Unit>, Unit> {
        refreshError?.let { return it.left() }
        detailedRefreshes += detailed
        if (!detailed) {
            list.value = list.value.map {
                it.copy(username = "", email = "", admin = false, permissions = UserPermissions(), detailed = false)
            }
        }
        return Unit.right()
    }

    override suspend fun setPermissions(
        memberId: String,
        permissions: UserPermissions,
    ): Either<DataError.NetworkError<Unit>, Unit> {
        val before = list.value
        list.value = before.map { if (it.id == memberId) it.copy(permissions = permissions) else it }
        permissionError?.let {
            list.value = before
            return it.left()
        }
        saved++
        return Unit.right()
    }

    override suspend fun households(): Either<DataError.NetworkError<Unit>, List<Household>> =
        listOf(Household("h1", "Home"), Household("h2", "Cabin")).right()

    override suspend fun move(memberId: String, household: Household): Either<DataError.NetworkError<Unit>, Unit> {
        moveError?.let { return it.left() }
        list.value = list.value.filterNot { it.id == memberId }
        return Unit.right()
    }

    override suspend fun delete(memberId: String): Either<DataError.NetworkError<Unit>, Unit> {
        deleteError?.let { return it.left() }
        deleted += memberId
        list.value = list.value.filterNot { it.id == memberId }
        return Unit.right()
    }
}

private class MembersFakeInvites : InviteRepository {
    var setup: InviteSetup? = null

    override suspend fun load(): Either<DataError.NetworkError<Unit>, InviteSetup> =
        setup?.right() ?: DataError.NetworkError.ServerError.left()

    override suspend fun create(uses: Int, householdId: String?): Either<DataError.NetworkError<Unit>, Invite> =
        DataError.NetworkError.ServerError.left()

    override suspend fun sendEmail(email: String, token: String): Either<DataError.NetworkError<Unit>, EmailOutcome> =
        DataError.NetworkError.ServerError.left()
}
