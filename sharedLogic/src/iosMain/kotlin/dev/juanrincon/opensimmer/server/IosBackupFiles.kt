package dev.juanrincon.opensimmer.server

import dev.juanrincon.opensimmer.server.domain.BackupFile
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerBackupsIntent
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/**
 * Backups intents from file paths, for Swift: the intents carry kotlinx-io streams, which Swift
 * can't make. Swift copies a picked .zip into its temporary folder first, and saves a download to
 * one there before offering to move it into Files.
 */
@Suppress("unused") // Used from Swift
object IosBackupFiles {
    /** Uploads the .zip at [path], sent to Mealie as [fileName]. */
    fun uploadPicked(path: String, fileName: String, size: Long?): ServerBackupsIntent =
        ServerBackupsIntent.UploadPicked(fileName, size) { SystemFileSystem.source(Path(path)) }

    /** Saves [backup] to the file at [path], replacing anything there. */
    fun downloadTo(backup: BackupFile, path: String): ServerBackupsIntent =
        ServerBackupsIntent.DownloadTo(backup) { SystemFileSystem.sink(Path(path)) }
}
