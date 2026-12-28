package dev.juanrincon.opensimmer.navigation.auth

import dev.juanrincon.opensimmer.auth.domain.ServerSwitch
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import dev.juanrincon.opensimmer.auth.FakeAuthRepository
import dev.juanrincon.opensimmer.auth.aServerInfo
import dev.juanrincon.opensimmer.auth.domain.AuthState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthNavigationViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeAuthRepository
    private lateinit var viewModel: AuthNavigationViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeAuthRepository()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // region State mapping

    @Test
    fun unauthenticatedStateMapsToLoginDestination() = runTest {
        repo.emitAuthState(AuthState.Unauthenticated)
        viewModel = AuthNavigationViewModel(repo, ServerSwitch())
        viewModel.isAuthenticated.test {
            assertThat(awaitItem()).isEqualTo(AuthRoute.Login)
        }
    }

    @Test
    fun authenticatedStateMapsToInitialLoadDestination() = runTest {
        repo.emitAuthState(AuthState.Authenticated)
        viewModel = AuthNavigationViewModel(repo, ServerSwitch())
        viewModel.isAuthenticated.test {
            assertThat(awaitItem()).isEqualTo(AuthRoute.InitialLoad)
        }
    }

    @Test
    fun loadingStateMapsToSplashDestination() = runTest {
        repo.emitAuthState(AuthState.Loading)
        viewModel = AuthNavigationViewModel(repo, ServerSwitch())
        viewModel.isAuthenticated.test {
            assertThat(awaitItem()).isEqualTo(AuthRoute.Splash)
        }
    }

    // endregion

    // region State transitions

    @Test
    fun transitionsFromLoginToInitialLoadWhenAuthenticated() = runTest {
        repo.emitAuthState(AuthState.Unauthenticated)
        viewModel = AuthNavigationViewModel(repo, ServerSwitch())
        viewModel.isAuthenticated.test {
            assertThat(awaitItem()).isEqualTo(AuthRoute.Login)
            repo.emitAuthState(AuthState.Authenticated)
            assertThat(awaitItem()).isEqualTo(AuthRoute.InitialLoad)
        }
    }

    @Test
    fun transitionsFromSplashToLoginWhenUnauthenticated() = runTest {
        repo.emitAuthState(AuthState.Loading)
        viewModel = AuthNavigationViewModel(repo, ServerSwitch())
        viewModel.isAuthenticated.test {
            assertThat(awaitItem()).isEqualTo(AuthRoute.Splash)
            repo.emitAuthState(AuthState.Unauthenticated)
            assertThat(awaitItem()).isEqualTo(AuthRoute.Login)
        }
    }

    @Test
    fun transitionsFromInitialLoadToLoginOnLogout() = runTest {
        repo.emitAuthState(AuthState.Authenticated)
        viewModel = AuthNavigationViewModel(repo, ServerSwitch())
        viewModel.isAuthenticated.test {
            assertThat(awaitItem()).isEqualTo(AuthRoute.InitialLoad)
            repo.emitAuthState(AuthState.Unauthenticated)
            assertThat(awaitItem()).isEqualTo(AuthRoute.Login)
        }
    }

    // endregion

    // region Switching servers

    @Test
    fun aSwitchOpensSignInOverTheAppAndClosingItCancels() = runTest {
        repo.emitAuthState(AuthState.Authenticated)
        val switch = ServerSwitch()
        viewModel = AuthNavigationViewModel(repo, switch)
        viewModel.sessionReplaced.test {
            switch.begin(aServerInfo("https://new.example.com"))
            assertThat(viewModel.switchTarget.value).isEqualTo(aServerInfo("https://new.example.com"))
            assertThat(viewModel.isAuthenticated.value).isEqualTo(AuthRoute.InitialLoad)

            viewModel.cancelSwitch()
            assertThat(viewModel.switchTarget.value).isNull()
            expectNoEvents()
        }
    }

    @Test
    fun aFinishedSwitchStartsTheSessionOverOnce() = runTest {
        repo.emitAuthState(AuthState.Authenticated)
        val switch = ServerSwitch()
        viewModel = AuthNavigationViewModel(repo, switch)
        switch.begin(aServerInfo())
        switch.finish()

        viewModel.sessionReplaced.test {
            assertThat(awaitItem()).isEqualTo(Unit)
            expectNoEvents()
        }
        assertThat(viewModel.switchTarget.value).isNull()
    }

    @Test
    fun startingUpResumesASwitchLeftInTheBrowser() = runTest {
        viewModel = AuthNavigationViewModel(repo, ServerSwitch())
        assertThat(repo.resumeSwitchCallCount).isEqualTo(1)
    }

    // endregion
}
