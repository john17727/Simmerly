package dev.juanrincon.opensimmer.recipes.presentation.comments

import arrow.core.left
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.initialload.FakeUserRepository
import dev.juanrincon.opensimmer.recipes.presentation.comments.orbit.RecipeCommentsSideEffect
import dev.juanrincon.opensimmer.recipes.FakeRecipeRepository
import dev.juanrincon.opensimmer.recipes.aComment
import dev.juanrincon.opensimmer.recipes.domain.RecipesError
import dev.juanrincon.opensimmer.recipes.presentation.comments.orbit.RecipeCommentsIntent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeCommentsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var repo: FakeRecipeRepository
    private lateinit var viewModel: RecipeCommentsViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeRecipeRepository()
        viewModel = RecipeCommentsViewModel(recipeId = "test-recipe", repository = repo, userRepository = FakeUserRepository())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // region Initial state

    @Test
    fun initialStateHasEmptyCommentsAndEmptyCommentText() {
        val state = viewModel.container.stateFlow.value
        assertThat(state.comments).isEmpty()
        assertThat(state.commentText).isEqualTo("")
    }

    // endregion

    // region Init flow

    @Test
    fun observeCommentsEmitsCommentsMappedToCommentUi() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            runOnCreate()
            repo.commentsFlow.emit(listOf(aComment(text = "Hello", authorName = "John Doe")))
            val state = awaitInternalState()
            assertThat(state.comments).hasSize(1)
            assertThat(state.comments[0].text).isEqualTo("Hello")
            assertThat(state.comments[0].author).isEqualTo("John Doe")
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun onlyTheSignedInUsersCommentsAreTheirs() = runTest(testDispatcher) {
        val mine = aComment(id = "mine") // By user-1, who FakeUserRepository says is signed in.
        val theirs = aComment(id = "theirs").let { it.copy(user = it.user.copy(id = "user-2")) }
        viewModel.testWithInternalState(this) {
            runOnCreate()
            repo.commentsFlow.emit(listOf(mine, theirs))
            assertThat(awaitInternalState().comments.map { it.isAuthor }).isEqualTo(listOf(true, false))
            cancelAndIgnoreRemainingItems()
        }
    }

    // endregion

    // region Intents

    @Test
    fun onCommentTextChangedUpdatesCommentText() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(RecipeCommentsIntent.OnCommentTextChanged("Great recipe!"))
            assertThat(awaitInternalState().commentText).isEqualTo("Great recipe!")
        }
    }

    @Test
    fun onSendCommentClickedCallsAddCommentWithRecipeIdAndText() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(RecipeCommentsIntent.OnCommentTextChanged("Hello"))
            awaitInternalState() // commentText = "Hello"
            viewModel.onEvent(RecipeCommentsIntent.OnSendCommentClicked)
            awaitInternalState() // commentText = ""
        }
        assertThat(repo.lastAddCommentCall?.first).isEqualTo("test-recipe")
        assertThat(repo.lastAddCommentCall?.second).isEqualTo("Hello")
    }

    @Test
    fun onSendCommentClickedClearsCommentTextOnSuccess() = runTest(testDispatcher) {
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(RecipeCommentsIntent.OnCommentTextChanged("Hello"))
            awaitInternalState()
            viewModel.onEvent(RecipeCommentsIntent.OnSendCommentClicked)
            val sent = awaitInternalState()
            assertThat(sent.commentText).isEqualTo("")
            assertThat(sent.isSending).isEqualTo(false)
        }
    }

    @Test
    fun tappingSendTwicePostsOnceAndKeepsWhatWasTypedMeanwhile() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        repo.addCommentGate = gate
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(RecipeCommentsIntent.OnCommentTextChanged("Hello"))
            awaitInternalState()
            viewModel.onEvent(RecipeCommentsIntent.OnSendCommentClicked)
            assertThat(awaitInternalState().isSending).isEqualTo(true)
            viewModel.onEvent(RecipeCommentsIntent.OnSendCommentClicked)
            viewModel.onEvent(RecipeCommentsIntent.OnCommentTextChanged("Hello again"))
            awaitInternalState()
            gate.complete(Unit)
            val sent = awaitInternalState()
            assertThat(sent.isSending).isEqualTo(false)
            assertThat(sent.commentText).isEqualTo("Hello again")
        }
        assertThat(repo.addCommentCallCount).isEqualTo(1)
    }

    @Test
    fun aCommentThatFailsToPostSaysSoAndKeepsItsText() = runTest(testDispatcher) {
        repo.addCommentResult = RecipesError.FetchError.left()
        viewModel.testWithInternalState(this) {
            viewModel.onEvent(RecipeCommentsIntent.OnCommentTextChanged("Hello"))
            awaitInternalState() // commentText = "Hello"
            viewModel.onEvent(RecipeCommentsIntent.OnSendCommentClicked)
            assertThat(awaitSideEffect())
                .isEqualTo(RecipeCommentsSideEffect.ShowMessage(UiText.Resource(StringKey.CommentPostFailed)))
        }
        assertThat(viewModel.container.stateFlow.value.commentText).isEqualTo("Hello")
    }

    // endregion
}
