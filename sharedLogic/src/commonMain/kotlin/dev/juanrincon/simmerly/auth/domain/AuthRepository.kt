package dev.juanrincon.simmerly.auth.domain

import arrow.core.Either
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    fun observeAuthState(): Flow<AuthState>
    suspend fun login(
        serverAddress: String,
        username: String,
        password: String
    ): Either<LoginError, Unit>

    suspend fun login(serverAddress: String, apiKey: String): Either<LoginError, Unit>

    /** Asks the server at [address] who it is and how it signs people in. */
    suspend fun checkServer(address: String): Either<LoginError, ServerInfo>

    /**
     * Starts a single sign-on with [server], which must offer one, and returns the page to open in
     * the browser. The request is persisted, so it can be finished after the process dies.
     */
    suspend fun beginSso(server: ServerInfo, redirectUri: String): String

    /** The server of the single sign-on still waiting for its callback, if any. */
    suspend fun pendingSsoServer(): ServerInfo?

    /** Finishes the pending single sign-on with the URL the provider redirected to. */
    suspend fun completeSso(callbackUrl: String): Either<SsoError, Unit>

    suspend fun logout()
}