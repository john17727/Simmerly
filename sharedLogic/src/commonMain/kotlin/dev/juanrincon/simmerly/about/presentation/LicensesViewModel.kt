package dev.juanrincon.simmerly.about.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.simmerly.about.data.LibraryCatalog
import dev.juanrincon.simmerly.about.domain.APP_PROJECT_ID
import dev.juanrincon.simmerly.about.domain.BUNDLED_FONTS
import dev.juanrincon.simmerly.about.domain.OpenSourceProject
import dev.juanrincon.simmerly.about.domain.appProject
import dev.juanrincon.simmerly.about.domain.filterProjects
import dev.juanrincon.simmerly.about.domain.licenseFilters
import dev.juanrincon.simmerly.about.domain.licenseText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

data class LicensesState(
    val loading: Boolean = true,
    val app: OpenSourceProject? = null,
    val libraries: List<OpenSourceProject> = emptyList(),
    val fonts: List<OpenSourceProject> = emptyList(),
    /** Bundled license texts by SPDX id. */
    val texts: Map<String, String> = emptyMap(),
    val query: String = "",
    /** A license short name, or null for All. */
    val filter: String? = null,
) {
    val totalCount: Int get() = libraries.size + fonts.size
    val filters: List<String> get() = (libraries + fonts).licenseFilters()
    val visibleLibraries: List<OpenSourceProject> get() = libraries.filterProjects(query, filter)
    val visibleFonts: List<OpenSourceProject> get() = fonts.filterProjects(query, filter)
    val browsing: Boolean get() = query.isBlank() && filter == null
    val isEmpty: Boolean get() = !loading && visibleLibraries.isEmpty() && visibleFonts.isEmpty()

    fun project(id: String): OpenSourceProject? =
        if (id == APP_PROJECT_ID) app else (libraries + fonts).firstOrNull { it.id == id }

    fun textOf(project: OpenSourceProject): String? = licenseText(project, texts)
}

sealed interface LicensesIntent {
    /**
     * The screen hands over the bundled files, since they live with the UI's resources:
     * the AboutLibraries [catalog] JSON and the license [texts] by SPDX id.
     */
    data class Load(val catalog: String, val texts: Map<String, String>, val appVersion: String) : LicensesIntent
    data class QueryChanged(val value: String) : LicensesIntent
    data class FilterSelected(val value: String?) : LicensesIntent
    data object ClearSearch : LicensesIntent
}

/** Open-source licenses: the app's own license and every project it is built on. */
class LicensesViewModel : OrbitContainerHost<LicensesState, LicensesState, Nothing>, ViewModel() {

    override val container: OrbitContainer<LicensesState, LicensesState, Nothing> =
        orbitContainer(initialState = LicensesState())

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<LicensesState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: LicensesIntent) {
        when (event) {
            is LicensesIntent.Load -> intent {
                if (!state.loading) return@intent
                val libraries = withContext(Dispatchers.Default) {
                    runCatching { LibraryCatalog.parse(event.catalog) }.getOrDefault(emptyList())
                }
                reduce {
                    state.copy(
                        loading = false,
                        app = appProject(event.appVersion),
                        libraries = libraries,
                        fonts = BUNDLED_FONTS,
                        texts = event.texts,
                    )
                }
            }
            is LicensesIntent.QueryChanged -> intent { reduce { state.copy(query = event.value) } }
            is LicensesIntent.FilterSelected -> intent { reduce { state.copy(filter = event.value) } }
            LicensesIntent.ClearSearch -> intent { reduce { state.copy(query = "", filter = null) } }
        }
    }
}
