package dev.juanrincon.opensimmer.welcome

import dev.juanrincon.opensimmer.auth.domain.ServerSwitch
import arrow.core.left
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.FakeAuthRepository
import dev.juanrincon.opensimmer.auth.aServerInfo
import dev.juanrincon.opensimmer.auth.data.AppSchemeRedirectReceiver
import dev.juanrincon.opensimmer.auth.domain.SsoError
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.welcome.presentation.orbit.ServerStatus
import dev.juanrincon.opensimmer.welcome.presentation.orbit.SsoStatus
import arrow.core.right
import dev.juanrincon.opensimmer.auth.domain.LoginError
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.welcome.presentation.WelcomeViewModel
import dev.juanrincon.opensimmer.welcome.presentation.model.CredentialType
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeIntent
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeSideEffect
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeState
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

@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeAuthRepository
    private lateinit var receiver: AppSchemeRedirectReceiver
    private lateinit var viewModel: WelcomeViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeAuthRepository()
        receiver = AppSchemeRedirectReceiver()
        viewModel = WelcomeViewModel(repo, receiver, ServerSwitch())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // region Initial state

    @Test
    fun initialStateHasEmptyFieldsCredentialsTypeAndLoginButtonDisabled() {
        val state = viewModel.container.stateFlow.value
        assertThat(state.serverAddress).isEqualTo("")
        assertThat(state.username).isEqualTo("")
        assertThat(state.password).isEqualTo("")
        assertThat(state.credentialType).isEqualTo(CredentialType.CREDENTIALS)
        assertThat(state.isLoading).isFalse()
        assertThat(state.isLoginButtonEnabled).isFalse()
        assertThat(state.server).isEqualTo(ServerStatus.Unchecked)
    }

    // endregion

    // region Switching servers

    @Test
    fun openedBySwitchServerStartsWithTheCheckedServerLocked() = runTest {
        val switch = ServerSwitch().apply { begin(aServerInfo("https://new.example.com")) }
        val vm = WelcomeViewModel(repo, receiver, switch)
        val state = vm.container.stateFlow.value

        assertThat(state.switching).isTrue()
        assertThat(state.serverAddress).isEqualTo("new.example.com")
        assertThat(state.serverInfo?.address).isEqualTo("https://new.example.com")

        vm.onEvent(WelcomeIntent.OnServerAddressChanged("other.example.com"))
        assertThat(vm.container.stateFlow.value.serverAddress).isEqualTo("new.example.com")
    }

    @Test
    fun closingTheSwitchSignInCancelsTheSwitch() = runTest {
        val switch = ServerSwitch().apply { begin(aServerInfo()) }
        val vm = WelcomeViewModel(repo, receiver, switch)

        vm.onEvent(WelcomeIntent.OnSwitchClosed)

        assertThat(switch.pending.value == null).isTrue()
    }

    @Test
    fun closeDoesNothingOnTheOrdinarySignIn() = runTest {
        val switch = ServerSwitch()
        val vm = WelcomeViewModel(repo, receiver, switch)
        switch.begin(aServerInfo())

        vm.onEvent(WelcomeIntent.OnSwitchClosed)

        assertThat(switch.pending.value == null).isFalse()
    }

    // endregion

    // region Credential type

    @Test
    fun onCredentialTypeChangedCredentialsToApiTokenUpdatesCredentialType() = runTest {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(WelcomeIntent.OnCredentialTypeChanged(CredentialType.API_TOKEN))
            assertThat(awaitInternalState().credentialType).isEqualTo(CredentialType.API_TOKEN)
        }
    }

    @Test
    fun onCredentialTypeChangedApiTokenBackToCredentialsUpdatesCredentialType() = runTest {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(WelcomeIntent.OnCredentialTypeChanged(CredentialType.API_TOKEN))
            awaitInternalState() // consume API_TOKEN state
            viewModel.onEvent(WelcomeIntent.OnCredentialTypeChanged(CredentialType.CREDENTIALS))
            assertThat(awaitInternalState().credentialType).isEqualTo(CredentialType.CREDENTIALS)
        }
    }

    // endregion

    // region Field intents update state

    @Test
    fun onServerAddressChangedUpdatesServerAddress() = runTest {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(WelcomeIntent.OnServerAddressChanged("server.com"))
            assertThat(awaitInternalState().serverAddress).isEqualTo("server.com")
        }
    }

    @Test
    fun onUsernameChangedUpdatesUsername() = runTest {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(WelcomeIntent.OnUsernameChanged("user"))
            assertThat(awaitInternalState().username).isEqualTo("user")
        }
    }

    @Test
    fun onPasswordChangedUpdatesPassword() = runTest {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(WelcomeIntent.OnPasswordChanged("pass"))
            assertThat(awaitInternalState().password).isEqualTo("pass")
        }
    }

    // endregion

    // region isLoginButtonEnabled

    private fun found(sso: Boolean = false, passwordLoginAllowed: Boolean = true) =
        ServerStatus.Found(aServerInfo(sso = sso, passwordLoginAllowed = passwordLoginAllowed))

    @Test
    fun loginButtonDisabledUntilTheServerHasAnswered() {
        val state = WelcomeState(serverAddress = "server.com", username = "user", password = "pass")
        assertThat(state.isLoginButtonEnabled).isFalse()
        assertThat(state.copy(server = found()).isLoginButtonEnabled).isTrue()
    }

    @Test
    fun credentialsNeedBothUsernameAndPassword() {
        val state = WelcomeState(server = found())
        assertThat(state.copy(username = "user").isLoginButtonEnabled).isFalse()
        assertThat(state.copy(password = "pass").isLoginButtonEnabled).isFalse()
    }

    @Test
    fun apiTokenModeNeedsOnlyTheToken() {
        val state = WelcomeState(server = found(), credentialType = CredentialType.API_TOKEN, password = "token")
        assertThat(state.isLoginButtonEnabled).isTrue()
    }

    @Test
    fun serverWithPasswordsOffOnlyTakesATokenWhateverWasChosen() {
        val state = WelcomeState(server = found(passwordLoginAllowed = false), password = "token")
        assertThat(state.effectiveCredentialType).isEqualTo(CredentialType.API_TOKEN)
        assertThat(state.isLoginButtonEnabled).isTrue()
    }

    @Test
    fun singleSignOnKeepsTheFormClosedUntilAsked() {
        val state = WelcomeState(server = found(sso = true))
        assertThat(state.showCredentialForm).isFalse()
        assertThat(state.copy(otherWaysExpanded = true).showCredentialForm).isTrue()
        assertThat(WelcomeState(server = found()).showCredentialForm).isTrue()
    }

    // endregion

    // region Server check

    @Test
    fun continueChecksTheNormalisedAddress() = runTest {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(WelcomeIntent.OnServerAddressChanged(" server.com/ "))
            awaitInternalState()
            viewModel.onEvent(WelcomeIntent.OnContinueClicked)
            assertThat(awaitInternalState().server).isEqualTo(ServerStatus.Checking)
            assertThat(awaitInternalState().serverInfo?.address).isEqualTo("https://server.com")
        }
    }

    @Test
    fun unansweredCheckMarksTheServerUnreachable() = runTest {
        repo.serverCheckResult = LoginError.UnresolvedAddress.left()
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(WelcomeIntent.OnServerAddressChanged("server.com"))
            awaitInternalState()
            viewModel.onEvent(WelcomeIntent.OnContinueClicked)
            awaitInternalState() // checking
            assertThat(awaitInternalState().server).isEqualTo(ServerStatus.Unreachable)
        }
    }

    @Test
    fun editingTheAddressStartsOverAndDropsTheLateAnswer() = runTest {
        repo.shouldDelayCheck = true
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(WelcomeIntent.OnServerAddressChanged("server.com"))
            awaitInternalState()
            viewModel.onEvent(WelcomeIntent.OnContinueClicked)
            awaitInternalState() // checking
            viewModel.onEvent(WelcomeIntent.OnServerAddressChanged("other.com"))
            assertThat(awaitInternalState().server).isEqualTo(ServerStatus.Unchecked)
            repo.releaseCheck()
        }
        assertThat(viewModel.container.stateFlow.value.server).isEqualTo(ServerStatus.Unchecked)
    }

    // endregion

    // region Single sign-on

    @Test
    fun singleSignOnOpensTheAuthorizationPage() = runTest {
        repo.serverCheckResult = aServerInfo(sso = true).right()
        viewModel.testWithInternalState(this) {
            reachServer()
            viewModel.onEvent(WelcomeIntent.OnSsoClicked)
            assertThat(awaitInternalState().sso).isEqualTo(SsoStatus.AwaitingBrowser)
            assertThat(awaitSideEffect()).isEqualTo(
                WelcomeSideEffect.OpenAuthorization("https://id.example.com/authorize")
            )
        }
        assertThat(repo.begunSso?.second).isEqualTo(AppSchemeRedirectReceiver.REDIRECT_URI)
    }

    @Test
    fun failedSingleSignOnOffersARetry() = runTest {
        repo.serverCheckResult = aServerInfo(sso = true).right()
        repo.completeSsoResult = SsoError.Failed.left()
        viewModel.testWithInternalState(this) {
            reachServer()
            viewModel.onEvent(WelcomeIntent.OnSsoRedirect("opensimmer://oauth/callback?error=nope"))
            assertThat(awaitInternalState().sso).isEqualTo(SsoStatus.Exchanging)
            assertThat(awaitInternalState().sso).isEqualTo(SsoStatus.Idle)
            assertThat(awaitSideEffect()).isEqualTo(
                WelcomeSideEffect.SsoFailed(uiText(StringKey.SsoFailed, "Pocket ID"))
            )
        }
    }

    @Test
    fun callbackAfterARestartBringsBackTheServer() = runTest {
        repo.pendingSso = aServerInfo(sso = true)
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(WelcomeIntent.OnSsoRedirect("opensimmer://oauth/callback?code=abc"))
            assertThat(awaitInternalState().sso).isEqualTo(SsoStatus.Exchanging)
            val restored = awaitInternalState()
            assertThat(restored.serverAddress).isEqualTo("server.com")
            assertThat(restored.ssoProviderName).isEqualTo(UiText.Dynamic("Pocket ID"))
            assertThat(awaitInternalState().sso).isEqualTo(SsoStatus.Idle)
        }
    }

    @Test
    fun closingTheBrowserReturnsToTheButton() = runTest {
        repo.serverCheckResult = aServerInfo(sso = true).right()
        viewModel.testWithInternalState(this) {
            reachServer()
            viewModel.onEvent(WelcomeIntent.OnSsoClicked)
            awaitInternalState() // awaiting the browser
            awaitSideEffect()
            viewModel.onEvent(WelcomeIntent.OnSsoCancelled)
            assertThat(awaitInternalState().sso).isEqualTo(SsoStatus.Idle)
        }
    }

    // endregion

    // region https:// prepending

    @Test
    fun loginWithPlainDomainPrependsHttpsPrefix() = runTest {
        viewModel.testWithInternalState(this) {
            fillCredentials(serverAddress = "myserver.com")
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            awaitInternalState() // isLoading = true
            awaitInternalState() // isLoading = false
        }
        assertThat(repo.lastCredentialsLoginCall?.first).isEqualTo("https://myserver.com")
    }

    @Test
    fun loginWithExistingHttpsPrefixDoesNotDoublePrepend() = runTest {
        viewModel.testWithInternalState(this) {
            fillCredentials(serverAddress = "https://myserver.com")
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            awaitInternalState() // isLoading = true
            awaitInternalState() // isLoading = false
        }
        assertThat(repo.lastCredentialsLoginCall?.first).isEqualTo("https://myserver.com")
    }

    @Test
    fun loginWithHttpPrefixPassesThroughUnchanged() = runTest {
        viewModel.testWithInternalState(this) {
            fillCredentials(serverAddress = "http://myserver.com")
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            awaitInternalState() // isLoading = true
            awaitInternalState() // isLoading = false
        }
        assertThat(repo.lastCredentialsLoginCall?.first).isEqualTo("http://myserver.com")
    }

    // endregion

    // region Loading state lifecycle

    @Test
    fun isLoadingTrueDuringLoginAndFalseAfterSuccess() = runTest {
        repo.shouldDelayLogin = true
        viewModel.testWithInternalState(this) {
            fillCredentials()
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            assertThat(awaitInternalState().isLoading).isTrue()
            repo.releaseLogin()
            assertThat(awaitInternalState().isLoading).isFalse()
        }
    }

    @Test
    fun isLoadingTrueDuringLoginAndFalseAfterFailure() = runTest {
        repo.shouldDelayLogin = true
        repo.loginResult = LoginError.InvalidCredentials.left()
        viewModel.testWithInternalState(this) {
            fillCredentials()
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            assertThat(awaitInternalState().isLoading).isTrue()
            repo.releaseLogin()
            awaitSideEffect() // LoginFailed side effect is emitted before isLoading=false
            assertThat(awaitInternalState().isLoading).isFalse()
        }
    }

    // endregion

    // region Login success path

    @Test
    fun successfulLoginDoesNotEmitLoginFailedSideEffect() = runTest {
        viewModel.testWithInternalState(this) {
            fillCredentials()
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            awaitInternalState() // isLoading = true
            awaitInternalState() // isLoading = false — login complete, no side effect emitted
        }
    }

    @Test
    fun credentialsLoginPassesServerAddressUsernameAndPasswordToRepository() = runTest {
        viewModel.testWithInternalState(this) {
            fillCredentials(serverAddress = "server.com", username = "admin", password = "secret")
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            awaitInternalState() // isLoading = true
            awaitInternalState() // isLoading = false
        }
        assertThat(repo.lastCredentialsLoginCall?.first).isEqualTo("https://server.com")
        assertThat(repo.lastCredentialsLoginCall?.second).isEqualTo("admin")
        assertThat(repo.lastCredentialsLoginCall?.third).isEqualTo("secret")
    }

    @Test
    fun apiTokenLoginPassesServerAddressAndTokenToRepository() = runTest {
        viewModel.testWithInternalState(this) {
            reachServer()
            viewModel.onEvent(WelcomeIntent.OnPasswordChanged("my-api-token"))
            awaitInternalState() // password change
            viewModel.onEvent(WelcomeIntent.OnCredentialTypeChanged(CredentialType.API_TOKEN))
            awaitInternalState() // credentialType change
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            awaitInternalState() // isLoading = true
            awaitInternalState() // isLoading = false
        }
        assertThat(repo.lastApiTokenLoginCall?.first).isEqualTo("https://server.com")
        assertThat(repo.lastApiTokenLoginCall?.second).isEqualTo("my-api-token")
    }

    // endregion

    // region Error side effects

    @Test
    fun invalidCredentialsErrorEmitsLoginFailedWithLoginFailedResource() = runTest {
        repo.loginResult = LoginError.InvalidCredentials.left()
        viewModel.testWithInternalState(this) {
            fillCredentials()
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            awaitInternalState() // isLoading = true
            val sideEffect = awaitSideEffect()
            assertThat(sideEffect).isInstanceOf(WelcomeSideEffect.LoginFailed::class)
            assertThat((sideEffect as WelcomeSideEffect.LoginFailed).message)
                .isEqualTo(UiText.Resource(StringKey.LoginFailed))
            awaitInternalState() // isLoading = false
        }
    }

    @Test
    fun networkErrorEmitsLoginFailedWithUnreachableServerAddressResource() = runTest {
        repo.loginResult = LoginError.NetworkError.left()
        viewModel.testWithInternalState(this) {
            fillCredentials()
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            awaitInternalState() // isLoading = true
            val sideEffect = awaitSideEffect() as WelcomeSideEffect.LoginFailed
            assertThat(sideEffect.message).isEqualTo(UiText.Resource(StringKey.UnreachableServerAddress))
            awaitInternalState() // isLoading = false
        }
    }

    @Test
    fun unresolvedAddressErrorEmitsLoginFailedWithUnreachableServerAddressResource() = runTest {
        repo.loginResult = LoginError.UnresolvedAddress.left()
        viewModel.testWithInternalState(this) {
            fillCredentials()
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            awaitInternalState() // isLoading = true
            val sideEffect = awaitSideEffect() as WelcomeSideEffect.LoginFailed
            assertThat(sideEffect.message).isEqualTo(UiText.Resource(StringKey.UnreachableServerAddress))
            awaitInternalState() // isLoading = false
        }
    }

    @Test
    fun unknownErrorEmitsLoginFailedWithSomethingWentWrongResource() = runTest {
        repo.loginResult = LoginError.UnknownError.left()
        viewModel.testWithInternalState(this) {
            fillCredentials()
            viewModel.onEvent(WelcomeIntent.OnLoginClicked)
            awaitInternalState() // isLoading = true
            val sideEffect = awaitSideEffect() as WelcomeSideEffect.LoginFailed
            assertThat(sideEffect.message).isEqualTo(UiText.Resource(StringKey.SomethingWentWrong))
            awaitInternalState() // isLoading = false
        }
    }

    // endregion

    // region Double-submit guard

    @Test
    fun secondLoginClickWhileInFlightDoesNotTriggerSecondRepositoryCall() = runTest {
        repo.shouldDelayLogin = true
        viewModel.testWithInternalState(this) {
            fillCredentials()
            viewModel.onEvent(WelcomeIntent.OnLoginClicked) // first click
            viewModel.onEvent(WelcomeIntent.OnLoginClicked) // second click — isLoading=true, ignored
            awaitInternalState() // isLoading = true
            repo.releaseLogin()
            awaitInternalState() // isLoading = false
        }
        assertThat(repo.loginCallCount).isEqualTo(1)
    }

    // endregion

    // region Helpers

    private suspend fun OrbitScopedTestContextInternal<WelcomeState, WelcomeState, WelcomeSideEffect, WelcomeViewModel>.reachServer(address: String = "server.com") {
        containerHost.onEvent(WelcomeIntent.OnServerAddressChanged(address))
        awaitInternalState()
        containerHost.onEvent(WelcomeIntent.OnContinueClicked)
        awaitInternalState() // checking
        awaitInternalState() // found
    }

    private suspend fun OrbitScopedTestContextInternal<WelcomeState, WelcomeState, WelcomeSideEffect, WelcomeViewModel>.fillCredentials(
        serverAddress: String = "server.com",
        username: String = "user",
        password: String = "pass"
    ) {
        reachServer(serverAddress)
        containerHost.onEvent(WelcomeIntent.OnUsernameChanged(username))
        awaitInternalState()
        containerHost.onEvent(WelcomeIntent.OnPasswordChanged(password))
        awaitInternalState()
    }

    // endregion
}
