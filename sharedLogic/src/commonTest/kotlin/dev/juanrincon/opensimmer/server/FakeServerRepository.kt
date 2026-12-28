package dev.juanrincon.opensimmer.server

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dev.juanrincon.opensimmer.server.domain.AdminDetails
import dev.juanrincon.opensimmer.server.domain.CachedServerDetails
import dev.juanrincon.opensimmer.server.domain.EmailTestFailure
import dev.juanrincon.opensimmer.server.domain.ServerDetails
import dev.juanrincon.opensimmer.server.domain.ServerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Instant

internal class FakeServerRepository : ServerRepository {
    val cached = MutableStateFlow<CachedServerDetails?>(null)

    /** What [refresh] fails with; null means it succeeds and stores [fetched]. */
    var refreshError: DataError.NetworkError<Unit>? = null
    var fetched: ServerDetails = aServerDetails()
    val refreshes = mutableListOf<Boolean>()

    var emailFailure: EmailTestFailure? = null
    val emailsSent = mutableListOf<String>()

    override fun observe(): Flow<CachedServerDetails?> = cached

    override suspend fun refresh(admin: Boolean): Either<DataError.NetworkError<Unit>, Unit> {
        refreshes += admin
        refreshError?.let { return it.left() }
        cached.value = CachedServerDetails(
            fetched.copy(admin = fetched.admin.takeIf { admin }),
            Instant.parse("2026-12-15T09:41:00Z"),
        )
        return Unit.right()
    }

    override suspend fun sendTestEmail(to: String): Either<EmailTestFailure, Unit> {
        emailsSent += to
        return emailFailure?.left() ?: Unit.right()
    }
}

internal fun aServerDetails(
    latest: String? = null,
    emailReady: Boolean = true,
) = ServerDetails(
    version = "3.32.0",
    passwordLogin = true,
    ssoName = "Pocket ID",
    allowSignup = false,
    tokenHours = 48,
    admin = AdminDetails(
        latestVersion = latest,
        upToDate = latest == null,
        emailReady = emailReady,
        baseUrlSet = false,
        ssoReady = true,
        people = 5,
        households = 2,
        groups = 1,
        database = "postgres",
        defaultGroup = "Rincon family",
        defaultHousehold = "Home",
        buildId = "a3f9c21e",
        scraperVersion = "15.8.0",
        storageUsed = "1.2 GB",
        unusedImages = 37,
        backupCount = 4,
        newestBackup = null,
    ),
)
