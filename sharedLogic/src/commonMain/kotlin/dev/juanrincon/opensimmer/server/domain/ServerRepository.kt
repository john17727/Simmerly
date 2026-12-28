package dev.juanrincon.opensimmer.server.domain

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** [ServerDetails] with when they were fetched. */
data class CachedServerDetails(val details: ServerDetails, val syncedAt: Instant)

interface ServerRepository {
    /** The details as last fetched; kept so the screen opens offline. */
    fun observe(): Flow<CachedServerDetails?>

    /**
     * Fetches the details. With [admin], also the admin-only health, counts and maintenance
     * summaries; those that fail are left out rather than failing the rest.
     */
    suspend fun refresh(admin: Boolean): Either<DataError.NetworkError<Unit>, Unit>

    /** Asks Mealie to send a test email to [to] with the server's own email settings. */
    suspend fun sendTestEmail(to: String): Either<EmailTestFailure, Unit>
}

sealed interface EmailTestFailure {
    /** Mealie tried and its mail server refused; [message] is Mealie's own, if any. */
    data class Rejected(val message: String?) : EmailTestFailure

    /** The request didn't reach Mealie, or Mealie didn't answer. */
    data object Network : EmailTestFailure
}
