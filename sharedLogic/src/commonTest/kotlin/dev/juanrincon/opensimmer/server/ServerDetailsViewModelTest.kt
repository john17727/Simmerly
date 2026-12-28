package dev.juanrincon.opensimmer.server

import app.tracktion.core.domain.util.DataError
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeAuthRepository
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.profile.FakeProfileRepository
import dev.juanrincon.opensimmer.recipes.domain.model.User
import dev.juanrincon.opensimmer.server.domain.EmailTestFailure
import dev.juanrincon.opensimmer.server.presentation.ServerDetailsViewModel
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerConnection
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerDetailsIntent
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerDetailsSideEffect
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerDetailsState
import dev.juanrincon.opensimmer.server.presentation.orbit.UnreachableReason
import dev.juanrincon.opensimmer.settings.FakeSettingsRepository
import dev.juanrincon.opensimmer.shoppinglists.awaitSideEffectSkippingStates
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

private typealias ServerCtx = OrbitScopedTestContextInternal<
    ServerDetailsState, ServerDetailsState, ServerDetailsSideEffect, ServerDetailsViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class ServerDetailsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val server = FakeServerRepository()
    private val profile = FakeProfileRepository()
    private val auth = FakeAuthRepository()
    private val session = FakeSessionDataStore()
    private val settings = FakeSettingsRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun user(admin: Boolean) = User(
        id = "u1", username = "juan", admin = admin, fullName = "Juan Rincon", image = "",
        email = "juan@example.com",
    )

    private fun test(admin: Boolean = true, block: suspend ServerCtx.(ServerDetailsViewModel) -> Unit) =
        runTest(dispatcher) {
            session.startSession("https://mealie.home.lan", "token", null, LoginMethod.Password)
            auth.method = LoginMethod.Password
            profile.emitUser(user(admin))
            val viewModel = ServerDetailsViewModel(server, profile, auth, session, settings)
            viewModel.testWithInternalState(this) {
                runOnCreate()
                block(viewModel)
                cancelAndIgnoreRemainingItems()
            }
        }

    @Test
    fun anAdminSeesEverythingOnceConnected() = test { _ ->
        val state = awaitStateMatching { it.connection == ServerConnection.Connected && it.details != null }

        assertThat(server.refreshes).containsExactly(true)
        assertThat(state.host).isEqualTo("mealie.home.lan")
        assertThat(state.loginMethod).isEqualTo(LoginMethod.Password)
        assertThat(state.showAdmin).isTrue()
        assertThat(state.maintenanceEnabled).isTrue()
        assertThat(state.canSendTestEmail).isTrue()
    }

    @Test
    fun aMemberNeitherAsksForNorSeesAdminDetails() = test(admin = false) { _ ->
        val state = awaitStateMatching { it.connection == ServerConnection.Connected && it.details != null }

        assertThat(server.refreshes).containsExactly(false)
        assertThat(state.showAdmin).isFalse()
        assertThat(state.canSendTestEmail).isFalse()
    }

    @Test
    fun offlineShowsTheCachedDetailsWithMaintenanceOff() {
        server.cached.value = dev.juanrincon.opensimmer.server.domain.CachedServerDetails(
            aServerDetails(), kotlin.time.Instant.parse("2026-12-15T09:41:00Z"),
        )
        server.refreshError = DataError.NetworkError.NoInternet
        test { _ ->
            val state = awaitStateMatching { it.connection == ServerConnection.Offline && it.details != null }

            assertThat(state.showAdmin).isTrue()
            assertThat(state.maintenanceEnabled).isFalse()
            assertThat(state.canSendTestEmail).isFalse()
        }
    }

    @Test
    fun aServerThatDoesNotAnswerIsUnreachableUntilItDoes() {
        server.refreshError = DataError.NetworkError.ServerError
        test { viewModel ->
            val state = awaitStateMatching { it.connection is ServerConnection.Unreachable }
            assertThat(state.connection).isEqualTo(ServerConnection.Unreachable(UnreachableReason.ServerError))
            assertThat(state.showAdmin).isFalse()

            server.refreshError = null
            viewModel.onEvent(ServerDetailsIntent.RetryClicked)
            val after = awaitStateMatching { it.connection == ServerConnection.Connected }
            assertThat(after.retrying).isFalse()
        }
    }

    @Test
    fun notNowHidesThisUpdateOnly() {
        server.fetched = aServerDetails(latest = "3.33.0")
        test { viewModel ->
            awaitStateMatching { it.showUpdateBanner }

            viewModel.onEvent(ServerDetailsIntent.UpdateDismissed)

            awaitStateMatching { !it.showUpdateBanner }
            assertThat(settings.current.value.dismissedUpdateVersion).isEqualTo("3.33.0")
        }
    }

    @Test
    fun aTestEmailStartsWithTheAccountsAddressAndReportsSuccess() = test { viewModel ->
        awaitStateMatching { it.canSendTestEmail }
        viewModel.onEvent(ServerDetailsIntent.SendTestClicked)
        val open = awaitStateMatching { it.emailTest != null }
        assertThat(open.emailTest!!.to).isEqualTo("juan@example.com")

        viewModel.onEvent(ServerDetailsIntent.EmailChanged("maria@example.com"))
        viewModel.onEvent(ServerDetailsIntent.EmailSendClicked)

        assertThat(awaitSideEffectSkippingStates()).isEqualTo(ServerDetailsSideEffect.EmailSent("maria@example.com"))
        assertThat(viewModel.container.stateFlow.value.emailTest).isNull()
        assertThat(server.emailsSent).containsExactly("maria@example.com")
    }

    @Test
    fun aRefusedTestEmailStaysOpenWithMealiesReason() {
        server.emailFailure = EmailTestFailure.Rejected("(535, 'not accepted')")
        test { viewModel ->
            awaitStateMatching { it.canSendTestEmail }
            viewModel.onEvent(ServerDetailsIntent.SendTestClicked)
            viewModel.onEvent(ServerDetailsIntent.EmailSendClicked)

            val failed = awaitStateMatching { it.emailTest?.failure != null }
            assertThat(failed.emailTest!!.failure).isEqualTo(EmailTestFailure.Rejected("(535, 'not accepted')"))
            assertThat(failed.emailTest.sending).isFalse()

            viewModel.onEvent(ServerDetailsIntent.EmailChanged("juan@example.org"))
            assertThat(awaitStateMatching { it.emailTest?.failure == null }.emailTest).isNotNull()
        }
    }

    @Test
    fun noTestEmailWhenMealieHasNoEmailSetUp() {
        server.fetched = aServerDetails(emailReady = false)
        test { viewModel ->
            awaitStateMatching { it.connection == ServerConnection.Connected && it.details != null }
            viewModel.onEvent(ServerDetailsIntent.SendTestClicked)
            assertThat(viewModel.container.stateFlow.value.emailTest).isNull()
        }
    }
}
