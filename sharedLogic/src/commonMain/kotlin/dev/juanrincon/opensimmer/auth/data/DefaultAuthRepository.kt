package dev.juanrincon.opensimmer.auth.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import dev.juanrincon.opensimmer.auth.data.network.AuthNetworkClient
import dev.juanrincon.opensimmer.auth.data.network.dto.OidcNativeTokenRequestDto
import dev.juanrincon.opensimmer.auth.domain.AuthRepository
import dev.juanrincon.opensimmer.auth.domain.AuthState
import dev.juanrincon.opensimmer.auth.domain.LoginError
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.auth.domain.ServerInfo
import dev.juanrincon.opensimmer.auth.domain.ServerSwitch
import dev.juanrincon.opensimmer.auth.domain.SsoError
import dev.juanrincon.opensimmer.auth.domain.SsoProvider
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.core.domain.LocalDataCleaner
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds


/** How long sign-out waits for the server before going ahead without it. */
private val LOGOUT_TIMEOUT = 3.seconds

internal class DefaultAuthRepository(
    val sessionDatastore: SessionDataStore,
    val networkClient: AuthNetworkClient,
    private val localDataCleaner: LocalDataCleaner,
    private val pendingSsoStore: PendingSsoStore,
    private val serverSwitch: ServerSwitch,
) : AuthRepository {
    override fun observeAuthState(): Flow<AuthState> = sessionDatastore.isAuthenticated()

    override suspend fun login(
        serverAddress: String,
        username: String,
        password: String
    ): Either<LoginError, Unit> = either {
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
        // Tried once before it replaces anything: a proxy that drops the Authorization header, say,
        // would otherwise sign in and then fail on every screen. The password was right, so a
        // refusal here isn't about what was typed.
        networkClient.checkToken(serverAddress, response.token).mapLeft { error ->
            error.toTokenError().takeIf { it != LoginError.InvalidCredentials } ?: LoginError.UnknownError
        }.bind()
        startSession(serverAddress, response.token, LoginMethod.Password, response.expiresIn)
    }

    override suspend fun login(serverAddress: String, apiKey: String): Either<LoginError, Unit> = either {
        // Checked first, so a mistyped token doesn't sign in only to fail on the first screen —
        // and doesn't end the session it would replace when switching servers.
        networkClient.checkToken(serverAddress, apiKey).mapLeft { it.toTokenError() }.bind()
        startSession(serverAddress, apiKey, LoginMethod.ApiToken)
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
                    name = about.oidcProviderName,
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
            switching = serverSwitch.pending.value != null,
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
        // Tried before it replaces anything, as for a password.
        networkClient.checkToken(pending.server.address, response.token).mapLeft { SsoError.Failed }.bind()
        startSession(
            serverAddress = pending.server.address,
            token = response.token,
            method = LoginMethod.Sso,
            expiresIn = response.expiresIn,
            switching = pending.switching,
        )
    }

    override suspend fun resumeSwitch() {
        // The process can die while the browser has the user; the sign-in screen has to come back
        // for the server they are switching to, so its callback can finish the switch.
        val pending = pendingSsoStore.get() ?: return
        if (pending.switching && serverSwitch.pending.value == null) serverSwitch.begin(pending.server)
    }

    override suspend fun loginMethod(): LoginMethod? = sessionDatastore.getLoginMethod()

    /**
     * Whatever is cached belongs to whoever was signed in before — possibly another account, or
     * another server — and a session can end without [logout] having run (a token that could not
     * be refreshed because the connection dropped, say). So every new session starts empty, and
     * the data is cleared before the session is stored, so nothing signed-in ever sees it.
     *
     * A sign-in made to switch servers ([switching]) replaces a session that is still live: that
     * one is ended on its server first, and the new session is written in one go, so the app never
     * looks signed out on the way.
     */
    private suspend fun startSession(
        serverAddress: String,
        token: String,
        method: LoginMethod,
        expiresIn: Long? = null,
        switching: Boolean = serverSwitch.pending.value != null,
    ) {
        if (switching) endServerSession()
        localDataCleaner.clearAll()
        pendingSsoStore.clear()
        sessionDatastore.startSession(serverAddress, token, refreshAtFor(expiresIn), method)
        if (switching) serverSwitch.finish()
    }

    override suspend fun logout() {
        serverSwitch.cancel()
        endServerSession()
        // Session first, so the UI leaves the signed-in screens before their data disappears.
        sessionDatastore.clear()
        localDataCleaner.clearAll()
    }

    /**
     * Tells the server this session is over, as far as it can be told: best effort, and briefly,
     * so a server that is down never keeps anyone signed in. An API token is left alone — it isn't
     * a session, and only deleting it (in Edit profile) stops it working.
     */
    private suspend fun endServerSession() {
        if (sessionDatastore.getLoginMethod() == LoginMethod.ApiToken) return
        val address = sessionDatastore.getServerAddress() ?: return
        val token = sessionDatastore.getToken()?.takeIf { it.isNotBlank() } ?: return
        // Timed on a real clock: the call itself runs on the network's threads.
        withContext(Dispatchers.Default) {
            withTimeoutOrNull(LOGOUT_TIMEOUT) { networkClient.logOut(address, token) }
        }
    }
}

/** Why [AuthNetworkClient.checkToken] failed. */
private fun DataError.NetworkError<Unit>.toTokenError(): LoginError = when (this) {
    DataError.NetworkError.Unauthorized -> LoginError.InvalidCredentials

    DataError.NetworkError.ServerError,
    DataError.NetworkError.NoInternet -> LoginError.NetworkError

    DataError.NetworkError.RequestTimeout,
    DataError.NetworkError.UnresolvedAddress -> LoginError.UnresolvedAddress

    else -> LoginError.UnknownError
}
