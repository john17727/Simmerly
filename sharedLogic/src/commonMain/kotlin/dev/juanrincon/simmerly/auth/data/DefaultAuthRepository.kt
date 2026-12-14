package dev.juanrincon.simmerly.auth.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import arrow.core.right
import dev.juanrincon.simmerly.auth.data.network.AuthNetworkClient
import dev.juanrincon.simmerly.auth.data.network.dto.OidcNativeTokenRequestDto
import dev.juanrincon.simmerly.auth.domain.AuthRepository
import dev.juanrincon.simmerly.auth.domain.AuthState
import dev.juanrincon.simmerly.auth.domain.LoginError
import dev.juanrincon.simmerly.auth.domain.ServerInfo
import dev.juanrincon.simmerly.auth.domain.SsoError
import dev.juanrincon.simmerly.auth.domain.SsoProvider
import dev.juanrincon.simmerly.auth.domain.SessionDataStore
import dev.juanrincon.simmerly.core.domain.LocalDataCleaner
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import kotlinx.coroutines.flow.Flow

private const val DEFAULT_PROVIDER_NAME = "single sign-on"

internal class DefaultAuthRepository(
    val sessionDatastore: SessionDataStore,
    val networkClient: AuthNetworkClient,
    private val localDataCleaner: LocalDataCleaner,
    private val pendingSsoStore: PendingSsoStore,
) : AuthRepository {
    override fun observeAuthState(): Flow<AuthState> = sessionDatastore.isAuthenticated()

    override suspend fun login(
        serverAddress: String,
        username: String,
        password: String
    ): Either<LoginError, Unit> = either {
        // TODO: Validate token by getting user data, potentially get auxiliary data from the server
        val response = networkClient.logIn(serverAddress, username, password)
            .mapLeft { error ->
                when (error) {
                    is DataError.NetworkError.BadRequest<*>,
                    DataError.NetworkError.Unauthorized -> LoginError.InvalidCredentials

                    DataError.NetworkError.ServerError,
                    DataError.NetworkError.NoInternet -> LoginError.NetworkError

                    DataError.NetworkError.RequestTimeout,
                    DataError.NetworkError.UnresolvedAddress -> LoginError.UnresolvedAddress

                    else -> LoginError.UnknownError
                }
            }.bind()
        startSession(serverAddress, response.token, response.expiresIn)
    }

    override suspend fun login(serverAddress: String, apiKey: String): Either<LoginError, Unit> {
        // TODO: Validate API key by getting user data, potentially get auxiliary data from the server
        startSession(serverAddress, apiKey)
        return Unit.right()
    }

    override suspend fun checkServer(address: String): Either<LoginError, ServerInfo> = either {
        val about = networkClient.getAppAbout(address)
            .mapLeft { LoginError.UnresolvedAddress }
            .bind()
        // A server too old for native sign-on, or one that can't reach its provider right now,
        // still takes passwords and tokens, so a failure here only hides the SSO button.
        val config = if (about.enableOidc) networkClient.getOidcNativeConfig(address).getOrNull() else null
        ServerInfo(
            address = address,
            version = about.version.removePrefix("v"),
            passwordLoginAllowed = about.allowPasswordLogin,
            sso = config?.let {
                SsoProvider(
                    name = about.oidcProviderName.ifBlank { DEFAULT_PROVIDER_NAME },
                    authorizationEndpoint = it.authorizationEndpoint,
                    clientId = it.clientId,
                    scope = it.scope,
                )
            },
        )
    }

    override suspend fun beginSso(server: ServerInfo, redirectUri: String): String {
        val provider = requireNotNull(server.sso) { "The server offers no single sign-on" }
        val pending = PendingSso(
            server = server,
            redirectUri = redirectUri,
            codeVerifier = randomUrlSafeString(),
            state = randomUrlSafeString(),
            nonce = randomUrlSafeString(),
        )
        pendingSsoStore.set(pending)
        return URLBuilder(provider.authorizationEndpoint).apply {
            parameters.append("response_type", "code")
            parameters.append("client_id", provider.clientId)
            parameters.append("redirect_uri", redirectUri)
            parameters.append("scope", provider.scope)
            parameters.append("state", pending.state)
            parameters.append("nonce", pending.nonce)
            parameters.append("code_challenge", codeChallenge(pending.codeVerifier))
            parameters.append("code_challenge_method", "S256")
        }.buildString()
    }

    override suspend fun pendingSsoServer(): ServerInfo? = pendingSsoStore.get()?.server

    override suspend fun completeSso(callbackUrl: String): Either<SsoError, Unit> = either {
        val pending = ensureNotNull(pendingSsoStore.get()) { SsoError.Ignored }
        val callback = ensureNotNull(runCatching { Url(callbackUrl) }.getOrNull()) { SsoError.Ignored }
        // Any app or page can open our callback URL; only the state proves it answers our request,
        // and a stray one must not spoil the request that is still waiting.
        ensure(callbackUrl.startsWith(pending.redirectUri)) { SsoError.Ignored }
        ensure(callback.parameters["state"] == pending.state) { SsoError.Ignored }
        pendingSsoStore.clear()

        val code = callback.parameters["code"]
        ensure(callback.parameters["error"] == null && !code.isNullOrBlank()) { SsoError.Failed }
        val response = networkClient.exchangeOidcCode(
            pending.server.address,
            OidcNativeTokenRequestDto(
                code = code,
                codeVerifier = pending.codeVerifier,
                redirectUri = pending.redirectUri,
                nonce = pending.nonce,
            ),
        ).mapLeft { SsoError.Failed }.bind()
        startSession(pending.server.address, response.token, response.expiresIn)
    }

    /**
     * Whatever is cached belongs to whoever was signed in before — possibly another account, or
     * another server — and a session can end without [logout] having run (a token that could not
     * be refreshed because the connection dropped, say). So every new session starts empty, and
     * the data is cleared before the session is stored, so nothing signed-in ever sees it.
     */
    private suspend fun startSession(serverAddress: String, token: String, expiresIn: Long? = null) {
        localDataCleaner.clearAll()
        pendingSsoStore.clear()
        sessionDatastore.setServerAddress(serverAddress)
        sessionDatastore.setToken(token, refreshAtFor(expiresIn))
    }

    override suspend fun logout() {
        // Session first, so the UI leaves the signed-in screens before their data disappears.
        sessionDatastore.clear()
        localDataCleaner.clearAll()
    }
}