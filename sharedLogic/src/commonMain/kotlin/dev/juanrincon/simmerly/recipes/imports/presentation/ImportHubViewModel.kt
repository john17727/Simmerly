package dev.juanrincon.simmerly.recipes.imports.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.simmerly.profile.domain.GroupRepository
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.recipes.imports.domain.RecipeImporter
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportHubIntent
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportHubState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

/** The "Import a recipe" menu and the import cards on Recipes. */
class ImportHubViewModel(
    private val importer: RecipeImporter,
    private val group: GroupRepository,
    private val profile: ProfileRepository,
) : OrbitContainerHost<ImportHubState, ImportHubState, Nothing>, ViewModel() {

    override val container: OrbitContainer<ImportHubState, ImportHubState, Nothing> =
        orbitContainer(initialState = ImportHubState()) {
            observe()
            intent { group.refresh() }
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<ImportHubState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: ImportHubIntent) {
        when (event) {
            is ImportHubIntent.Dismissed -> intent { importer.dismiss(event.jobId) }
            ImportHubIntent.Resumed -> importer.sendWaiting()
        }
    }

    private fun observe() = intent {
        combine(importer.jobs, observeImportAi(group, profile), ::ImportHubState).collect { hub -> reduce { hub } }
    }
}
