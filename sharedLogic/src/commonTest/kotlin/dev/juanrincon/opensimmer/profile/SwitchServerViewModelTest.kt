package dev.juanrincon.opensimmer.profile

import arrow.core.left
import arrow.core.right
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeAuthRepository
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.auth.aServerInfo
import dev.juanrincon.opensimmer.auth.domain.LoginError
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.auth.domain.ServerSwitch
import dev.juanrincon.opensimmer.offline.domain.OfflineFootprint
import dev.juanrincon.opensimmer.profile.presentation.SWITCH_CHECK_DELAY_MILLIS
import dev.juanrincon.opensimmer.profile.presentation.SwitchServerViewModel
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchPhase
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchServerIntent
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchServerSideEffect
import dev.juanrincon.opensimmer.profile.presentation.orbit.SwitchServerState
import dev.juanrincon.opensimmer.recipes.domain.model.User
import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import dev.juanrincon.opensimmer.shoppinglists.awaitSideEffectSkippingStates
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds

private typealias SwitchCtx = OrbitScopedTestContextInternal<
    SwitchServerState, SwitchServerState, SwitchServerSideEffect, SwitchServerViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class SwitchServerViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val auth = FakeAuthRepository()
    private val session = FakeSessionDataStore()
    private val profile = FakeProfileRepository()
    private val serverSwitch = ServerSwitch()
    private lateinit var viewModel: SwitchServerViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        profile.emitUser(
            User(
                id = "u1", username = "juan", admin = true, fullName = "Juan Rincon", image = "",
                householdName = "Home", permissions = UserPermissions(),
            )
        )
        viewModel = SwitchServerViewModel(
            authRepository = auth,
            session = session,
            profile = profile,
            offlineUsage = { OfflineFootprint(18, 42_000_000) },
            serverSwitch = serverSwitch,
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private lateinit var scope: TestScope

    private fun test(block: suspend SwitchCtx.() -> Unit) = runTest(dispatcher) {
        scope = this
        session.startSession("https://mealie.home.lan", "token", null, LoginMethod.Password)
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.currentHost.isNotEmpty() && it.accountName.isNotEmpty() }
            block()
            cancelAndIgnoreRemainingItems()
        }
    }

    private suspend fun SwitchCtx.type(address: String) {
        viewModel.onEvent(SwitchServerIntent.OnAddressChanged(address))
        awaitStateMatching { it.address == address }
    }

    @Test
    fun showsWhereYouAreSignedInNow() = test {
        val state = viewModel.container.stateFlow.value
        assertThat(state.currentHost).isEqualTo("mealie.home.lan")
        assertThat(state.accountName).isEqualTo("Juan Rincon")
        assertThat(state.householdName).isEqualTo("Home")
    }

    @Test
    fun anAddressIsCheckedOnceTypingPauses() = test {
        type("recipes.rincon.dev")
        assertThat(auth.checkedAddresses.isEmpty()).isTrue()

        scope.advanceTimeBy((SWITCH_CHECK_DELAY_MILLIS + 1).milliseconds)
        val found = awaitStateMatching { it.phase is SwitchPhase.Found }

        assertThat(auth.checkedAddresses).isEqualTo(mutableListOf("https://recipes.rincon.dev"))
        assertThat(found.canContinue).isTrue()
        assertThat(found.targetHost).isEqualTo("recipes.rincon.dev")
    }

    @Test
    fun theCurrentServerIsRefusedWithoutAskingIt() = test {
        type("Mealie.Home.Lan/")
        viewModel.onEvent(SwitchServerIntent.OnCheckNow)

        val state = awaitStateMatching { it.phase == SwitchPhase.Same }
        assertThat(state.canContinue).isFalse()
        assertThat(auth.checkedAddresses.isEmpty()).isTrue()
    }

    @Test
    fun anAddressWithoutMealieIsUnreachable() = test {
        auth.serverCheckResult = LoginError.UnresolvedAddress.left()
        type("recipes.rincon.dve")
        viewModel.onEvent(SwitchServerIntent.OnCheckNow)

        val state = awaitStateMatching { it.phase == SwitchPhase.Unreachable }
        assertThat(state.canContinue).isFalse()
    }

    @Test
    fun anUnreachableAddressCanBeCheckedAgain() = test {
        auth.serverCheckResult = LoginError.UnresolvedAddress.left()
        type("recipes.rincon.dev")
        viewModel.onEvent(SwitchServerIntent.OnCheckNow)
        awaitStateMatching { it.phase == SwitchPhase.Unreachable }

        auth.serverCheckResult = aServerInfo("https://recipes.rincon.dev").right()
        viewModel.onEvent(SwitchServerIntent.OnCheckNow)
        awaitStateMatching { it.phase is SwitchPhase.Found }
    }

    @Test
    fun anAnswerForAnOlderAddressIsIgnored() = test {
        type("recipes.rincon.de")
        type("recipes.rincon.dev")
        scope.advanceTimeBy((SWITCH_CHECK_DELAY_MILLIS + 1).milliseconds)
        awaitStateMatching { it.phase is SwitchPhase.Found }

        assertThat(auth.checkedAddresses).isEqualTo(mutableListOf("https://recipes.rincon.dev"))
    }

    @Test
    fun continueSaysWhatLeavesThisDeviceThenOpensSignIn() = test {
        type("recipes.rincon.dev")
        viewModel.onEvent(SwitchServerIntent.OnCheckNow)
        awaitStateMatching { it.phase is SwitchPhase.Found }

        viewModel.onEvent(SwitchServerIntent.OnContinue)
        val confirming = awaitStateMatching { it.confirming }
        assertThat(confirming.footprint).isEqualTo(OfflineFootprint(18, 42_000_000))
        assertThat(serverSwitch.pending.value).isNull()

        viewModel.onEvent(SwitchServerIntent.OnGoToSignIn)
        assertThat(awaitSideEffectSkippingStates()).isEqualTo(SwitchServerSideEffect.Close)
        assertThat(serverSwitch.pending.value).isEqualTo(aServerInfo("https://recipes.rincon.dev"))
    }

    @Test
    fun backFromTheConfirmStepKeepsTheAddress() = test {
        type("recipes.rincon.dev")
        viewModel.onEvent(SwitchServerIntent.OnCheckNow)
        awaitStateMatching { it.phase is SwitchPhase.Found }
        viewModel.onEvent(SwitchServerIntent.OnContinue)
        awaitStateMatching { it.confirming }

        viewModel.onEvent(SwitchServerIntent.OnConfirmBack)
        val state = awaitStateMatching { !it.confirming }

        assertThat(state.address).isEqualTo("recipes.rincon.dev")
        assertThat(serverSwitch.pending.value).isNull()
    }
}
