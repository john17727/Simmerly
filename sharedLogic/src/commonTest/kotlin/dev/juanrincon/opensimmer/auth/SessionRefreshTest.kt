package dev.juanrincon.opensimmer.auth

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import dev.juanrincon.opensimmer.core.data.remote.createAuthenticatedHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class SessionRefreshTest {

    private val session = FakeSessionDataStore().apply {
        serverAddress = "https://mealie.example.com"
        token = "old"
    }
    private val calls = mutableListOf<Triple<HttpMethod, String, String?>>()
    private var expired = 0

    private fun client(
        refreshStatus: HttpStatusCode = HttpStatusCode.OK,
        acceptedToken: String? = null,
    ) = createAuthenticatedHttpClient(
        engine = MockEngine { request ->
            val path = request.url.encodedPath
            val authorization = request.headers[HttpHeaders.Authorization]
            calls += Triple(request.method, path, authorization)
            val json = headersOf(HttpHeaders.ContentType, "application/json")
            when {
                path == "/api/auth/refresh" -> respond(
                    """{"access_token":"new","token_type":"bearer","expires_in":172800}""",
                    refreshStatus,
                    json,
                )

                acceptedToken != null && authorization != "Bearer $acceptedToken" -> respond(
                    "",
                    HttpStatusCode.Unauthorized,
                    headersOf(HttpHeaders.WWWAuthenticate, "Bearer"),
                )

                else -> respond("{}", HttpStatusCode.OK, json)
            }
        },
        sessionDatastore = session,
        onSessionExpired = { expired++ },
    )

    @Test
    fun tokenPastItsRefreshTimeIsRefreshedWithPostBeforeTheRequest() = runTest {
        session.refreshAt = 1

        client().get("/api/recipes")

        assertThat(calls).containsExactly(
            Triple(HttpMethod.Post, "/api/auth/refresh", "Bearer old"),
            Triple(HttpMethod.Get, "/api/recipes", "Bearer new"),
        )
        assertThat(session.token).isEqualTo("new")
    }

    @Test
    fun tokenWithNoKnownLifetimeIsNotRefreshed() = runTest {
        client().get("/api/recipes")

        assertThat(calls.filter { it.second == "/api/auth/refresh" }).isEmpty()
    }

    @Test
    fun failedEarlyRefreshKeepsTheSession() = runTest {
        session.refreshAt = 1

        client(refreshStatus = HttpStatusCode.BadGateway).get("/api/recipes")

        assertThat(session.token).isEqualTo("old")
        assertThat(expired).isEqualTo(0)
    }

    @Test
    fun rejectedTokenIsRefreshedAndTheRequestRetried() = runTest {
        val response = client(acceptedToken = "new").get("/api/recipes")

        assertThat(response.status).isEqualTo(HttpStatusCode.OK)
        assertThat(session.token).isEqualTo("new")
    }

    @Test
    fun rejectedRefreshSignsOutAndDropsTheCache() = runTest {
        client(refreshStatus = HttpStatusCode.Unauthorized, acceptedToken = "never").get("/api/recipes")

        assertThat(session.token).isNull()
        assertThat(expired).isEqualTo(1)
    }

    @Test
    fun rejectedTokenStoredWithAControlCharacterStillSignsOut() = runTest {
        session.token = "old\n"

        client(refreshStatus = HttpStatusCode.Unauthorized, acceptedToken = "never").get("/api/recipes")

        assertThat(session.token).isNull()
        assertThat(expired).isEqualTo(1)
    }

    @Test
    fun tokenStoredAfterTheFirstRequestIsTheOneSentNext() = runTest {
        val client = client()
        client.get("/api/recipes")

        session.token = "another-account"
        client.get("/api/recipes")

        assertThat(calls.last().third).isEqualTo("Bearer another-account")
    }
}
