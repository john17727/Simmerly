package dev.juanrincon.opensimmer.auth

import arrow.core.Either
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.auth.data.DefaultAuthRepository
import dev.juanrincon.opensimmer.auth.data.network.AuthNetworkClient
import dev.juanrincon.opensimmer.auth.domain.LoginError
import dev.juanrincon.opensimmer.auth.domain.LoginMethod
import dev.juanrincon.opensimmer.auth.domain.ServerSwitch
import dev.juanrincon.opensimmer.core.FakeLocalDataCleaner
import dev.juanrincon.opensimmer.core.data.remote.utils.dynamic_base_url_ktor_plugin.BaseUrlOverride
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test

private const val OLD = "https://old.example.com"
private const val NEW = "https://new.example.com"
private const val TOKEN = """{"access_token":"new-token","token_type":"bearer"}"""

/** Ending a session on its server, and replacing a live one when switching servers. */
class ServerSessionTest {

    private val session = FakeSessionDataStore()
    private val cleaner = FakeLocalDataCleaner()
    private val serverSwitch = ServerSwitch()

    /** Each request as "METHOD host/path Authorization". */
    private val calls = mutableListOf<String>()

    private fun repository(
        logoutStatus: HttpStatusCode = HttpStatusCode.OK,
        tokenStatus: HttpStatusCode = HttpStatusCode.OK,
        selfStatus: HttpStatusCode = HttpStatusCode.OK,
    ): DefaultAuthRepository {
        val engine = MockEngine { request ->
            // The real client sends each call to the server it names; this one records which.
            val host = request.attributes.getOrNull(BaseUrlOverride)?.substringAfter("://")
            calls += "${request.method.value} $host${request.url.encodedPath} " +
                request.headers[HttpHeaders.Authorization].orEmpty()
            val status = when (request.url.encodedPath) {
                "/api/auth/logout" -> logoutStatus
                "/api/auth/token" -> tokenStatus
                "/api/users/self" -> selfStatus
                else -> HttpStatusCode.OK
            }
            respond(TOKEN, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
        return DefaultAuthRepository(session, AuthNetworkClient(client), cleaner, FakePendingSsoStore(), serverSwitch)
    }

    private suspend fun signedIn(method: LoginMethod, token: String = "old-token") {
        session.startSession(OLD, token, refreshAt = null, method = method)
    }

    // region sign-out

    @Test
    fun signOutEndsThePasswordSessionOnTheServer() = runTest {
        signedIn(LoginMethod.Password)
        repository().logout()

        assertThat(calls).containsExactly("POST old.example.com/api/auth/logout Bearer old-token")
        assertThat(session.token).isNull()
        assertThat(cleaner.clearCount).isEqualTo(1)
    }

    @Test
    fun signOutLeavesAnApiTokenAlone() = runTest {
        signedIn(LoginMethod.ApiToken)
        repository().logout()

        assertThat(calls).isEmpty()
        assertThat(session.token).isNull()
        assertThat(cleaner.clearCount).isEqualTo(1)
    }

    @Test
    fun signOutStillWipesWhenTheServerRefuses() = runTest {
        signedIn(LoginMethod.Sso)
        repository(logoutStatus = HttpStatusCode.InternalServerError).logout()

        assertThat(session.token).isNull()
        assertThat(session.loginMethod).isNull()
        assertThat(cleaner.clearCount).isEqualTo(1)
    }

    @Test
    fun signOutCancelsASwitchInProgress() = runTest {
        signedIn(LoginMethod.Password)
        serverSwitch.begin(aServerInfo(NEW))
        repository().logout()

        assertThat(serverSwitch.pending.value).isNull()
        assertThat(serverSwitch.completed.value).isEqualTo(0)
    }

    // endregion

    // region API token sign-in

    @Test
    fun anApiTokenIsCheckedOnItsServerBeforeSigningIn() = runTest {
        val result = repository().login(NEW, "my-token")

        assertThat(result.isRight()).isTrue()
        assertThat(calls).containsExactly("GET new.example.com/api/users/self Bearer my-token")
        assertThat(session.loginMethod).isEqualTo(LoginMethod.ApiToken)
    }

    @Test
    fun aRejectedApiTokenDoesNotSignIn() = runTest {
        val result = repository(selfStatus = HttpStatusCode.Unauthorized).login(NEW, "bad-token")

        assertThat(result).isEqualTo(Either.Left(LoginError.InvalidCredentials))
        assertThat(session.token).isNull()
        assertThat(cleaner.clearCount).isEqualTo(0)
    }

    // endregion

    // region switching servers

    @Test
    fun aSwitchReplacesTheOldSessionOnceTheNewSignInSucceeds() = runTest {
        signedIn(LoginMethod.Password)
        session.userId = "old-user"
        serverSwitch.begin(aServerInfo(NEW))

        repository().login(NEW, "user", "pass")

        assertThat(calls).containsExactly(
            "POST new.example.com/api/auth/token ",
            "GET new.example.com/api/users/self Bearer new-token",
            "POST old.example.com/api/auth/logout Bearer old-token",
        )
        assertThat(session.serverAddress).isEqualTo(NEW)
        assertThat(session.token).isEqualTo("new-token")
        assertThat(session.userId).isNull()
        assertThat(session.loginMethod).isEqualTo(LoginMethod.Password)
        assertThat(cleaner.clearCount).isEqualTo(1)
        assertThat(serverSwitch.pending.value).isNull()
        assertThat(serverSwitch.completed.value).isEqualTo(1)
    }

    @Test
    fun aFailedSignInKeepsTheOldSession() = runTest {
        signedIn(LoginMethod.Password)
        serverSwitch.begin(aServerInfo(NEW))

        repository(tokenStatus = HttpStatusCode.Unauthorized).login(NEW, "user", "wrong")

        assertThat(session.serverAddress).isEqualTo(OLD)
        assertThat(session.token).isEqualTo("old-token")
        assertThat(cleaner.clearCount).isEqualTo(0)
        assertThat(serverSwitch.pending.value).isEqualTo(aServerInfo(NEW))
        assertThat(serverSwitch.completed.value).isEqualTo(0)
    }

    @Test
    fun aTokenTheServerThenRefusesKeepsTheOldSessionAndDoesNotBlameThePassword() = runTest {
        signedIn(LoginMethod.Password)
        serverSwitch.begin(aServerInfo(NEW))

        val result = repository(selfStatus = HttpStatusCode.Unauthorized).login(NEW, "user", "pass")

        assertThat(result.leftOrNull()).isEqualTo(LoginError.UnknownError)
        assertThat(session.token).isEqualTo("old-token")
        assertThat(cleaner.clearCount).isEqualTo(0)
    }

    @Test
    fun theOldTokenNeverReachesTheNewServer() = runTest {
        signedIn(LoginMethod.Password)
        serverSwitch.begin(aServerInfo(NEW))

        repository().login(NEW, "new-api-token")

        val toNewServer = calls.filter { it.contains("new.example.com") }
        assertThat(toNewServer).containsExactly("GET new.example.com/api/users/self Bearer new-api-token")
    }

    @Test
    fun aSignInWithoutASwitchDoesNotCallTheOldServer() = runTest {
        repository().login(NEW, "user", "pass")

        assertThat(calls).containsExactly(
            "POST new.example.com/api/auth/token ",
            "GET new.example.com/api/users/self Bearer new-token",
        )
        assertThat(serverSwitch.completed.value).isEqualTo(0)
    }

    // endregion
}
