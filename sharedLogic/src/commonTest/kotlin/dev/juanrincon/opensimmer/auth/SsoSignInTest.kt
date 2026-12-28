package dev.juanrincon.opensimmer.auth

import dev.juanrincon.opensimmer.auth.domain.ServerSwitch
import arrow.core.left
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.data.DefaultAuthRepository
import dev.juanrincon.opensimmer.auth.data.codeChallenge
import dev.juanrincon.opensimmer.auth.data.network.AuthNetworkClient
import dev.juanrincon.opensimmer.auth.domain.LoginError
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.auth.domain.SsoError
import dev.juanrincon.opensimmer.core.FakeLocalDataCleaner
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test

private const val ADDRESS = "https://mealie.example.com"
private const val REDIRECT = "opensimmer://oauth/callback"
private const val ABOUT =
    """{"version":"v3.31.0","enableOidc":true,"oidcProviderName":"Pocket ID","allowPasswordLogin":false}"""
private const val CONFIG =
    """{"authorization_endpoint":"https://id.example.com/authorize","client_id":"abc","scope":"openid email profile"}"""
private const val TOKEN = """{"access_token":"sso-token","token_type":"bearer","expires_in":172800}"""

class SsoSignInTest {

    private val session = FakeSessionDataStore()
    private val pending = FakePendingSsoStore()
    private val cleaner = FakeLocalDataCleaner()
    private val requests = mutableListOf<HttpRequestData>()

    private fun repository(
        about: String = ABOUT,
        aboutStatus: HttpStatusCode = HttpStatusCode.OK,
        configStatus: HttpStatusCode = HttpStatusCode.OK,
        tokenStatus: HttpStatusCode = HttpStatusCode.OK,
        selfStatus: HttpStatusCode = HttpStatusCode.OK,
        switch: ServerSwitch = ServerSwitch(),
    ): DefaultAuthRepository {
        val engine = MockEngine { request ->
            requests += request
            val [body, status] = when (request.url.encodedPath) {
                "/api/app/about" -> about to aboutStatus
                "/api/auth/oauth/native/config" -> CONFIG to configStatus
                "/api/users/self" -> "{}" to selfStatus
                else -> TOKEN to tokenStatus
            }
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
        return DefaultAuthRepository(session, AuthNetworkClient(client), cleaner, pending, switch)
    }

    private suspend fun DefaultAuthRepository.begin(): Url =
        Url(beginSso(checkServer(ADDRESS).getOrNull()!!, REDIRECT))

    @Test
    fun serverCheckReportsSingleSignOn() = runTest {
        val info = repository().checkServer(ADDRESS).getOrNull()!!

        assertThat(info.version).isEqualTo("3.31.0")
        assertThat(info.passwordLoginAllowed).isEqualTo(false)
        assertThat(info.sso?.name).isEqualTo("Pocket ID")
    }

    @Test
    fun serverWithoutOidcIsNotAskedForItsConfig() = runTest {
        val info = repository(about = """{"version":"v3.31.0"}""").checkServer(ADDRESS).getOrNull()!!

        assertThat(info.sso).isNull()
        assertThat(info.passwordLoginAllowed).isTrue()
        assertThat(requests.size).isEqualTo(1)
    }

    @Test
    fun serverWhoseNativeConfigIsMissingOffersNoSingleSignOn() = runTest {
        val info = repository(configStatus = HttpStatusCode.NotFound).checkServer(ADDRESS).getOrNull()!!

        assertThat(info.sso).isNull()
    }

    @Test
    fun serverThatDoesNotAnswerLikeMealieIsUnreachable() = runTest {
        val result = repository(aboutStatus = HttpStatusCode.NotFound).checkServer(ADDRESS)

        assertThat(result).isEqualTo(LoginError.UnresolvedAddress.left())
    }

    @Test
    fun aSignOnStartedToSwitchServersComesBackAfterTheProcessDies() = runTest {
        val switch = ServerSwitch()
        val server = repository().checkServer(ADDRESS).getOrNull()!!
        switch.begin(server)
        DefaultAuthRepository(session, AuthNetworkClient(HttpClient(MockEngine { respond("") })), cleaner, pending, switch)
            .beginSso(server, REDIRECT)
        assertThat(pending.pending!!.switching).isTrue()

        // A new process: nothing in memory, the pending sign-on on disk.
        val restarted = ServerSwitch()
        DefaultAuthRepository(session, AuthNetworkClient(HttpClient(MockEngine { respond("") })), cleaner, pending, restarted)
            .resumeSwitch()

        assertThat(restarted.pending.value).isEqualTo(server)
    }

    @Test
    fun anOrdinarySignOnDoesNotResumeASwitch() = runTest {
        val repo = repository()
        repo.begin()
        val switch = ServerSwitch()
        DefaultAuthRepository(session, AuthNetworkClient(HttpClient(MockEngine { respond("") })), cleaner, pending, switch)
            .resumeSwitch()

        assertThat(switch.pending.value).isNull()
    }

    @Test
    fun codeChallengeMatchesTheRfc7636Example() {
        assertThat(codeChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
            .isEqualTo("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
    }

    @Test
    fun authorizationUrlCarriesThePendingRequest() = runTest {
        val url = repository().begin()
        val stored = pending.pending!!

        assertThat(url.parameters["response_type"]).isEqualTo("code")
        assertThat(url.parameters["client_id"]).isEqualTo("abc")
        assertThat(url.parameters["redirect_uri"]).isEqualTo(REDIRECT)
        assertThat(url.parameters["state"]).isEqualTo(stored.state)
        assertThat(url.parameters["nonce"]).isEqualTo(stored.nonce)
        assertThat(url.parameters["code_challenge"]).isEqualTo(codeChallenge(stored.codeVerifier))
        assertThat(url.parameters["code_challenge_method"]).isEqualTo("S256")
    }

    @Test
    fun matchingCallbackStartsTheSession() = runTest {
        val repo = repository()
        val state = repo.begin().parameters["state"]
        val verifier = pending.pending!!.codeVerifier

        val result = repo.completeSso("$REDIRECT?code=the-code&state=$state")

        assertThat(result.isRight()).isTrue()
        assertThat(session.token).isEqualTo("sso-token")
        assertThat(session.serverAddress).isEqualTo(ADDRESS)
        assertThat(session.refreshAt).isNotNull()
        assertThat(cleaner.clearCount).isEqualTo(1)
        assertThat(pending.pending).isNull()
        val [exchange, check] = requests.takeLast(2)
        assertThat(check.url.encodedPath).isEqualTo("/api/users/self")
        assertThat(check.headers[HttpHeaders.Authorization]).isEqualTo("Bearer sso-token")
        val sent = (exchange.body as TextContent).text
        assertThat(sent).contains("\"code_verifier\":\"$verifier\"")
    }

    @Test
    fun callbackWithAnotherStateIsIgnoredAndTheRequestKept() = runTest {
        val repo = repository()
        repo.begin()

        val result = repo.completeSso("$REDIRECT?code=forged&state=someone-else")

        assertThat(result).isEqualTo(SsoError.Ignored.left())
        assertThat(pending.pending).isNotNull()
        assertThat(session.token).isNull()
    }

    @Test
    fun errorCallbackFails() = runTest {
        val repo = repository()
        val state = repo.begin().parameters["state"]

        val result = repo.completeSso("$REDIRECT?error=access_denied&state=$state")

        assertThat(result).isEqualTo(SsoError.Failed.left())
        assertThat(pending.pending).isNull()
    }

    @Test
    fun rejectedCodeFailsWithoutASession() = runTest {
        val repo = repository(tokenStatus = HttpStatusCode.Unauthorized)
        val state = repo.begin().parameters["state"]

        val result = repo.completeSso("$REDIRECT?code=bad&state=$state")

        assertThat(result).isEqualTo(SsoError.Failed.left())
        assertThat(session.token).isNull()
        assertThat(cleaner.clearCount).isEqualTo(0)
    }

    @Test
    fun aTokenTheServerThenRefusesKeepsTheSessionItWouldReplace() = runTest {
        session.startSession("https://old.example.com", "old-token", refreshAt = null, method = LoginMethod.Password)
        val switch = ServerSwitch().apply { begin(aServerInfo(ADDRESS)) }
        val repo = repository(selfStatus = HttpStatusCode.Unauthorized, switch = switch)
        val state = repo.begin().parameters["state"]

        val result = repo.completeSso("$REDIRECT?code=the-code&state=$state")

        assertThat(result).isEqualTo(SsoError.Failed.left())
        assertThat(session.token).isEqualTo("old-token")
        assertThat(requests.none { it.url.encodedPath == "/api/auth/logout" }).isTrue()
        assertThat(cleaner.clearCount).isEqualTo(0)
        assertThat(switch.pending.value).isNotNull()
    }
}
