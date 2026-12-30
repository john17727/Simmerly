package dev.juanrincon.opensimmer.recipes.presentation.cookmode

import androidx.lifecycle.ViewModelStore
import dev.juanrincon.opensimmer.auth.domain.SessionDataStore
import dev.juanrincon.opensimmer.auth.domain.observeSignedIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The recipe being cooked, and the ViewModel that has its step and timers. */
class ActiveCook(val recipeId: String, val viewModel: CookModeViewModel)

/**
 * What's being cooked, one recipe at a time. It outlives the cook mode screen: closing that keeps the
 * step and the timers going, shown in the bar on every other screen, until [end] or [finish].
 *
 * Use it from the main thread.
 */
class CookSession internal constructor(
    private val alerts: CookTimerAlerts,
    private val session: SessionDataStore,
    private val createViewModel: (recipeId: String) -> CookModeViewModel,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var store: ViewModelStore? = null
    private var accountWatch: Job? = null

    private val _current = MutableStateFlow<ActiveCook?>(null)

    val current: StateFlow<ActiveCook?> = _current.asStateFlow()

    /** Starts cooking [recipeId], or carries on if it's the one being cooked. Ends any other. */
    fun start(recipeId: String): ActiveCook {
        _current.value?.let { if (it.recipeId == recipeId) return it }
        end()
        val cook = ActiveCook(recipeId, createViewModel(recipeId))
        store = ViewModelStore().apply { put("cook", cook.viewModel) }
        _current.value = cook
        endWhenAccountChanges()
        return cook
    }

    /** Stops cooking, and silences its timers. */
    fun end() = close(silenceRunning = true)

    /** The cook was saved. A timer still going rings as usual, there's just no bar to see it in. */
    fun finish() = close(silenceRunning = false)

    private fun close(silenceRunning: Boolean) {
        val cook = _current.value ?: return
        val state = cook.viewModel.stateFlow.value
        state.timers
            .filter { silenceRunning || it.isFinished(state.nowMillis) }
            .forEach { alerts.cancel(it.id) }
        _current.value = null
        store?.clear()
        store = null
        accountWatch?.cancel()
        accountWatch = null
    }

    /** The recipe belongs to the account it was started with. */
    private fun endWhenAccountChanges() {
        accountWatch = scope.launch {
            combine(session.observeServerAddress(), session.observeSignedIn(), ::Pair)
                .distinctUntilChanged()
                .drop(1)
                .first()
            end()
        }
    }
}
