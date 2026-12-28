package dev.juanrincon.opensimmer.server.domain

import arrow.core.Either
import kotlinx.datetime.LocalDateTime
import kotlinx.io.RawSink
import kotlinx.io.RawSource

/** What Mealie's data folder holds, in bytes. Null where Mealie's answer couldn't be read. */
data class StorageUsage(
    val recipes: Long?,
    val backups: Long?,
    val groups: Long?,
    val temp: Long?,
    val users: Long?,
) {
    val total: Long get() = listOfNotNull(recipes, backups, groups, temp, users).sum()
}

/** What Mealie can clean up. */
data class Cleanable(val images: Int, val folders: Int)

data class StorageReport(val usage: StorageUsage, val cleanable: Cleanable)

enum class CleanTarget { Images, RecipeFolders, Temp }

/** A backup on the server. [date] is the server's own clock. */
data class BackupFile(val name: String, val date: LocalDateTime?, val size: Long?)

/** Why a maintenance action failed. */
sealed interface ServerActionError {
    /** No connection on this device. */
    data object Offline : ServerActionError

    /** The server didn't answer. */
    data object Unreachable : ServerActionError

    /**
     * The server answered with an error: its HTTP [status], and its message when it sent one. Both
     * are null for an answer OpenSimmer couldn't make sense of.
     */
    data class Rejected(val status: Int?, val message: String?) : ServerActionError
}

/**
 * Admin tools on the server: storage cleanup and backups. Nothing here is cached; every call needs
 * a connection.
 */
interface ServerMaintenanceRepository {
    suspend fun storage(): Either<ServerActionError, StorageReport>

    suspend fun clean(target: CleanTarget): Either<ServerActionError, Unit>

    /** Newest first. */
    suspend fun backups(): Either<ServerActionError, List<BackupFile>>

    /** Makes a backup and returns it, found as the one that wasn't on the server before. */
    suspend fun createBackup(): Either<ServerActionError, BackupFile?>

    suspend fun deleteBackup(name: String): Either<ServerActionError, Unit>

    /** Replaces everything on the server with [name]'s contents, for everyone. */
    suspend fun restoreBackup(name: String): Either<ServerActionError, Unit>

    /** Streams [name] into [sink], then closes it. */
    suspend fun downloadBackup(name: String, sink: RawSink): Either<ServerActionError, Unit>

    /** Sends a backup .zip to the server, read from [open]. */
    suspend fun uploadBackup(fileName: String, size: Long?, open: () -> RawSource): Either<ServerActionError, Unit>
}

private val SIZE = Regex("""^\s*([0-9]+(?:\.[0-9]+)?)\s*([A-Za-z]*)\s*$""")

/**
 * Reads one of Mealie's sizes ("980.12 MB", "512 bytes") back into bytes. Mealie counts in 1024s,
 * as its own pages show them.
 */
fun parseServerSize(raw: String?): Long? {
    val [number, unit] = SIZE.find(raw ?: return null)?.destructured ?: return null
    val value = number.toDoubleOrNull() ?: return null
    val scale = when (unit.uppercase()) {
        "", "B", "BYTE", "BYTES" -> 1.0
        "KB", "KIB" -> 1024.0
        "MB", "MIB" -> 1024.0 * 1024
        "GB", "GIB" -> 1024.0 * 1024 * 1024
        "TB", "TIB" -> 1024.0 * 1024 * 1024 * 1024
        else -> return null
    }
    return (value * scale).toLong()
}

/** Bytes as Mealie shows them, in 1024s: "980 MB", "1.2 GB". */
fun formatServerSize(bytes: Long): String {
    val units = listOf("KB", "MB", "GB", "TB")
    if (bytes < 1024) return "${maxOf(bytes, 0)} B"
    var value = bytes / 1024.0
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    val text = if (value >= 100) value.toLong().toString() else {
        val tenths = kotlin.math.round(value * 10).toLong()
        if (tenths % 10 == 0L) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
    }
    return "$text ${units[unit]}"
}
