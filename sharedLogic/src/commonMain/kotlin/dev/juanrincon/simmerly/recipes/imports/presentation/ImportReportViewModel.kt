package dev.juanrincon.simmerly.recipes.imports.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.simmerly.recipes.imports.domain.ImportSource
import dev.juanrincon.simmerly.recipes.imports.domain.RecipeImporter
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportReportIntent
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportReportState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

/** How a list of links went, link by link. */
class ImportReportViewModel(
    private val reportId: String,
    private val importer: RecipeImporter,
) : OrbitContainerHost<ImportReportState, ImportReportState, Nothing>, ViewModel() {

    override val container: OrbitContainer<ImportReportState, ImportReportState, Nothing> =
        orbitContainer(initialState = ImportReportState()) { load() }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<ImportReportState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: ImportReportIntent) {
        when (event) {
            ImportReportIntent.Reload -> load()
            is ImportReportIntent.TryAgain -> intent {
                if (event.url in state.retried) return@intent
                reduce { state.copy(retried = state.retried + event.url) }
                importer.import(ImportSource.Link(event.url))
            }
        }
    }

    private fun load() = intent {
        reduce { state.copy(isLoading = true, error = null) }
        importer.report(reportId).fold(
            ifLeft = { reduce { state.copy(isLoading = false, error = it) } },
            ifRight = { reduce { state.copy(isLoading = false, report = it) } },
        )
    }
}
