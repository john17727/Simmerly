package dev.juanrincon.opensimmer.recipes.imports.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.auth.domain.observeSignedIn
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportError
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportLinks
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPreferences
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportSource
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportArgs
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportState
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ShareImportStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.transformWhile
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer

private typealias ShareSyntax = Syntax<ShareImportState, Nothing>

/**
 * The sheet over a browser that a page was shared from. Like the import form it only watches the
 * import, which belongs to [RecipeImporter], so the sheet can be closed at any point.
 */
class ShareImportViewModel(
    args: ShareImportArgs,
    private val importer: RecipeImporter,
    private val session: SessionDataStore,
    private val profile: ProfileRepository,
    private val preferences: ImportPreferences,
    private val saved: SavedStateHandle = SavedStateHandle(),
) : OrbitContainerHost<ShareImportState, ShareImportState, Nothing>, ViewModel() {

    override val container: OrbitContainer<ShareImportState, ShareImportState, Nothing> = orbitContainer(
        initialState = ShareImportState(
            url = args.text?.let(ImportLinks::first),
            title = args.title?.trim()?.ifEmpty { null },
            // Brought back by the system after sending: asking again could import it twice.
            step = if (saved.contains(KEY_JOB)) ShareImportStep.Importing(ImportPhase.Reconnecting) else ShareImportStep.Confirm,
        ),
    ) {
        observeAccount()
        intent { preferences.observe().collect { options -> reduce { state.copy(options = options) } } }
        val job = saved.get<String>(KEY_JOB)
        if (job != null) intent { watch(job) } else findExisting()
    }

    // Concrete, non-generic accessor for Swift — see WelcomeViewModel for why this is needed.
    val stateFlow: StateFlow<ShareImportState> get() = container.stateFlow

    fun onEvent(event: ShareImportIntent) {
        when (event) {
            ShareImportIntent.OrganizersToggled -> intent {
                val bring = !state.bringsOrganizers
                preferences.update { it.copy(includeTags = bring, includeCategories = bring) }
            }
            ShareImportIntent.ImportClicked -> intent {
                val link = state.link() ?: return@intent
                if (state.step != ShareImportStep.Confirm || state.signedIn != true) return@intent
                reduce { state.copy(step = ShareImportStep.Importing(ImportPhase.Running())) }
                val id = importer.import(link)
                saved[KEY_JOB] = id
                watch(id)
            }
        }
    }

    /** Follows the import until it ends one way or another. */
    private suspend fun ShareSyntax.watch(id: String) {
        val phases: Flow<ImportPhase> = importer.jobs.mapNotNull { jobs -> jobs.firstOrNull { it.id == id }?.phase }
        phases.transformWhile { phase ->
            emit(phase)
            phase !is ImportPhase.Done && phase !is ImportPhase.Failed && phase != ImportPhase.Waiting
        }.collect { phase ->
            when (phase) {
                is ImportPhase.Done -> {
                    reduce { state.copy(step = ShareImportStep.Done(phase.recipe)) }
                    // Seen here, so the app has nothing left to announce.
                    importer.dismiss(id)
                }
                is ImportPhase.Failed -> if (phase.error == ImportError.Unreachable) keepForLater(id)
                // Its card stays in the app, for when the sheet is closed without doing anything about it.
                else reduce { state.copy(step = ShareImportStep.Failed(id, phase.error)) }
                ImportPhase.Waiting -> reduce { state.copy(step = ShareImportStep.SavedForLater) }
                else -> reduce { state.copy(step = ShareImportStep.Importing(phase)) }
            }
        }
    }

    /** Nothing was sent. Saved before the failed one goes, so the link is never without a job. */
    private suspend fun ShareSyntax.keepForLater(id: String) {
        val link = state.link() ?: return
        saved[KEY_JOB] = importer.saveForLater(link)
        importer.dismiss(id)
        reduce { state.copy(step = ShareImportStep.SavedForLater) }
    }

    private fun ShareImportState.link(): ImportSource.Link? =
        url?.let { ImportSource.Link(it, options.includeTags, options.includeCategories) }

    private fun observeAccount() = intent {
        combine(session.observeSignedIn(), session.observeServerAddress(), profile.observeUser(), ::Triple)
            .collect { [signedIn, address, user] ->
                reduce {
                    state.copy(
                        signedIn = signedIn,
                        owner = user?.let { it.fullName.substringBefore(' ').ifBlank { it.username } },
                        server = address?.let(ImportLinks::display)?.ifEmpty { null },
                    )
                }
            }
    }

    private fun findExisting() = intent {
        val existing = state.url?.let { importer.findExisting(it) } ?: return@intent
        reduce { state.copy(existing = existing) }
    }

    private companion object {
        const val KEY_JOB = "job"
    }
}
