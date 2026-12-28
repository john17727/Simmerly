package dev.juanrincon.opensimmer.recipes.presentation.comments

import androidx.lifecycle.ViewModel
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.initialload.domain.UserRepository
import dev.juanrincon.opensimmer.recipes.domain.RecipeRepository
import dev.juanrincon.opensimmer.recipes.presentation.comments.orbit.RecipeCommentsIntent
import dev.juanrincon.opensimmer.recipes.presentation.comments.orbit.RecipeCommentsSideEffect
import dev.juanrincon.opensimmer.recipes.presentation.comments.orbit.RecipeCommentsState
import dev.juanrincon.opensimmer.recipes.presentation.details.mappers.toCommentUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

class RecipeCommentsViewModel(
    private val recipeId: String,
    private val repository: RecipeRepository,
    private val userRepository: UserRepository,
) : OrbitContainerHost<RecipeCommentsState, RecipeCommentsState, RecipeCommentsSideEffect>,
    ViewModel() {

    override val container: OrbitContainer<RecipeCommentsState, RecipeCommentsState, RecipeCommentsSideEffect> =
        orbitContainer(initialState = RecipeCommentsState()) {
            observeComments()
        }

    // Concrete, non-generic accessor for Swift — see WelcomeViewModel for why this is needed.
    @Suppress("unused") // Used from Swift
    val stateFlow: StateFlow<RecipeCommentsState> get() = container.stateFlow
    @Suppress("unused") // Used from Swift
    val sideEffectFlow: Flow<RecipeCommentsSideEffect> get() = container.sideEffectFlow

    fun onEvent(event: RecipeCommentsIntent) {
        when (event) {
            is RecipeCommentsIntent.OnCommentTextChanged -> intent {
                reduce { state.copy(commentText = event.text) }
            }

            RecipeCommentsIntent.OnSendCommentClicked -> sendComment()
        }
    }

    private fun observeComments() = intent {
        // Comments don't wait for the user, who may have to be fetched first.
        val userId = flow {
            emit(null)
            emit(userRepository.currentUserId().getOrNull())
        }
        combine(repository.comments(recipeId), userId) { comments, me -> comments.map { it.toCommentUi(me) } }
            .distinctUntilChanged()
            .collect { comments ->
                reduce { state.copy(comments = comments) }
            }
    }

    private fun sendComment() = intent {
        if (!state.canSend) return@intent
        val sent = state.commentText
        reduce { state.copy(isSending = true) }
        repository.addComment(recipeId, sent).fold(
            // Typing goes on while it's sent; only what was sent is cleared.
            ifRight = {
                reduce { state.copy(isSending = false, commentText = if (state.commentText == sent) "" else state.commentText) }
            },
            // The text stays, to try again.
            ifLeft = {
                reduce { state.copy(isSending = false) }
                postSideEffect(RecipeCommentsSideEffect.ShowMessage(UiText.Resource(StringKey.CommentPostFailed)))
            }
        )
    }

}
