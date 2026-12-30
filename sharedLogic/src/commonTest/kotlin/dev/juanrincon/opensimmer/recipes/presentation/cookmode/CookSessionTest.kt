package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import dev.juanrincon.opensimmer.auth.domain.AuthState
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.recipes.FakeRecipeRepository
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.CookTimerUi
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.CookModeIntent
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.orbit.NewTimerDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CookSessionTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val account = FakeSessionDataStore()
    private val scheduled = MutableStateFlow(emptyList<String>())
    private val cancelled = mutableListOf<String>()
    private val alerts = object : CookTimerAlerts {
        override fun schedule(timer: CookTimerUi) {
            scheduled.value += timer.id
        }

        override fun cancel(timerId: String) {
            cancelled += timerId
        }
    }
    private lateinit var session: CookSession

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        session = CookSession(alerts, account) { CookModeViewModel(it, FakeRecipeRepository(), alerts) }
    }

    @AfterTest
    fun tearDown() {
        session.end()
        Dispatchers.resetMain()
    }

    private suspend fun ActiveCook.addTimer(count: Int) {
        viewModel.onEvent(CookModeIntent.ShowNewTimerSheet)
        viewModel.stateFlow.first { it.newTimerDraft != null }
        viewModel.onEvent(CookModeIntent.UpdateTimerDraft(NewTimerDraft(minutes = 5)))
        viewModel.onEvent(CookModeIntent.ConfirmNewTimer)
        scheduled.first { it.size == count }
    }

    @Test
    fun goingBackToTheRecipeBeingCookedCarriesOn() = runTest(dispatcher) {
        val cook = session.start("soup")

        assertThat(session.start("soup")).isSameInstanceAs(cook)
        assertThat(session.current.value).isSameInstanceAs(cook)
    }

    @Test
    fun endingSilencesEveryTimer() = runTest(dispatcher) {
        val cook = session.start("soup")
        cook.addTimer(1)
        cook.addTimer(2)

        session.end()

        assertThat(session.current.value).isNull()
        assertThat(cancelled).containsExactlyInAnyOrder(*scheduled.value.toTypedArray())
    }

    @Test
    fun aTimerStillGoingRingsAfterTheCookIsSaved() = runTest(dispatcher) {
        session.start("soup").addTimer(1)

        session.finish()

        assertThat(session.current.value).isNull()
        assertThat(cancelled).hasSize(0)
    }

    @Test
    fun startingAnotherRecipeEndsTheFirst() = runTest(dispatcher) {
        val soup = session.start("soup")
        soup.addTimer(1)

        val bread = session.start("bread")

        assertThat(bread).isNotSameInstanceAs(soup)
        assertThat(session.current.value?.recipeId).isEqualTo("bread")
        assertThat(cancelled).containsExactly(scheduled.value.single())
    }

    @Test
    fun signingOutEndsIt() = runTest(dispatcher) {
        account.startSession("https://one.example", "token", null, LoginMethod.entries.first())
        session.start("soup")
        assertThat(session.current.value).isNotNull()

        account.emitAuthState(AuthState.Unauthenticated)

        assertThat(session.current.value).isNull()
    }

    @Test
    fun switchingServerEndsIt() = runTest(dispatcher) {
        account.startSession("https://one.example", "token", null, LoginMethod.entries.first())
        session.start("soup")

        account.startSession("https://two.example", "token", null, LoginMethod.entries.first())

        assertThat(session.current.value).isNull()
    }
}
