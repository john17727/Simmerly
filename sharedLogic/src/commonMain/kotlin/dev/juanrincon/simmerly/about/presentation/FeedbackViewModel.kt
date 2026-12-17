package dev.juanrincon.simmerly.about.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.simmerly.about.domain.FeedbackKind
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.settings.domain.DeviceSettings
import dev.juanrincon.simmerly.settings.domain.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

enum class FeedbackNotice { Opened, Copied }

data class FeedbackState(
    val kind: FeedbackKind = FeedbackKind.Problem,
    val text: String = "",
    val includeDetails: Boolean = true,
    val previewOpen: Boolean = false,
    /** The snackbar after sending or copying; the draft stays until Clear. */
    val notice: FeedbackNotice? = null,
    /** The server's Mealie version as last synced. */
    val mealieVersion: String? = null,
    val settings: DeviceSettings = DeviceSettings(),
) {
    val canSend: Boolean get() = text.isNotBlank()
}

sealed interface FeedbackIntent {
    data class KindSelected(val kind: FeedbackKind) : FeedbackIntent
    data class TextChanged(val value: String) : FeedbackIntent
    data class DetailsToggled(val on: Boolean) : FeedbackIntent
    data object PreviewToggled : FeedbackIntent
    /** The issue page was opened in the browser. */
    data object Sent : FeedbackIntent
    data object Copied : FeedbackIntent
    /** The snackbar's action: Clear after sending wipes the draft; OK after copying just closes it. */
    data object NoticeAction : FeedbackIntent
    data object NoticeDismissed : FeedbackIntent
}

/** Send feedback: a draft kept while the screen is open, sent as a GitHub issue or copied. */
class FeedbackViewModel(
    private val profile: ProfileRepository,
    private val settings: SettingsRepository,
) : OrbitContainerHost<FeedbackState, FeedbackState, Nothing>, ViewModel() {

    override val container: OrbitContainer<FeedbackState, FeedbackState, Nothing> =
        orbitContainer(initialState = FeedbackState()) {
            intent {
                profile.observeSnapshot().collect { snapshot ->
                    reduce { state.copy(mealieVersion = snapshot?.serverVersion?.takeIf { it.isNotBlank() }) }
                }
            }
            intent {
                settings.observe().collect { value -> reduce { state.copy(settings = value) } }
            }
        }

    // Concrete, non-generic accessors for Swift — see WelcomeViewModel for why these are needed.
    val stateFlow: StateFlow<FeedbackState> get() = container.stateFlow
    val sideEffectFlow: Flow<Nothing> get() = container.sideEffectFlow

    fun onEvent(event: FeedbackIntent) = intent {
        when (event) {
            is FeedbackIntent.KindSelected -> reduce { state.copy(kind = event.kind) }
            is FeedbackIntent.TextChanged -> reduce { state.copy(text = event.value) }
            is FeedbackIntent.DetailsToggled -> reduce {
                state.copy(includeDetails = event.on, previewOpen = state.previewOpen && event.on)
            }
            FeedbackIntent.PreviewToggled -> reduce { state.copy(previewOpen = !state.previewOpen) }
            FeedbackIntent.Sent -> if (state.canSend) reduce { state.copy(notice = FeedbackNotice.Opened) }
            FeedbackIntent.Copied -> if (state.canSend) reduce { state.copy(notice = FeedbackNotice.Copied) }
            FeedbackIntent.NoticeAction -> reduce {
                if (state.notice == FeedbackNotice.Opened) state.copy(notice = null, text = "") else state.copy(notice = null)
            }
            FeedbackIntent.NoticeDismissed -> reduce { state.copy(notice = null) }
        }
    }
}
