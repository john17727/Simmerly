package dev.juanrincon.opensimmer.server.presentation.orbit

import dev.juanrincon.opensimmer.server.domain.CleanTarget
import dev.juanrincon.opensimmer.server.domain.ServerActionError
import dev.juanrincon.opensimmer.server.domain.StorageReport

data class ServerStorageState(
    val host: String = "",
    val loading: Boolean = true,
    /** Why the storage report couldn't be read; null once it has been. */
    val loadError: ServerActionError? = null,
    val report: StorageReport? = null,
    /** From Server details' copy, for the Backups link. */
    val backupCount: Int? = null,
    /** The cleanup waiting for the person to confirm it. */
    val confirming: CleanTarget? = null,
    val cleaning: CleanTarget? = null,
) {
    /** How much [target] would clean: a count of images or folders, or bytes of temporary files. */
    fun amount(target: CleanTarget): Long? = report?.let {
        when (target) {
            CleanTarget.Images -> it.cleanable.images.toLong()
            CleanTarget.RecipeFolders -> it.cleanable.folders.toLong()
            CleanTarget.Temp -> it.usage.temp
        }
    }

    fun canClean(target: CleanTarget): Boolean =
        cleaning == null && (amount(target) ?: 0) > 0
}

sealed interface ServerStorageIntent {
    data object RetryClicked : ServerStorageIntent
    data class CleanClicked(val target: CleanTarget) : ServerStorageIntent
    data object CleanConfirmed : ServerStorageIntent
    data object CleanCancelled : ServerStorageIntent

    /** Retry from the failure snackbar: the person already confirmed, so it runs straight away. */
    data class CleanRetried(val target: CleanTarget) : ServerStorageIntent

    /** "Back up first" in the confirm dialog. */
    data object BackUpFirstClicked : ServerStorageIntent
}

sealed interface ServerStorageSideEffect {
    /** [count] is how many images or folders went; [freed] the bytes the data folder shrank by. */
    data class Cleaned(val target: CleanTarget, val count: Int?, val freed: Long?) : ServerStorageSideEffect
    data class CleanFailed(val target: CleanTarget, val error: ServerActionError) : ServerStorageSideEffect
    data object OpenBackups : ServerStorageSideEffect
}
