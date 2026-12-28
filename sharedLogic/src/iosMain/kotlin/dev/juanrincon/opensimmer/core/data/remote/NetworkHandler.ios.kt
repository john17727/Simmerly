package dev.juanrincon.opensimmer.core.data.remote

import app.tracktion.core.domain.util.DataError

@PublishedApi
internal actual fun <E> mapPlatformException(e: Exception): DataError.NetworkError<E> =
    DataError.NetworkError.Unknown