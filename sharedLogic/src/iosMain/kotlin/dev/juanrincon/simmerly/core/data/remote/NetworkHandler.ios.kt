package dev.juanrincon.simmerly.core.data.remote

import app.tracktion.core.domain.util.DataError

actual fun <E> mapPlatformException(e: Exception): DataError.NetworkError<E> =
    DataError.NetworkError.Unknown