package dev.juanrincon.opensimmer.server.data

import app.tracktion.core.domain.util.DataError
import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import dev.juanrincon.opensimmer.server.data.local.ServerDetailsDao
import dev.juanrincon.opensimmer.server.data.local.ServerDetailsEntity
import dev.juanrincon.opensimmer.server.data.remote.AllBackupsDto
import dev.juanrincon.opensimmer.server.data.remote.MaintenanceSummaryDto
import dev.juanrincon.opensimmer.server.data.remote.ServerAboutDto
import dev.juanrincon.opensimmer.server.data.remote.ServerAdminAboutDto
import dev.juanrincon.opensimmer.server.data.remote.ServerCheckDto
import dev.juanrincon.opensimmer.server.data.remote.ServerNetworkClient
import dev.juanrincon.opensimmer.server.data.remote.ServerStatisticsDto
import dev.juanrincon.opensimmer.server.domain.AdminDetails
import dev.juanrincon.opensimmer.server.domain.CachedServerDetails
import dev.juanrincon.opensimmer.server.domain.EmailTestFailure
import dev.juanrincon.opensimmer.server.domain.ServerDetails
import dev.juanrincon.opensimmer.server.domain.ServerRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Instant

internal class DefaultServerRepository(
    private val dao: ServerDetailsDao,
    private val client: ServerNetworkClient,
    private val clock: Clock = Clock.System,
) : ServerRepository {

    override fun observe(): Flow<CachedServerDetails?> = dao.observe().map { it?.toCached() }

    override suspend fun refresh(admin: Boolean): Either<DataError.NetworkError<Unit>, Unit> = coroutineScope {
        // Every admin call is a nicety on its own: one refused leaves the rest, and keeps what
        // was known before for its own fields.
        val adminAbout = async { if (admin) client.adminAbout().getOrNull() else null }
        val check = async { if (admin) client.check().getOrNull() else null }
        val statistics = async { if (admin) client.statistics().getOrNull() else null }
        val maintenance = async { if (admin) client.maintenance().getOrNull() else null }
        val backups = async { if (admin) client.backups().getOrNull() else null }
        either {
            val about = client.about().bind()
            val previous = dao.get()?.toCached()?.details?.admin
            val details = about.toDomain(
                admin = if (!admin) {
                    null
                } else {
                    adminDetails(
                        about = about,
                        adminAbout = adminAbout.await(),
                        check = check.await(),
                        statistics = statistics.await(),
                        maintenance = maintenance.await(),
                        backups = backups.await(),
                        previous = previous,
                    )
                },
            )
            dao.upsert(ServerDetailsEntity(detailsJson = json.encodeToString(details), syncedAt = clock.now().toEpochMilliseconds()))
        }
    }

    override suspend fun sendTestEmail(to: String): Either<EmailTestFailure, Unit> =
        client.sendTestEmail(to.trim()).fold(
            ifLeft = { EmailTestFailure.Network.left() },
            ifRight = { result ->
                if (result.success) Unit.right()
                else EmailTestFailure.Rejected(result.error?.takeIf { it.isNotBlank() }).left()
            },
        )

    private fun ServerDetailsEntity.toCached(): CachedServerDetails? =
        runCatching { json.decodeFromString<ServerDetails>(detailsJson) }.getOrNull()
            ?.let { CachedServerDetails(it, Instant.fromEpochMilliseconds(syncedAt)) }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}

private fun ServerAboutDto.toDomain(admin: AdminDetails?) = ServerDetails(
    version = version.trimStart('v'),
    passwordLogin = allowPasswordLogin,
    ssoName = oidcProviderName.takeIf { enableOidc && it.isNotBlank() },
    allowSignup = allowSignup,
    tokenHours = tokenTime?.takeIf { it > 0 },
    admin = admin,
)

private fun adminDetails(
    about: ServerAboutDto,
    adminAbout: ServerAdminAboutDto?,
    check: ServerCheckDto?,
    statistics: ServerStatisticsDto?,
    maintenance: MaintenanceSummaryDto?,
    backups: AllBackupsDto?,
    previous: AdminDetails?,
): AdminDetails {
    val latest = adminAbout?.versionLatest?.trimStart('v')?.takeIf { it.isNotBlank() }
    return AdminDetails(
        latestVersion = if (adminAbout != null) latest else previous?.latestVersion,
        upToDate = check?.isUpToDate ?: previous?.upToDate ?: true,
        emailReady = check?.emailReady ?: previous?.emailReady ?: false,
        baseUrlSet = check?.baseUrlSet ?: previous?.baseUrlSet ?: true,
        ssoReady = if (!about.enableOidc) null else check?.oidcReady ?: previous?.ssoReady,
        people = statistics?.totalUsers ?: previous?.people,
        households = statistics?.totalHouseholds ?: previous?.households,
        groups = statistics?.totalGroups ?: previous?.groups,
        database = adminAbout?.dbType?.takeIf { it.isNotBlank() } ?: previous?.database,
        defaultGroup = adminAbout?.defaultGroup?.takeIf { it.isNotBlank() } ?: previous?.defaultGroup,
        defaultHousehold = adminAbout?.defaultHousehold?.takeIf { it.isNotBlank() } ?: previous?.defaultHousehold,
        buildId = adminAbout?.buildId?.takeIf { it.isNotBlank() } ?: previous?.buildId,
        scraperVersion = adminAbout?.recipeScraperVersion?.takeIf { it.isNotBlank() } ?: previous?.scraperVersion,
        storageUsed = maintenance?.dataDirSize?.takeIf { it.isNotBlank() } ?: previous?.storageUsed,
        unusedImages = maintenance?.cleanableImages ?: previous?.unusedImages,
        backupCount = backups?.imports?.size ?: previous?.backupCount,
        newestBackup = if (backups != null) {
            backups.imports.mapNotNull { parseBackupDate(it.date) }.maxOrNull()
        } else {
            previous?.newestBackup
        },
    )
}

/** Mealie's backup times are its local time, e.g. `2026-12-14T03:00:00.123456`. */
internal fun parseBackupDate(raw: String): LocalDateTime? =
    runCatching { LocalDateTime.parse(raw.trim().replace(' ', 'T').take(19)) }.getOrNull()
