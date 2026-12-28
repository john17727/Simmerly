package dev.juanrincon.opensimmer.auth.data

import dev.juanrincon.opensimmer.auth.domain.OAuthRedirectReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/**
 * Desktop has no URL scheme to be called back on, so it listens on the loopback interface for the
 * one request the browser makes after signing in (RFC 8252 §7.3).
 */
internal class LoopbackRedirectReceiver(private val timeout: Duration = 5.minutes) : OAuthRedirectReceiver {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val channel = Channel<String?>(Channel.CONFLATED)

    @Volatile
    private var server: ServerSocket? = null

    override val callbacks: Flow<String?> = channel.receiveAsFlow()

    override suspend fun start(): String = withContext(Dispatchers.IO) {
        stop()
        val socket = ServerSocket(0, BACKLOG, InetAddress.getByName(HOST))
        server = socket
        val origin = "http://$HOST:${socket.localPort}"
        scope.launch { listen(socket, origin) }
        "$origin$PATH"
    }

    override fun deliver(callbackUrl: String) {
        channel.trySend(callbackUrl)
    }

    override fun stop() {
        val socket = server ?: return
        server = null
        runCatching { socket.close() }
    }

    private fun listen(socket: ServerSocket, origin: String) {
        val deadline = TimeSource.Monotonic.markNow() + timeout
        try {
            while (!socket.isClosed) {
                val remaining = -deadline.elapsedNow()
                if (!remaining.isPositive()) throw SocketTimeoutException()
                socket.soTimeout = remaining.inWholeMilliseconds.coerceAtLeast(1).toInt()
                val target = socket.accept().use(::answer) ?: continue
                deliver("$origin$target")
                break
            }
        } catch (_: SocketTimeoutException) {
            if (server === socket) channel.trySend(null)
        } catch (_: IOException) {
            // Closed by stop().
        } finally {
            runCatching { socket.close() }
        }
    }

    /** Replies to one request and returns its target when it is the callback. */
    private fun answer(client: Socket): String? = try {
        client.soTimeout = READ_TIMEOUT_MILLIS
        val target = client.getInputStream().bufferedReader().readLine()
            ?.split(' ')
            ?.getOrNull(1)
            ?.takeIf { it == PATH || it.startsWith("$PATH?") }
        val status = if (target != null) "200 OK" else "404 Not Found"
        val body = if (target != null) DONE_PAGE else ""
        client.getOutputStream().apply {
            write(
                ("HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\n" +
                    "Content-Length: ${body.encodeToByteArray().size}\r\nConnection: close\r\n\r\n$body")
                    .encodeToByteArray()
            )
            flush()
        }
        target
    } catch (_: IOException) {
        // A browser's spare connection that never sends anything must not end the wait.
        null
    }

    private companion object {
        const val HOST = "127.0.0.1"
        const val PATH = "/callback"
        const val BACKLOG = 4
        const val READ_TIMEOUT_MILLIS = 3_000
        const val DONE_PAGE = "<!doctype html><title>OpenSimmer</title>" +
            "<body style=\"font-family: sans-serif; text-align: center; margin-top: 20vh\">" +
            "<h1>Return to OpenSimmer</h1><p>You can close this tab.</p></body>"
    }
}
