package dev.juanrincon.opensimmer.auth.domain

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

    /**
     * Brings back a server switch whose single sign-on was still in the browser when the process
     * died, so its callback can finish it. See [ServerSwitch].
     */
    suspend fun resumeSwitch()

    /** How the current session was started, or null for one from before that was recorded. */
    suspend fun loginMethod(): LoginMethod?

    /**
     * Ends the session: tells the server (except for an API token, which only deleting stops),
     * then wipes everything saved on this device for the account. Device settings stay.
     */
    suspend fun logout()
}