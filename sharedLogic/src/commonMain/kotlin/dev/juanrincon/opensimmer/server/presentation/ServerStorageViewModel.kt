package dev.juanrincon.opensimmer.server.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.server.domain.CleanTarget
import dev.juanrincon.opensimmer.server.domain.ServerMaintenanceRepository
import dev.juanrincon.opensimmer.server.domain.ServerRepository
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerStorageIntent
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerStorageSideEffect
import dev.juanrincon.opensimmer.server.presentation.orbit.ServerStorageState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

class ServerStorageViewModel(
    private val maintenance: ServerMaintenanceRepository,
    private val server: ServerRepository,
    private val session: SessionDataStore,
) : OrbitContainerHost<ServerStorageState, ServerStorageState, ServerStorageSideEffect>, ViewModel() {

    override val container: OrbitContainer<ServerStorageState, ServerStorageState, ServerStorageSideEffect> =
        orbitContainer(initialState = ServerStorageState()) {
            intent {
                val address = session.getServerAddress().orEmpty()
                reduce { state.copy(host = address.substringAfter("://").trimEnd('/')) }
            }
            intent {
                server.observe().collect { cached ->
                    reduce { state.copy(backupCount = cached?.details?.admin?.backupCount) }
                }
            }
            load()
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<ServerStorageState> get() = container.stateFlow
    val sideEffectFlow: Flow<ServerStorageSideEffect> get() = container.sideEffectFlow

    fun onEvent(event: ServerStorageIntent) {
        when (event) {
            ServerStorageIntent.RetryClicked -> intent {
                if (state.loading) return@intent
                reduce { state.copy(loading = true) }
                load()
            }
            is ServerStorageIntent.CleanClicked -> intent {
                if (state.canClean(event.target)) reduce { state.copy(confirming = event.target) }
            }
            ServerStorageIntent.CleanCancelled -> intent { reduce { state.copy(confirming = null) } }
            ServerStorageIntent.CleanConfirmed -> intent {
                val target = state.confirming ?: return@intent
                reduce { state.copy(confirming = null) }
                clean(target)
            }
            is ServerStorageIntent.CleanRetried -> clean(event.target)
            ServerStorageIntent.BackUpFirstClicked -> intent {
                reduce { state.copy(confirming = null) }
                postSideEffect(ServerStorageSideEffect.OpenBackups)
            }
        }
    }

    private fun load() = intent {
        maintenance.storage().fold(
            ifLeft = { error -> reduce { state.copy(loading = false, loadError = error) } },
            ifRight = { report -> reduce { state.copy(loading = false, loadError = null, report = report) } },
        )
    }

    private fun clean(target: CleanTarget) = intent {
        if (state.cleaning != null) return@intent
        val before = state.report
        reduce { state.copy(cleaning = target) }
        maintenance.clean(target).fold(
            ifLeft = { error ->
                reduce { state.copy(cleaning = null) }
                postSideEffect(ServerStorageSideEffect.CleanFailed(target, error))
            },
            ifRight = {
                // The cleanup is done either way; a report that can't be read again only loses the
                // "freed" figure.
                val after = maintenance.storage().getOrNull()
                reduce { state.copy(cleaning = null, report = after ?: state.report?.emptied(target)) }
                val count = when (target) {
                    CleanTarget.Images -> before?.cleanable?.images
                    CleanTarget.RecipeFolders -> before?.cleanable?.folders
                    CleanTarget.Temp -> null
                }
                val freed = if (before != null && after != null) (before.usage.total - after.usage.total).takeIf { it > 0 } else null
                postSideEffect(ServerStorageSideEffect.Cleaned(target, count, freed))
                // Server details shows the storage summary too.
                server.refresh(admin = true)
            },
        )
    }
}

private fun dev.juanrincon.opensimmer.server.domain.StorageReport.emptied(target: CleanTarget) = when (target) {
    CleanTarget.Images -> copy(cleanable = cleanable.copy(images = 0))
    CleanTarget.RecipeFolders -> copy(cleanable = cleanable.copy(folders = 0))
    CleanTarget.Temp -> copy(usage = usage.copy(temp = 0))
}
