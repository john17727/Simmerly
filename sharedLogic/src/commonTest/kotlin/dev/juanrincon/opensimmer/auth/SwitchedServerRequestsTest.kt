package dev.juanrincon.opensimmer.auth

import assertk.assertThat
import assertk.assertions.containsExactly
import dev.juanrincon.opensimmer.core.data.remote.createAuthenticatedHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

/** The authenticated client lives for the whole process, so it has to follow a server switch. */
class SwitchedServerRequestsTest {

    @Test
    fun afterASwitchRequestsGoToTheNewServerWithTheNewToken() = runTest {
        val session = FakeSessionDataStore().apply {
            serverAddress = "https://old.example.com"
            token = "old-token"
        }
        val seen = mutableListOf<Pair<String, String?>>()
        val client = createAuthenticatedHttpClient(
            engine = MockEngine { request ->
                seen += request.url.host to request.headers[HttpHeaders.Authorization]
                respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            },
            sessionDatastore = session,
        )

        client.get("/api/users/self")
        session.serverAddress = "https://new.example.com"
        session.token = "new-token"
        client.get("/api/users/self")

        assertThat(seen).containsExactly(
            "old.example.com" to "Bearer old-token",
            "new.example.com" to "Bearer new-token",
        )
    }
}
