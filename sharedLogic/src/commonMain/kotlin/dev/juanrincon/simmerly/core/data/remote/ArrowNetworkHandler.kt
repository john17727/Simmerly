package dev.juanrincon.simmerly.core.data.remote

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import io.ktor.client.call.body
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.HttpResponse
import io.ktor.serialization.ContentConvertException
import io.ktor.util.network.UnresolvedAddressException
import kotlinx.serialization.SerializationException

@PublishedApi
internal expect fun <E> mapPlatformException(e: Exception): DataError.NetworkError<E>

/**
 * Runs [call], maps transport-level exceptions and non-2xx statuses onto [DataError.NetworkError],
 * and returns the raw 2xx [HttpResponse] otherwise — shared by [arrowNetworkHandler] (which decodes
 * a body from it) and [arrowNetworkHandlerNoContent] (which doesn't), so the two can't drift.
 */
@PublishedApi
internal suspend inline fun <reified E> Raise<DataError.NetworkError<E>>.executeRequest(
    call: () -> HttpResponse
): HttpResponse {
    val response = executeTransport(call)

    return when (response.status.value) {
        in 200..299 -> response
        400 -> raise(DataError.NetworkError.BadRequest(response.body<E>()))
        401 -> raise(DataError.NetworkError.Unauthorized)
        409 -> raise(DataError.NetworkError.Conflict)
        408 -> raise(DataError.NetworkError.RequestTimeout)
        413 -> raise(DataError.NetworkError.PayloadTooLarge)
        in 500..599 -> raise(DataError.NetworkError.ServerError)
        else -> raise(DataError.NetworkError.Unknown)
    }
}

/**
 * Runs [call] and maps only transport-level exceptions: whatever status the server answered with
 * is returned as is, for callers that need the status and body of a failed request.
 */
@PublishedApi
internal suspend inline fun <E> Raise<DataError.NetworkError<E>>.executeTransport(
    call: () -> HttpResponse
): HttpResponse =
    Either.catch { call() }.mapLeft { e -> raise(mapTransportException(e)) }.bind()

/** The [DataError.NetworkError] for an exception a request threw before any answer came back. */
@PublishedApi
internal fun <E> mapTransportException(e: Throwable): DataError.NetworkError<E> = when (e) {
    is UnresolvedAddressException -> DataError.NetworkError.NoInternet
    is SerializationException -> DataError.NetworkError.Serialization
    is SocketTimeoutException -> DataError.NetworkError.UnresolvedAddress
    is HttpRequestTimeoutException -> DataError.NetworkError.RequestTimeout
    is Exception -> mapPlatformException(e)
    else -> throw e
}

/**
 * Decoding happens after [executeRequest], so its failures are mapped here — Ktor wraps them in
 * [ContentConvertException] rather than throwing a bare [SerializationException].
 */
internal suspend inline fun <reified E, reified D> arrowNetworkHandler(call: () -> HttpResponse): Either<DataError.NetworkError<E>, D> =
    either {
        val response = executeRequest<E>(call)
        try {
            response.body<D>()
        } catch (_: ContentConvertException) {
            raise(DataError.NetworkError.Serialization)
        } catch (_: SerializationException) {
            raise(DataError.NetworkError.Serialization)
        }
    }

/**
 * Like [arrowNetworkHandler], but for endpoints whose success response has no body worth decoding —
 * a 2xx status is the only signal. Never calls `response.body<Unit>()`, so it can't fail on a
 * response that turns out to carry real content despite a spec (or assumption) saying otherwise.
 */
internal suspend inline fun <reified E> arrowNetworkHandlerNoContent(call: () -> HttpResponse): Either<DataError.NetworkError<E>, Unit> =
    either { executeRequest<E>(call) }