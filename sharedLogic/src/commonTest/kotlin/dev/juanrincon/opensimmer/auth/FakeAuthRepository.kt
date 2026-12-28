package dev.juanrincon.opensimmer.auth

import arrow.core.Either
import arrow.core.right
import dev.juanrincon.opensimmer.auth.domain.AuthRepository
import dev.juanrincon.opensimmer.auth.domain.AuthState
import dev.juanrincon.opensimmer.auth.domain.LoginError
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.auth.domain.ServerInfo
import dev.juanrincon.opensimmer.auth.domain.SsoError
import dev.juanrincon.opensimmer.auth.domain.SsoProvider
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

fun aServerInfo(
    address: String = "https://server.com",
    sso: Boolean = false,
    passwordLoginAllowed: Boolean = true,
) = ServerInfo(
    address = address,
    version = "3.31.0",
    passwordLoginAllowed = passwordLoginAllowed,
    sso = if (sso) {
        SsoProvider("Pocket ID", "https://id.example.com/authorize", "client", "openid email")
    } else {
        null
    },
)

class FakeAuthRepository : AuthRepository {

    var loginResult: Either<LoginError, Unit> = Unit.right()
    var lastCredentialsLoginCall: Triple<String, String, String>? = null
    var lastApiTokenLoginCall: Pair<String, String>? = null
    var loginCallCount: Int = 0
    var logoutCallCount: Int = 0

    var shouldDelayLogin: Boolean = false
    private val loginGate = Channel<Unit>(capacity = 1)

    private val authStateFlow = MutableStateFlow<AuthState>(AuthState.Unauthenticated)

    override fun observeAuthState(): Flow<AuthState> = authStateFlow

    override suspend fun login(
        serverAddress: String,
        username: String,
        password: String
    ): Either<LoginError, Unit> {
        loginCallCount++
        lastCredentialsLoginCall = Triple(serverAddress, username, password)
        if (shouldDelayLogin) loginGate.receive()
        return loginResult
    }

    override suspend fun login(
        serverAddress: String,
        apiKey: String
    ): Either<LoginError, Unit> {
        loginCallCount++
        lastApiTokenLoginCall = Pair(serverAddress, apiKey)
        if (shouldDelayLogin) loginGate.receive()
        return loginResult
    }

    var serverCheckResult: Either<LoginError, ServerInfo> = aServerInfo().right()
    var checkedAddresses = mutableListOf<String>()
    var shouldDelayCheck: Boolean = false
    private val checkGate = Channel<Unit>(capacity = 1)

    var pendingSso: ServerInfo? = null
    var begunSso: Pair<ServerInfo, String>? = null
    var completedCallbacks = mutableListOf<String>()
    var completeSsoResult: Either<SsoError, Unit> = Unit.right()

    override suspend fun checkServer(address: String): Either<LoginError, ServerInfo> {
        checkedAddresses += address
        if (shouldDelayCheck) checkGate.receive()
        return serverCheckResult.map { it.copy(address = address) }
    }

    override suspend fun beginSso(server: ServerInfo, redirectUri: String): String {
        begunSso = server to redirectUri
        return "https://id.example.com/authorize"
    }

    override suspend fun pendingSsoServer(): ServerInfo? = pendingSso

    override suspend fun completeSso(callbackUrl: String): Either<SsoError, Unit> {
        completedCallbacks += callbackUrl
        return completeSsoResult
    }

    fun releaseCheck() {
        checkGate.trySend(Unit)
    }

    var resumeSwitchCallCount = 0
    var method: LoginMethod? = null
    var shouldDelayLogout: Boolean = false
    private val logoutGate = Channel<Unit>(capacity = 1)

    override suspend fun resumeSwitch() {
        resumeSwitchCallCount++
    }

    override suspend fun loginMethod(): LoginMethod? = method

    override suspend fun logout() {
        logoutCallCount++
        if (shouldDelayLogout) logoutGate.receive()
    }

    fun releaseLogout() {
        logoutGate.trySend(Unit)
    }

    fun releaseLogin() {
        loginGate.trySend(Unit)
    }

    fun emitAuthState(state: AuthState) {
        authStateFlow.value = state
    }
}
