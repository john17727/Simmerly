package dev.juanrincon.opensimmer.server.presentation.orbit

import dev.juanrincon.opensimmer.server.domain.BackupFile
import dev.juanrincon.opensimmer.server.domain.ServerActionError
import kotlinx.io.RawSink
import kotlinx.io.RawSource

data class ServerBackupsState(
    val host: String = "",
    val loading: Boolean = true,
    val loadError: ServerActionError? = null,
    /** Newest first. */
    val backups: List<BackupFile> = emptyList(),
    /** Backups made from this screen, marked New. */
    val created: Set<String> = emptySet(),
    val creating: Boolean = false,
    val uploading: Boolean = false,
    /** The backup being saved to this device. */
    val downloading: String? = null,
    /** The backup whose actions are open: a sheet on phones, a menu in the pane. */
    val actionsFor: BackupFile? = null,
    val delete: DeleteBackup? = null,
    val restore: RestoreFlow? = null,
) {
    val isEmpty: Boolean get() = !loading && loadError == null && backups.isEmpty()
    val busy: Boolean get() = creating || uploading || restore is RestoreFlow.Running
}

data class DeleteBackup(val backup: BackupFile, val deleting: Boolean = false)

/** The steps a restore runs, in order. */
enum class RestoreStep { BackUp, Restore, SignOut }

sealed interface RestoreFlow {
    val backup: BackupFile

    /** Asking first. [backUpFirst] makes a backup of today's data before anything is replaced. */
    data class Confirm(override val backup: BackupFile, val backUpFirst: Boolean) : RestoreFlow

    data class Running(
        override val backup: BackupFile,
        val steps: List<RestoreStep>,
        val current: RestoreStep,
    ) : RestoreFlow

    /**
     * Stopped at [failedAt]. [safety] is the backup made just before, which puts things back as
     * they were; null when none was made.
     */
    data class Failed(
        override val backup: BackupFile,
        val failedAt: RestoreStep,
        val error: ServerActionError,
        val safety: BackupFile?,
    ) : RestoreFlow
}

sealed interface ServerBackupsIntent {
    data object RetryClicked : ServerBackupsIntent
    data object CreateClicked : ServerBackupsIntent

    /** [open] reads the .zip the person picked; [size] is its length when known. */
    class UploadPicked(val fileName: String, val size: Long?, val open: () -> RawSource) : ServerBackupsIntent

    data class ActionsOpened(val backup: BackupFile) : ServerBackupsIntent
    data object ActionsClosed : ServerBackupsIntent

    /** [open] gives the file the person chose to save to. */
    class DownloadTo(val backup: BackupFile, val open: () -> RawSink) : ServerBackupsIntent

    data class DeleteClicked(val backup: BackupFile) : ServerBackupsIntent
    data object DeleteConfirmed : ServerBackupsIntent
    data object DeleteCancelled : ServerBackupsIntent

    data class RestoreClicked(val backup: BackupFile) : ServerBackupsIntent
    data class BackUpFirstToggled(val on: Boolean) : ServerBackupsIntent
    data object RestoreConfirmed : ServerBackupsIntent

    /** Cancel on the confirm dialog, or Close on the failure one. */
    data object RestoreDismissed : ServerBackupsIntent
}

sealed interface ServerBackupsSideEffect {
    /** [backup] is null when Mealie made one but OpenSimmer couldn't tell which. */
    data class Created(val backup: BackupFile?) : ServerBackupsSideEffect
    data class Uploaded(val fileName: String) : ServerBackupsSideEffect
    data class Downloaded(val backup: BackupFile) : ServerBackupsSideEffect
    data class Deleted(val backup: BackupFile) : ServerBackupsSideEffect

    /** Any action but a restore, which shows its own dialog. */
    data class Failed(val action: BackupAction, val error: ServerActionError) : ServerBackupsSideEffect
}

enum class BackupAction { Load, Create, Upload, Download, Delete }
