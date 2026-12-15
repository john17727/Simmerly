package dev.juanrincon.simmerly.server

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dev.juanrincon.simmerly.server.domain.BackupFile
import dev.juanrincon.simmerly.server.domain.Cleanable
import dev.juanrincon.simmerly.server.domain.CleanTarget
import dev.juanrincon.simmerly.server.domain.ServerActionError
import dev.juanrincon.simmerly.server.domain.ServerMaintenanceRepository
import dev.juanrincon.simmerly.server.domain.StorageReport
import dev.juanrincon.simmerly.server.domain.StorageUsage
import kotlinx.datetime.LocalDateTime
import kotlinx.io.Buffer
import kotlinx.io.RawSink
import kotlinx.io.RawSource

internal const val MB = 1024L * 1024

internal fun aBackup(name: String, day: Int, hour: Int = 18) =
    BackupFile(name = name, date = LocalDateTime(2026, 12, day, hour, 5), size = 48 * MB)

internal fun aReport(images: Int = 37, folders: Int = 5, temp: Long = 12 * MB, recipes: Long = 980 * MB) = StorageReport(
    usage = StorageUsage(recipes = recipes, backups = 186 * MB, groups = 24 * MB, temp = temp, users = 6 * MB),
    cleanable = Cleanable(images = images, folders = folders),
)

/** Every call is recorded in [calls], in order. Nothing here touches a real server. */
internal class FakeServerMaintenanceRepository : ServerMaintenanceRepository {
    val calls = mutableListOf<String>()

    var reports = ArrayDeque(listOf(aReport()))
    var storageError: ServerActionError? = null
    var cleanError: ServerActionError? = null

    var backups = mutableListOf(aBackup("mealie_2026.12.14.zip", 14), aBackup("mealie_2026.12.12.zip", 12))
    var backupsError: ServerActionError? = null
    var createError: ServerActionError? = null
    var restoreError: ServerActionError? = null
    var deleteError: ServerActionError? = null
    var downloadError: ServerActionError? = null
    var uploadError: ServerActionError? = null
    private var made = 0

    /** What a download wrote. */
    val downloaded = Buffer()

    override suspend fun storage(): Either<ServerActionError, StorageReport> {
        calls += "storage"
        storageError?.let { return it.left() }
        return (if (reports.size > 1) reports.removeFirst() else reports.first()).right()
    }

    override suspend fun clean(target: CleanTarget): Either<ServerActionError, Unit> {
        calls += "clean:$target"
        return cleanError?.left() ?: Unit.right()
    }

    override suspend fun backups(): Either<ServerActionError, List<BackupFile>> {
        calls += "backups"
        return backupsError?.left() ?: backups.sortedByDescending { it.date }.right()
    }

    override suspend fun createBackup(): Either<ServerActionError, BackupFile?> {
        calls += "create"
        createError?.let { return it.left() }
        val backup = aBackup("mealie_2026.12.15.$made.zip", 15, hour = 9 + made++)
        backups += backup
        return backup.right()
    }

    override suspend fun deleteBackup(name: String): Either<ServerActionError, Unit> {
        calls += "delete:$name"
        deleteError?.let { return it.left() }
        backups.removeAll { it.name == name }
        return Unit.right()
    }

    override suspend fun restoreBackup(name: String): Either<ServerActionError, Unit> {
        calls += "restore:$name"
        return restoreError?.left() ?: Unit.right()
    }

    override suspend fun downloadBackup(name: String, sink: RawSink): Either<ServerActionError, Unit> {
        calls += "download:$name"
        downloadError?.let { return it.left() }
        val bytes = Buffer().apply { write(name.encodeToByteArray()) }
        sink.write(bytes, bytes.size)
        sink.close()
        return Unit.right()
    }

    override suspend fun uploadBackup(fileName: String, size: Long?, open: () -> RawSource): Either<ServerActionError, Unit> {
        calls += "upload:$fileName"
        uploadError?.let { return it.left() }
        backups += aBackup(fileName, 1)
        return Unit.right()
    }
}
