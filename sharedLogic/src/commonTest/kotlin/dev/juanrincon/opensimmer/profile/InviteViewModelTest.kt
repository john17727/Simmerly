package dev.juanrincon.opensimmer.profile

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.profile.domain.EmailOutcome
import dev.juanrincon.opensimmer.profile.domain.Household
import dev.juanrincon.opensimmer.profile.domain.Invite
import dev.juanrincon.opensimmer.profile.domain.InviteRepository
import dev.juanrincon.opensimmer.profile.domain.InviteSetup
import dev.juanrincon.opensimmer.profile.presentation.InviteViewModel
import dev.juanrincon.opensimmer.profile.presentation.orbit.EmailStatus
import dev.juanrincon.opensimmer.profile.presentation.orbit.InviteIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.InviteState
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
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

private typealias InviteCtx = OrbitScopedTestContextInternal<InviteState, InviteState, Nothing, InviteViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class InviteViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeInviteRepository
    private lateinit var viewModel: InviteViewModel

    private val home = Household("h1", "Home")
    private val cabin = Household("h2", "Cabin")
    private val open = Invite("old", usesLeft = 2, householdId = "h1", link = "https://m.test/register?token=old")

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repo = FakeInviteRepository()
        viewModel = InviteViewModel(repo)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun test(block: suspend InviteCtx.() -> Unit) = runTest(dispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            viewModel.onEvent(InviteIntent.Opened)
            block()
            cancelAndIgnoreRemainingItems()
        }
    }

    private suspend fun InviteCtx.loaded() = awaitStateMatching { !it.loading }

    @Test
    fun opensWithTheHouseholdAndOpenInvites() {
        repo.setup = setup(openInvites = listOf(open))
        test {
            val state = loaded()
            assertThat(state.selectedHouseholdName).isEqualTo("Home")
            assertThat(state.latestOpenInvite).isEqualTo(open)
            assertThat(state.uses).isEqualTo(1)
            assertThat(state.canPickHousehold).isFalse()
            assertThat(state.canEmail).isFalse()
        }
    }

    @Test
    fun onlyAdminsWithSeveralHouseholdsCanPickOne() {
        repo.setup = setup(isAdmin = true)
        test {
            assertThat(loaded().canPickHousehold).isTrue()
            viewModel.onEvent(InviteIntent.HouseholdSelected("h2"))
            assertThat(awaitStateMatching { it.selectedHouseholdId == "h2" }.selectedHouseholdName).isEqualTo("Cabin")
        }
    }

    @Test
    fun membersCannotPickAnotherHousehold() {
        repo.setup = setup(isAdmin = false)
        test {
            loaded()
            viewModel.onEvent(InviteIntent.HouseholdSelected("h2"))
            viewModel.onEvent(InviteIntent.CreateClicked)
            awaitStateMatching { it.invite != null }
            assertThat(repo.created).isEqualTo(1 to null)
        }
    }

    @Test
    fun usesStayBetweenOneAndTwenty() {
        repo.setup = setup()
        test {
            loaded()
            viewModel.onEvent(InviteIntent.DecreaseUses)
            repeat(25) { viewModel.onEvent(InviteIntent.IncreaseUses) }
            val state = awaitStateMatching { it.uses == InviteState.MAX_USES }
            assertThat(state.canIncreaseUses).isFalse()
            assertThat(viewModel.container.stateFlow.value.uses).isEqualTo(20)
        }
    }

    @Test
    fun creatingSendsUsesAndHouseholdAndShowsTheLink() {
        repo.setup = setup(isAdmin = true)
        test {
            loaded()
            viewModel.onEvent(InviteIntent.IncreaseUses)
            viewModel.onEvent(InviteIntent.IncreaseUses)
            viewModel.onEvent(InviteIntent.HouseholdSelected("h2"))
            viewModel.onEvent(InviteIntent.CreateClicked)
            val state = awaitStateMatching { it.invite != null }
            assertThat(repo.created).isEqualTo(3 to "h2")
            assertThat(state.inviteIsExisting).isFalse()
            assertThat(state.inviteHouseholdName).isEqualTo("Cabin")
            assertThat(state.invite?.link).isEqualTo("https://m.test/register?token=new")
        }
    }

    @Test
    fun failedCreateStaysOnSetupWithAnError() {
        repo.setup = setup()
        repo.createError = DataError.NetworkError.NoInternet
        test {
            loaded()
            viewModel.onEvent(InviteIntent.CreateClicked)
            val state = awaitStateMatching { it.createFailed }
            assertThat(state.invite).isNull()
            assertThat(state.creating).isFalse()
        }
    }

    @Test
    fun anOpenInviteCanBeSharedAgain() {
        repo.setup = setup(openInvites = listOf(open))
        test {
            loaded()
            viewModel.onEvent(InviteIntent.OpenExistingClicked)
            val state = awaitStateMatching { it.invite != null }
            assertThat(state.invite).isEqualTo(open)
            assertThat(state.inviteIsExisting).isTrue()
            assertThat(repo.created).isNull()
        }
    }

    @Test
    fun emailingReportsSuccess() {
        repo.setup = setup(isAdmin = true, canEmail = true)
        test {
            loaded()
            viewModel.onEvent(InviteIntent.CreateClicked)
            awaitStateMatching { it.invite != null }
            viewModel.onEvent(InviteIntent.EmailChanged(" sam@example.com "))
            viewModel.onEvent(InviteIntent.SendEmailClicked)
            val state = awaitStateMatching { it.emailStatus != null }
            assertThat(state.emailStatus).isEqualTo(EmailStatus.Sent("sam@example.com"))
            assertThat(repo.emailed).isEqualTo("sam@example.com" to "new")
        }
    }

    @Test
    fun emailingPassesOnMealiesReason() {
        repo.setup = setup(isAdmin = true, canEmail = true)
        repo.emailOutcome = EmailOutcome.Failed("SMTP server didn't respond")
        test {
            loaded()
            viewModel.onEvent(InviteIntent.CreateClicked)
            awaitStateMatching { it.invite != null }
            viewModel.onEvent(InviteIntent.EmailChanged("sam@example.com"))
            viewModel.onEvent(InviteIntent.SendEmailClicked)
            assertThat(awaitStateMatching { it.emailStatus != null }.emailStatus)
                .isEqualTo(EmailStatus.Failed("SMTP server didn't respond"))
        }
    }

    @Test
    fun anInvalidEmailIsNotSent() {
        repo.setup = setup(isAdmin = true, canEmail = true)
        test {
            loaded()
            viewModel.onEvent(InviteIntent.CreateClicked)
            awaitStateMatching { it.invite != null }
            viewModel.onEvent(InviteIntent.EmailChanged("sam"))
            assertThat(awaitStateMatching { it.email == "sam" }.canSendEmail).isFalse()
            viewModel.onEvent(InviteIntent.SendEmailClicked)
            assertThat(repo.emailed).isNull()
        }
    }

    @Test
    fun reopeningStartsOverAtSetup() {
        repo.setup = setup()
        test {
            loaded()
            viewModel.onEvent(InviteIntent.CreateClicked)
            awaitStateMatching { it.invite != null }
            viewModel.onEvent(InviteIntent.Opened)
            val state = awaitStateMatching { it.invite == null && !it.loading }
            assertThat(state.uses).isEqualTo(1)
            assertThat(repo.loadCount).isEqualTo(2)
        }
    }

    @Test
    fun anUnreachableServerStillShowsTheForm() {
        repo.loadError = DataError.NetworkError.NoInternet
        test {
            val state = loaded()
            assertThat(state.openInvites).containsExactly()
            assertThat(state.canEmail).isFalse()
        }
    }

    private fun setup(
        isAdmin: Boolean = false,
        canEmail: Boolean = false,
        openInvites: List<Invite> = emptyList(),
    ) = InviteSetup(
        ownHouseholdName = "Home",
        households = listOf(home, cabin),
        openInvites = openInvites,
        isAdmin = isAdmin,
        canEmail = canEmail,
    )
}

private class FakeInviteRepository : InviteRepository {
    var setup: InviteSetup? = null
    var loadError: DataError.NetworkError<Unit>? = null
    var createError: DataError.NetworkError<Unit>? = null
    var emailOutcome: EmailOutcome = EmailOutcome.Sent

    var loadCount = 0
    var created: Pair<Int, String?>? = null
    var emailed: Pair<String, String>? = null

    override suspend fun load(): Either<DataError.NetworkError<Unit>, InviteSetup> {
        loadCount++
        return loadError?.left() ?: requireNotNull(setup).right()
    }

    override suspend fun create(uses: Int, householdId: String?): Either<DataError.NetworkError<Unit>, Invite> {
        createError?.let { return it.left() }
        created = uses to householdId
        return Invite("new", uses, householdId ?: "h1", "https://m.test/register?token=new").right()
    }

    override suspend fun sendEmail(email: String, token: String): Either<DataError.NetworkError<Unit>, EmailOutcome> {
        emailed = email to token
        return emailOutcome.right()
    }
}
