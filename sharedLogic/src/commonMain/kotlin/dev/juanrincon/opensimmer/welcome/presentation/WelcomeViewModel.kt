package dev.juanrincon.opensimmer.welcome.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.opensimmer.auth.domain.AuthRepository
import dev.juanrincon.opensimmer.auth.domain.LoginError
import dev.juanrincon.opensimmer.auth.domain.OAuthRedirectReceiver
import dev.juanrincon.opensimmer.auth.domain.ServerInfo
import dev.juanrincon.opensimmer.auth.domain.ServerSwitch
import dev.juanrincon.opensimmer.auth.domain.SsoError
import dev.juanrincon.opensimmer.auth.domain.normalizeServerAddress
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.welcome.presentation.model.CredentialType
import dev.juanrincon.opensimmer.welcome.presentation.orbit.ServerStatus
import dev.juanrincon.opensimmer.welcome.presentation.orbit.SsoStatus
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeIntent
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeSideEffect
import dev.juanrincon.opensimmer.welcome.presentation.orbit.WelcomeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import kotlin.time.Duration.Companion.milliseconds

/** How long a closed browser waits for a callback that is already on its way. */
private const val CANCEL_GRACE_MILLIS = 500L

class WelcomeViewModel(
    private val authRepository: AuthRepository,
    private val redirectReceiver: OAuthRedirectReceiver,
    private val serverSwitch: ServerSwitch,
) : OrbitContainerHost<WelcomeState, WelcomeState, WelcomeSideEffect>, ViewModel() {

    override val container: OrbitContainer<WelcomeState, WelcomeState, WelcomeSideEffect> =
        orbitContainer(initialState = initialState(serverSwitch.pending.value))

    // Concrete, non-generic accessors for Swift: container.stateFlow/sideEffectFlow are typed
    // through OrbitContainer's own generic parameters, which Kotlin/Native's Objective-C exporter
    // erases to untyped `id` in the generated header. Declaring them here as real members gives
    // SKIE a class-level Flow declaration it can specialize into a typed AsyncSequence in Swift.
    @Suppress("unused") // Used from Swift
    val stateFlow: StateFlow<WelcomeState> get() = container.stateFlow
    @Suppress("unused") // Used from Swift
    val sideEffectFlow: Flow<WelcomeSideEffect> get() = container.sideEffectFlow

    init {
        viewModelScope.launch {
            redirectReceiver.callbacks.collect { url ->
                if (url != null) onEvent(WelcomeIntent.OnSsoRedirect(url)) else onSsoTimedOut()
            }
        }
    }

    fun onEvent(event: WelcomeIntent) {
        when (event) {
            is WelcomeIntent.OnCredentialTypeChanged -> intent {
                reduce { state.copy(credentialType = event.credentialType) }
            }

            is WelcomeIntent.OnServerAddressChanged -> intent {
                // A text field reports its text again when it is rebuilt, after a fold say.
                if (event.value == state.serverAddress || !state.isAddressEditable) return@intent
                reduce {
                    state.copy(
                        serverAddress = event.value,
                        server = ServerStatus.Unchecked,
                        otherWaysExpanded = false,
                    )
                }
            }

            is WelcomeIntent.OnUsernameChanged -> intent {
                reduce { state.copy(username = event.value) }
            }

            is WelcomeIntent.OnPasswordChanged -> intent {
                reduce { state.copy(password = event.value) }
            }

            WelcomeIntent.OnContinueClicked -> checkServer()

            WelcomeIntent.OnToggleOtherWays -> intent {
                reduce { state.copy(otherWaysExpanded = !state.otherWaysExpanded) }
            }

            WelcomeIntent.OnSsoClicked -> startSso()

            is WelcomeIntent.OnSsoRedirect -> finishSso(event.url)

            WelcomeIntent.OnSsoCancelled -> intent {
                delay(CANCEL_GRACE_MILLIS.milliseconds)
                if (state.sso != SsoStatus.AwaitingBrowser) return@intent
                // The pending request is kept: if the browser was only left, not closed, its
                // callback can still finish the sign-in.
                reduce { state.copy(sso = SsoStatus.Idle) }
            }

            WelcomeIntent.OnLoginClicked -> logIn()

            // Right away rather than queued: the screen is leaving.
            WelcomeIntent.OnSwitchClosed -> {
                val state = container.stateFlow.value
                if (!state.switching || state.isLoading || state.sso == SsoStatus.Exchanging) return
                redirectReceiver.stop()
                serverSwitch.cancel()
            }
        }
    }

    private fun checkServer() = intent {
        if (!state.isContinueEnabled || state.serverInfo != null) return@intent
        val typed = state.serverAddress
        reduce { state.copy(server = ServerStatus.Checking) }
        val status = authRepository.checkServer(normalizeServerAddress(typed)).fold(
            ifLeft = { ServerStatus.Unreachable },
            ifRight = { ServerStatus.Found(it) },
        )
        // The answer is about the address as it was; an edit since then has started over.
        if (state.serverAddress == typed && state.server == ServerStatus.Checking) {
            reduce { state.copy(server = status) }
        }
    }

    private fun startSso() = intent {
        val server = state.serverInfo ?: return@intent
        if (server.sso == null || state.sso == SsoStatus.Exchanging || state.isLoading) return@intent
        reduce { state.copy(sso = SsoStatus.AwaitingBrowser, otherWaysExpanded = false) }
        val url = authRepository.beginSso(server, redirectReceiver.start())
        postSideEffect(WelcomeSideEffect.OpenAuthorization(url))
    }

    private fun finishSso(url: String) = intent {
        if (state.sso == SsoStatus.Exchanging) return@intent
        val before = state.sso
        reduce { state.copy(sso = SsoStatus.Exchanging, otherWaysExpanded = false) }
        // The process may have been restarted while the browser was open.
        if (state.serverInfo == null) {
            authRepository.pendingSsoServer()?.let { server ->
                reduce {
                    state.copy(
                        serverAddress = server.address.removePrefix("https://"),
                        server = ServerStatus.Found(server),
                    )
                }
            }
        }
        authRepository.completeSso(url).fold(
            ifLeft = { error ->
                when (error) {
                    SsoError.Ignored -> reduce { state.copy(sso = before) }
                    SsoError.Failed -> {
                        redirectReceiver.stop()
                        reduce { state.copy(sso = SsoStatus.Idle) }
                        postSsoFailed()
                    }
                }
            },
            ifRight = {
                redirectReceiver.stop()
                reduce { state.copy(sso = SsoStatus.Idle, username = "", password = "") }
            },
        )
    }

    private fun onSsoTimedOut() = intent {
        if (state.sso != SsoStatus.AwaitingBrowser) return@intent
        reduce { state.copy(sso = SsoStatus.Idle) }
        postSsoFailed()
    }

    private suspend fun org.orbitmvi.orbit.syntax.Syntax<WelcomeState, WelcomeSideEffect>.postSsoFailed() {
        val provider = state.ssoProviderName ?: return
        postSideEffect(
            WelcomeSideEffect.SsoFailed(uiText(StringKey.SsoFailed, provider))
        )
    }

    private fun logIn() = intent {
        val server = state.serverInfo ?: return@intent
        if (state.isLoading || !state.isLoginButtonEnabled) return@intent

        reduce { state.copy(isLoading = true) }

        val user = state.username
        val pass = state.password

        when (state.effectiveCredentialType) {
            CredentialType.CREDENTIALS -> authRepository.login(server.address, user, pass)
            CredentialType.API_TOKEN -> authRepository.login(server.address, pass)
        }.fold(
            ifLeft = { error ->
                val message = when (error) {
                    LoginError.InvalidCredentials -> StringKey.LoginFailed
                    LoginError.UnresolvedAddress,
                    LoginError.NetworkError -> StringKey.UnreachableServerAddress
                    LoginError.UnknownError -> StringKey.SomethingWentWrong
                }
                postSideEffect(WelcomeSideEffect.LoginFailed(UiText.Resource(message)))
                reduce { state.copy(isLoading = false) }
            },
            // This screen outlives the sign-in, so it mustn't hold on to what was typed.
            ifRight = { reduce { state.copy(isLoading = false, username = "", password = "") } },
        )
    }

    private fun initialState(switchTo: ServerInfo?): WelcomeState =
        if (switchTo == null) {
            WelcomeState()
        } else {
            WelcomeState(
                serverAddress = switchTo.address.removePrefix("https://"),
                server = ServerStatus.Found(switchTo),
                switching = true,
            )
        }
}
