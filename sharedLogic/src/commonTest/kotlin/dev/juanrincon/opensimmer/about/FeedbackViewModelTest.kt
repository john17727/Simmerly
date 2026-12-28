package dev.juanrincon.opensimmer.about

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import dev.juanrincon.opensimmer.about.domain.FeedbackKind
import dev.juanrincon.opensimmer.about.presentation.FeedbackIntent
import dev.juanrincon.opensimmer.about.presentation.FeedbackNotice
import dev.juanrincon.opensimmer.about.presentation.FeedbackState
import dev.juanrincon.opensimmer.about.presentation.FeedbackViewModel
import dev.juanrincon.opensimmer.profile.FakeProfileRepository
import dev.juanrincon.opensimmer.profile.domain.ProfileSnapshot
import dev.juanrincon.opensimmer.profile.domain.ProfileStats
import dev.juanrincon.opensimmer.settings.FakeSettingsRepository
import dev.juanrincon.opensimmer.shoppinglists.awaitStateMatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.orbitmvi.orbit.test.OrbitScopedTestContextInternal
import org.orbitmvi.orbit.test.testWithInternalState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private typealias FeedbackCtx = OrbitScopedTestContextInternal<FeedbackState, FeedbackState, Nothing, FeedbackViewModel>

@OptIn(ExperimentalCoroutinesApi::class)
class FeedbackViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var profile: FakeProfileRepository

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        profile = FakeProfileRepository()
        profile.emitSnapshot(
            ProfileSnapshot(ProfileStats(1, 1, 1, 1), "https://mealie.home.lan", "mealie.home.lan", "v3.32.0", null, null)
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun feedback(block: suspend FeedbackCtx.(FeedbackViewModel) -> Unit) = runTest(dispatcher) {
        val viewModel = FeedbackViewModel(profile, FakeSettingsRepository())
        viewModel.testWithInternalState(this) {
            runOnCreate()
            awaitStateMatching { it.mealieVersion != null }
            block(viewModel)
            cancelAndIgnoreRemainingItems()
        }
    }

    private val FeedbackViewModel.current get() = container.stateFlow.value

    @Test
    fun itPicksUpTheServerVersionAndStartsWithDetailsOn() = feedback { viewModel ->
        assertThat(viewModel.current.mealieVersion).isEqualTo("v3.32.0")
        assertThat(viewModel.current.includeDetails).isTrue()
        assertThat(viewModel.current.kind).isEqualTo(FeedbackKind.Problem)
    }

    @Test
    fun sendingNeedsAMessage() = feedback { viewModel ->
        viewModel.onEvent(FeedbackIntent.TextChanged("   "))
        awaitStateMatching { it.text == "   " }
        assertThat(viewModel.current.canSend).isFalse()
        viewModel.onEvent(FeedbackIntent.Sent)
        assertThat(viewModel.current.notice).isNull()
    }

    @Test
    fun clearAfterSendingWipesTheDraftButOkAfterCopyingKeepsIt() = feedback { viewModel ->
        viewModel.onEvent(FeedbackIntent.TextChanged("Lists reset"))
        viewModel.onEvent(FeedbackIntent.Copied)
        awaitStateMatching { it.notice == FeedbackNotice.Copied }
        viewModel.onEvent(FeedbackIntent.NoticeAction)
        awaitStateMatching { it.notice == null }
        assertThat(viewModel.current.text).isEqualTo("Lists reset")

        viewModel.onEvent(FeedbackIntent.Sent)
        awaitStateMatching { it.notice == FeedbackNotice.Opened }
        viewModel.onEvent(FeedbackIntent.NoticeAction)
        awaitStateMatching { it.notice == null && it.text.isEmpty() }
    }

    @Test
    fun turningDetailsOffClosesThePreview() = feedback { viewModel ->
        viewModel.onEvent(FeedbackIntent.PreviewToggled)
        awaitStateMatching { it.previewOpen }
        viewModel.onEvent(FeedbackIntent.DetailsToggled(false))
        val state = awaitStateMatching { !it.includeDetails }
        assertThat(state.previewOpen).isFalse()
    }
}
