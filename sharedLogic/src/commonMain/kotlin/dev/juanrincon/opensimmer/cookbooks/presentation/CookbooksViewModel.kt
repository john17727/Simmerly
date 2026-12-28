package dev.juanrincon.opensimmer.cookbooks.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookError
import dev.juanrincon.opensimmer.cookbooks.domain.CookbookRepository
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksIntent
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksSideEffect
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

/** The cookbook shelf on Recipes and the All cookbooks screen: order, reorder, and delete's Undo. */
class CookbooksViewModel(
    private val repository: CookbookRepository,
) : OrbitContainerHost<CookbooksState, CookbooksState, CookbooksSideEffect>, ViewModel() {

    override val container: OrbitContainer<CookbooksState, CookbooksState, CookbooksSideEffect> =
        orbitContainer(initialState = CookbooksState()) {
            observe()
            intent { repository.refresh() }
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<CookbooksState> get() = container.stateFlow
    val sideEffectFlow: Flow<CookbooksSideEffect> get() = container.sideEffectFlow

    fun onEvent(event: CookbooksIntent) {
        when (event) {
            CookbooksIntent.OnRefresh -> intent { repository.refresh(force = true) }
            CookbooksIntent.OnResumed -> intent { repository.refresh() }
            CookbooksIntent.OnStartReorder -> intent { reduce { state.copy(isReordering = true) } }
            is CookbooksIntent.OnMove -> intent {
                val list = state.mine.toMutableList()
                val from = list.indexOfFirst { it.id == event.id }
                val to = from + event.by
                if (from < 0 || to !in list.indices) return@intent
                list.add(to, list.removeAt(from))
                reduce { state.copy(mine = list) }
            }
            CookbooksIntent.OnDoneReorder -> intent {
                val ids = state.mine.map { it.id }
                reduce { state.copy(isReordering = false) }
                // Nothing moved: nothing to send.
                val stored = state.mine.sortedBy { it.position }.map { it.id }
                if (ids == stored) return@intent
                repository.reorder(ids)
                    .onRight { postSideEffect(CookbooksSideEffect.OrderSaved) }
                    .onLeft { postSideEffect(CookbooksSideEffect.OrderSaveFailed) }
            }
            is CookbooksIntent.OnUndoDelete -> intent { repository.undoDelete(event.id) }
            is CookbooksIntent.OnCommitDelete -> {
                // Outside the intent, which doesn't run if this view model is being cleared.
                repository.endUndo(event.id)
                intent {
                    repository.commitDelete(event.id).onLeft { error ->
                        // Already gone (committed by another screen) isn't a failure worth a message.
                        if (error != CookbookError.NotFound) postSideEffect(CookbooksSideEffect.DeleteFailed)
                    }
                }
            }
        }
    }

    private fun observe() = intent {
        repository.observeCookbooks().collect { cookbooks ->
            val [mine, others] = cookbooks.partition { it.isMine }
            reduce {
                // While reordering, the draft order wins over what the cache says.
                val ordered = if (state.isReordering) {
                    val draft = state.mine.map { it.id }
                    mine.sortedBy { cookbook -> draft.indexOf(cookbook.id).let { if (it < 0) Int.MAX_VALUE else it } }
                } else mine
                state.copy(mine = ordered, others = others, loaded = true)
            }
        }
    }
}
