package dev.juanrincon.opensimmer.core.data.remote

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEmpty
import dev.juanrincon.opensimmer.auth.FakeSessionDataStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test

/** On the JVM, because this reads what the clients print. */
class HttpLoggingTest {

    private val engine = MockEngine { respond("secret-reply") }
    private val session = FakeSessionDataStore().apply {
        serverAddress = "https://mealie.example.com"
        token = "secret-token"
    }

    /** What is printed while [client] sends one request and reads the reply. */
    private fun printedBy(client: (HttpClientEngine) -> HttpClient): String {
        val out = System.out
        val printed = ByteArrayOutputStream()
        System.setOut(PrintStream(printed, true))
        try {
            runBlocking {
                client(engine).use { it.put("/api/users/password") { setBody("secret-password") }.bodyAsText() }
            }
        } finally {
            System.setOut(out)
        }
        return printed.toString()
    }

    @Test
    fun nothingIsLoggedUnlessAskedFor() {
        assertThat(printedBy { createAuthenticatedHttpClient(it, session) }).isEmpty()
        assertThat(printedBy { createUnauthenticatedHttpClient(it) }).isEmpty()
    }

    @Test
    fun debugBuildsCanLogTraffic() {
        assertThat(printedBy { createAuthenticatedHttpClient(it, session, logTraffic = true) })
            .contains("secret-password")
        assertThat(printedBy { createUnauthenticatedHttpClient(it, logTraffic = true) })
            .contains("/api/users/password")
    }
}
