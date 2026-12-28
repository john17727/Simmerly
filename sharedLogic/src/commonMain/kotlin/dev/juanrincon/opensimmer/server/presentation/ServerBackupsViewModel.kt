package dev.juanrincon.opensimmer.server.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.opensimmer.auth.domain.AuthRepository
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.server.domain.BackupFile
import dev.juanrincon.opensimmer.server.domain.ServerActionError
import dev.juanrincon.opensimmer.server.domain.ServerMaintenanceRepository
import dev.juanrincon.opensimmer.server.domain.ServerRepository
import dev.juanrincon.opensimmer.server.presentation.orbit.BackupAction
import dev.juanrincon.opensimmer.server.presentation.orbit.DeleteBackup
import dev.juanrincon.opensimmer.server.presentation.orbit.RestoreFlow
import dev.juanrincon.opensimmer.server.presentation.orbit.RestoreStep
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerBackupsIntent
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerBackupsSideEffect
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerBackupsState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer

class ServerBackupsViewModel(
    private val maintenance: ServerMaintenanceRepository,
    private val server: ServerRepository,
    private val auth: AuthRepository,
    private val session: SessionDataStore,
) : OrbitContainerHost<ServerBackupsState, ServerBackupsState, ServerBackupsSideEffect>, ViewModel() {

    override val container: OrbitContainer<ServerBackupsState, ServerBackupsState, ServerBackupsSideEffect> =
        orbitContainer(initialState = ServerBackupsState()) {
            intent {
                val address = session.getServerAddress().orEmpty()
                reduce { state.copy(host = address.substringAfter("://").trimEnd('/')) }
            }
            load()
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<ServerBackupsState> get() = container.stateFlow
    val sideEffectFlow: Flow<ServerBackupsSideEffect> get() = container.sideEffectFlow

    fun onEvent(event: ServerBackupsIntent) {
        when (event) {
            ServerBackupsIntent.RetryClicked -> intent {
                if (state.loading) return@intent
                reduce { state.copy(loading = true) }
                load()
            }
            ServerBackupsIntent.CreateClicked -> create()
            is ServerBackupsIntent.UploadPicked -> upload(event)
            is ServerBackupsIntent.ActionsOpened -> intent { reduce { state.copy(actionsFor = event.backup) } }
            ServerBackupsIntent.ActionsClosed -> intent { reduce { state.copy(actionsFor = null) } }
            is ServerBackupsIntent.DownloadTo -> download(event)
            is ServerBackupsIntent.DeleteClicked -> intent {
                reduce { state.copy(actionsFor = null, delete = DeleteBackup(event.backup)) }
            }
            ServerBackupsIntent.DeleteCancelled -> intent {
                if (state.delete?.deleting != true) reduce { state.copy(delete = null) }
            }
            ServerBackupsIntent.DeleteConfirmed -> delete()
            is ServerBackupsIntent.RestoreClicked -> intent {
                if (state.busy) return@intent
                // Backing up first is the safe default, except when putting back the backup that was
                // just made for a failed restore: backing up the broken state helps no one.
                val safety = (state.restore as? RestoreFlow.Failed)?.safety
                reduce {
                    state.copy(
                        actionsFor = null,
                        restore = RestoreFlow.Confirm(event.backup, backUpFirst = event.backup != safety),
                    )
                }
            }
            is ServerBackupsIntent.BackUpFirstToggled -> intent {
                val confirm = state.restore as? RestoreFlow.Confirm ?: return@intent
                reduce { state.copy(restore = confirm.copy(backUpFirst = event.on)) }
            }
            ServerBackupsIntent.RestoreConfirmed -> restore()
            ServerBackupsIntent.RestoreDismissed -> intent {
                if (state.restore !is RestoreFlow.Running) reduce { state.copy(restore = null) }
            }
        }
    }

    private fun load() = intent {
        maintenance.backups().fold(
            ifLeft = { error -> reduce { state.copy(loading = false, loadError = error) } },
            ifRight = { list -> reduce { state.copy(loading = false, loadError = null, backups = list) } },
        )
    }

    /** Reads the list again after a change; a failure keeps the one on screen. */
    private suspend fun Syntax<ServerBackupsState, ServerBackupsSideEffect>.reload() {
        maintenance.backups().onRight { list -> reduce { state.copy(backups = list, loadError = null) } }
        // Server details shows the count and the newest one.
        server.refresh(admin = true)
    }

    private fun create() = intent {
        if (state.busy) return@intent
        reduce { state.copy(creating = true) }
        maintenance.createBackup().fold(
            ifLeft = { error ->
                reduce { state.copy(creating = false) }
                postSideEffect(ServerBackupsSideEffect.Failed(BackupAction.Create, error))
            },
            ifRight = { made ->
                reduce { state.copy(creating = false, created = state.created + listOfNotNull(made?.name)) }
                reload()
                postSideEffect(ServerBackupsSideEffect.Created(made))
            },
        )
    }

    private fun upload(event: ServerBackupsIntent.UploadPicked) = intent {
        if (state.busy) return@intent
        reduce { state.copy(uploading = true) }
        maintenance.uploadBackup(event.fileName, event.size, event.open).fold(
            ifLeft = { error ->
                reduce { state.copy(uploading = false) }
                postSideEffect(ServerBackupsSideEffect.Failed(BackupAction.Upload, error))
            },
            ifRight = {
                reduce { state.copy(uploading = false) }
                reload()
                postSideEffect(ServerBackupsSideEffect.Uploaded(event.fileName))
            },
        )
    }

    private fun download(event: ServerBackupsIntent.DownloadTo) = intent {
        if (state.downloading != null) return@intent
        reduce { state.copy(actionsFor = null, downloading = event.backup.name) }
        val result = runCatching { event.open() }.fold(
            onSuccess = { sink -> maintenance.downloadBackup(event.backup.name, sink) },
            // The chosen file couldn't be opened for writing.
            onFailure = { arrow.core.Either.Left(ServerActionError.Rejected(null, null)) },
        )
        reduce { state.copy(downloading = null) }
        result.fold(
            ifLeft = { postSideEffect(ServerBackupsSideEffect.Failed(BackupAction.Download, it)) },
            ifRight = { postSideEffect(ServerBackupsSideEffect.Downloaded(event.backup)) },
        )
    }

    private fun delete() = intent {
        val pending = state.delete ?: return@intent
        if (pending.deleting) return@intent
        reduce { state.copy(delete = pending.copy(deleting = true)) }
        maintenance.deleteBackup(pending.backup.name).fold(
            ifLeft = { error ->
                reduce { state.copy(delete = null) }
                postSideEffect(ServerBackupsSideEffect.Failed(BackupAction.Delete, error))
            },
            ifRight = {
                reduce {
                    state.copy(
                        delete = null,
                        backups = state.backups.filterNot { it.name == pending.backup.name },
                        created = state.created - pending.backup.name,
                    )
                }
                reload()
                postSideEffect(ServerBackupsSideEffect.Deleted(pending.backup))
            },
        )
    }

    private fun restore() = intent {
        val confirm = state.restore as? RestoreFlow.Confirm ?: return@intent
        val backup = confirm.backup
        val steps = listOfNotNull(RestoreStep.BackUp.takeIf { confirm.backUpFirst }, RestoreStep.Restore, RestoreStep.SignOut)
        fun running(step: RestoreStep) = RestoreFlow.Running(backup, steps, step)

        var safety: BackupFile? = null
        if (confirm.backUpFirst) {
            reduce { state.copy(restore = running(RestoreStep.BackUp)) }
            maintenance.createBackup().fold(
                ifLeft = { error ->
                    // Nothing was replaced yet.
                    reduce { state.copy(restore = RestoreFlow.Failed(backup, RestoreStep.BackUp, error, safety = null)) }
                    return@intent
                },
                ifRight = { made -> safety = made },
            )
        }

        reduce { state.copy(restore = running(RestoreStep.Restore)) }
        maintenance.restoreBackup(backup.name).fold(
            ifLeft = { error ->
                reduce { state.copy(restore = RestoreFlow.Failed(backup, RestoreStep.Restore, error, safety)) }
                reload()
                return@intent
            },
            ifRight = {},
        )

        // The data under this session was replaced, the account included: start again from sign-in.
        reduce { state.copy(restore = running(RestoreStep.SignOut)) }
        auth.logout()
    }
}
