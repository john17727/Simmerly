package dev.juanrincon.opensimmer.auth

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.startsWith
import dev.juanrincon.opensimmer.auth.data.LoopbackRedirectReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.net.HttpURLConnection
import java.net.URI
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class LoopbackRedirectReceiverTest {

    private suspend fun status(url: String): Int = withContext(Dispatchers.IO) {
        (URI(url).toURL().openConnection() as HttpURLConnection).responseCode
    }

    @Test
    fun deliversTheCallbackTheBrowserRequests() = runBlocking {
        val receiver = LoopbackRedirectReceiver()
        val redirect = receiver.start()
        assertThat(redirect).startsWith("http://127.0.0.1:")

        assertThat(status(redirect.replace("/callback", "/favicon.ico"))).isEqualTo(404)
        assertThat(status("$redirect?code=abc&state=xyz")).isEqualTo(200)

        assertThat(withTimeout(5.seconds) { receiver.callbacks.first() })
            .isEqualTo("$redirect?code=abc&state=xyz")
    }

    @Test
    fun givesUpAfterItsTimeout() = runBlocking {
        val receiver = LoopbackRedirectReceiver(timeout = 100.milliseconds)
        receiver.start()

        assertThat(withTimeout(5.seconds) { receiver.callbacks.first() }).isNull()
    }
}
