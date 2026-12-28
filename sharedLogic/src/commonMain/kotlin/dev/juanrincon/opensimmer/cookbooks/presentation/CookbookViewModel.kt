package dev.juanrincon.opensimmer.cookbooks.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookRepository
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookIntent
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookSideEffect
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

/** One open cookbook: its details, the menu's actions and the edit sheet. */
class CookbookViewModel(
    private val cookbookId: String,
    private val repository: CookbookRepository,
) : OrbitContainerHost<CookbookState, CookbookState, CookbookSideEffect>, ViewModel() {

    override val container: OrbitContainer<CookbookState, CookbookState, CookbookSideEffect> =
        orbitContainer(initialState = CookbookState()) {
            intent {
                repository.observeCookbook(cookbookId).collect { cookbook ->
                    reduce { state.copy(cookbook = cookbook, loaded = true) }
                }
            }
            // Opened: the New tag has done its job.
            intent { repository.markSeen(cookbookId) }
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<CookbookState> get() = container.stateFlow
    val sideEffectFlow: Flow<CookbookSideEffect> get() = container.sideEffectFlow

    fun onEvent(event: CookbookIntent) {
        when (event) {
            is CookbookIntent.OnSaveDetails -> intent {
                val name = event.name.trim()
                if (name.isEmpty() || state.isSaving) return@intent
                reduce { state.copy(isSaving = true) }
                repository.update(cookbookId, name, event.description.trim(), event.public)
                    .onRight { postSideEffect(CookbookSideEffect.DetailsSaved) }
                    .onLeft { postSideEffect(CookbookSideEffect.SaveFailed) }
                reduce { state.copy(isSaving = false) }
            }
            is CookbookIntent.OnSaveFilters -> intent {
                val cookbook = state.cookbook ?: return@intent
                if (state.isSaving || event.filters.isEmpty) return@intent
                reduce { state.copy(isSaving = true) }
                repository.update(cookbookId, cookbook.name, cookbook.description, cookbook.public, event.filters)
                    .onRight { postSideEffect(CookbookSideEffect.FiltersSaved) }
                    .onLeft { postSideEffect(CookbookSideEffect.SaveFailed) }
                reduce { state.copy(isSaving = false) }
            }
            CookbookIntent.OnDelete -> intent {
                val cookbook = state.cookbook?.takeIf { it.isMine } ?: return@intent
                repository.markDeleted(cookbookId)
                postSideEffect(CookbookSideEffect.Deleted(cookbook.id, cookbook.name))
            }
            CookbookIntent.OnCopy -> intent {
                repository.copy(cookbookId)
                    .onRight { postSideEffect(CookbookSideEffect.Copied(it.id, it.name)) }
                    .onLeft { postSideEffect(CookbookSideEffect.CopyFailed) }
            }
            CookbookIntent.OnEditInMealie -> intent {
                repository.mealieCookbooksUrl()
                    .onRight { postSideEffect(CookbookSideEffect.OpenUrl(it)) }
                    .onLeft { postSideEffect(CookbookSideEffect.MealieUnreachable) }
            }
            CookbookIntent.OnCopyPublicLink -> intent {
                val slug = state.cookbook?.slug?.takeIf { it.isNotBlank() } ?: return@intent
                repository.mealieCookbooksUrl()
                    .onRight { postSideEffect(CookbookSideEffect.CopyLink("$it/$slug")) }
                    .onLeft { postSideEffect(CookbookSideEffect.MealieUnreachable) }
            }
        }
    }
}
