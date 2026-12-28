package dev.juanrincon.opensimmer.server.data

import arrow.core.Either
import arrow.core.raise.either
import dev.juanrincon.opensimmer.server.data.remote.ServerMaintenanceClient
import dev.juanrincon.opensimmer.server.domain.BackupFile
import dev.juanrincon.opensimmer.server.domain.Cleanable
import dev.juanrincon.opensimmer.server.domain.CleanTarget
import dev.juanrincon.opensimmer.server.domain.ServerActionError
import dev.juanrincon.opensimmer.server.domain.ServerMaintenanceRepository
import dev.juanrincon.opensimmer.server.domain.StorageReport
import dev.juanrincon.opensimmer.server.domain.StorageUsage
import dev.juanrincon.opensimmer.server.domain.parseServerSize
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.io.RawSink
import kotlinx.io.RawSource

internal class DefaultServerMaintenanceRepository(
    private val client: ServerMaintenanceClient,
) : ServerMaintenanceRepository {

    override suspend fun storage(): Either<ServerActionError, StorageReport> = coroutineScope {
        val sizes = async { client.storage() }
        val summary = async { client.summary() }
        either {
            val usage = sizes.await().bind()
            val cleanable = summary.await().bind()
            StorageReport(
                usage = StorageUsage(
                    recipes = parseServerSize(usage.recipesDirSize),
                    backups = parseServerSize(usage.backupsDirSize),
                    groups = parseServerSize(usage.groupsDirSize),
                    temp = parseServerSize(usage.tempDirSize),
                    users = parseServerSize(usage.userDirSize),
                ),
                cleanable = Cleanable(images = cleanable.cleanableImages, folders = cleanable.cleanableDirs),
            )
        }
    }

    override suspend fun clean(target: CleanTarget): Either<ServerActionError, Unit> = client.clean(
        when (target) {
            CleanTarget.Images -> "images"
            CleanTarget.RecipeFolders -> "recipe-folders"
            CleanTarget.Temp -> "temp"
        }
    )

    override suspend fun backups(): Either<ServerActionError, List<BackupFile>> =
        client.backups().map { all ->
            all.imports
                .map { BackupFile(name = it.name, date = parseBackupDate(it.date), size = parseServerSize(it.size)) }
                .sortedWith(compareByDescending<BackupFile> { it.date }.thenByDescending { it.name })
        }

    override suspend fun createBackup(): Either<ServerActionError, BackupFile?> = either {
        // Mealie doesn't say what it named the new file, so compare the list before and after.
        val before = backups().bind().mapTo(mutableSetOf()) { it.name }
        client.createBackup().bind()
        backups().bind().firstOrNull { it.name !in before }
    }

    override suspend fun deleteBackup(name: String): Either<ServerActionError, Unit> = client.deleteBackup(name)

    override suspend fun restoreBackup(name: String): Either<ServerActionError, Unit> = client.restoreBackup(name)

    override suspend fun downloadBackup(name: String, sink: RawSink): Either<ServerActionError, Unit> =
        client.download(name, sink)

    override suspend fun uploadBackup(
        fileName: String,
        size: Long?,
        open: () -> RawSource,
    ): Either<ServerActionError, Unit> = client.upload(fileName, size, open)
}
