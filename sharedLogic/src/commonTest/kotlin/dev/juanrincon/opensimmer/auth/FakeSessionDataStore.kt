package dev.juanrincon.opensimmer.auth

import dev.juanrincon.opensimmer.auth.domain.AuthState
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSessionDataStore : SessionDataStore {
    private val serverAddressFlow = MutableStateFlow<String?>(null)
    private val authStateFlow = MutableStateFlow<AuthState>(AuthState.Loading)

    var serverAddress: String? = null
    var token: String? = null
    var userId: String? = null

    override suspend fun setServerAddress(address: String) {
        serverAddress = address
        serverAddressFlow.value = address
    }

    override suspend fun getServerAddress(): String? = serverAddress

    override fun observeServerAddress(): Flow<String?> = serverAddressFlow

    override suspend fun getToken(): String? = token

    var refreshAt: Long? = null

    override suspend fun getTokenRefreshAt(): Long? = refreshAt

    override suspend fun setToken(token: String, refreshAt: Long?) {
        this.token = token
        this.refreshAt = refreshAt
        authStateFlow.value = AuthState.Authenticated
    }

    var loginMethod: LoginMethod? = null

    override suspend fun startSession(address: String, token: String, refreshAt: Long?, method: LoginMethod) {
        setServerAddress(address)
        userId = null
        loginMethod = method
        setToken(token, refreshAt)
    }

    override suspend fun getLoginMethod(): LoginMethod? = loginMethod

    override fun isAuthenticated(): Flow<AuthState> = authStateFlow

    override suspend fun getUserId(): String? = userId

    override suspend fun setUserId(id: String) {
        userId = id
    }

    override suspend fun clear() {
        serverAddress = null
        token = null
        refreshAt = null
        userId = null
        loginMethod = null
        serverAddressFlow.value = null
        authStateFlow.value = AuthState.Unauthenticated
    }

    fun emitAuthState(state: AuthState) {
        authStateFlow.value = state
    }
}
