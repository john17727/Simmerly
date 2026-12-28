package dev.juanrincon.opensimmer.recipes.share.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.opensimmer.recipes.imports.domain.RecipeImporter
import dev.juanrincon.opensimmer.recipes.share.domain.RecipeShareRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * Sharing one recipe, as a link the server makes or as text built on the device. The text itself
 * comes from [shareText], since it follows the servings set on the recipe page.
 */
class RecipeShareViewModel(
    private val recipeId: String,
    private val repository: RecipeShareRepository,
    private val importer: RecipeImporter,
    private val clock: Clock = Clock.System,
    private val zone: () -> TimeZone = { TimeZoneContext.System.currentTimeZone() },
    private val onlineCheckMillis: Long = 3_000,
) : OrbitContainerHost<RecipeShareState, RecipeShareState, Nothing>, ViewModel() {

    override val container: OrbitContainer<RecipeShareState, RecipeShareState, Nothing> =
        orbitContainer(initialState = RecipeShareState(today = clock.todayIn(zone())))

    // Concrete, non-generic accessor for Swift — see WelcomeViewModel for why it is needed.
    val stateFlow: StateFlow<RecipeShareState> get() = container.stateFlow

    private var loadJob: Job? = null

    /** Once someone chooses a tab, going offline no longer moves them to the other one. */
    private var pickedTab = false

    fun onEvent(event: RecipeShareIntent) {
        when (event) {
            RecipeShareIntent.Opened -> open()
            RecipeShareIntent.Closed -> loadJob?.cancel()
            is RecipeShareIntent.TabSelected -> {
                pickedTab = true
                intent { reduce { state.copy(tab = event.tab, banner = null) } }
            }

            is RecipeShareIntent.SpanSelected -> intent { reduce { state.copy(span = event.span) } }
            is RecipeShareIntent.DatePicked -> intent {
                reduce { state.copy(span = ShareSpan.PickedDate, pickedDate = maxOf(event.date, state.today)) }
            }
            RecipeShareIntent.CreateLink -> createLink()

            RecipeShareIntent.MoreClicked -> intent {
                reduce { if (state.links.size > 1) state.copy(step = ShareStep.List, banner = null) else state.newLink() }
            }
            RecipeShareIntent.NewLinkClicked -> intent { reduce { state.newLink() } }
            is RecipeShareIntent.LinkOpened -> intent {
                reduce { state.copy(step = ShareStep.Ready, currentId = event.id, banner = null) }
            }
            RecipeShareIntent.ListLinkCopied -> intent { reduce { state.copy(banner = ShareBanner.LinkCopied) } }

            is RecipeShareIntent.TurnOffRequested -> intent {
                reduce { state.copy(turningOffId = event.id, turnOffFailed = false) }
            }
            RecipeShareIntent.TurnOffDismissed -> intent {
                if (!state.isTurningOff) reduce { state.copy(turningOffId = null) }
            }
            RecipeShareIntent.TurnOffConfirmed -> turnOff()

            RecipeShareIntent.ToggleIngredients -> toggle { it.copy(ingredients = !it.ingredients) }
            RecipeShareIntent.ToggleSteps -> toggle { it.copy(steps = !it.steps) }
            RecipeShareIntent.ToggleOriginalLink -> toggle { it.copy(originalLink = !it.originalLink) }
        }
    }

    private fun open() {
        pickedTab = false
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val host = repository.serverHost()
            intent { reduce { RecipeShareState(today = clock.todayIn(zone()), host = host) } }.join()
            if (load()) return@launch
            // Offline: keep trying for as long as Share is open.
            do delay(onlineCheckMillis.milliseconds) while (!importer.isServerReachable())
            load()
        }
    }

    /** Whether the server answered at all. */
    private suspend fun load(): Boolean {
        val result = repository.links(recipeId)
        // A server that answers with an error can still make a link, so only silence counts as offline.
        val offline = result.isLeft() && !importer.isServerReachable()
        intent {
            reduce {
                if (offline) {
                    state.copy(
                        isOffline = true,
                        step = ShareStep.New,
                        tab = if (pickedTab) state.tab else ShareTab.Text,
                    )
                } else {
                    val links = result.getOrNull().orEmpty().map { it.toUi(state.today, zone()) }
                    state.copy(isOffline = false).showLinks(links)
                }
            }
        }.join()
        return !offline
    }

    private fun createLink() = intent {
        if (state.isCreating || state.isOffline) return@intent
        reduce { state.copy(isCreating = true, createFailed = false) }
        repository.create(recipeId, state.lastDay).fold(
            ifLeft = { reduce { state.copy(isCreating = false, createFailed = true) } },
            ifRight = { link ->
                reduce {
                    state.copy(
                        isCreating = false,
                        links = listOf(link.toUi(state.today, zone())) + state.links,
                        currentId = link.id,
                        step = ShareStep.Ready,
                        banner = null,
                    )
                }
            },
        )
    }

    private fun turnOff() = intent {
        val id = state.turningOffId ?: return@intent
        if (state.isTurningOff) return@intent
        reduce { state.copy(isTurningOff = true, turnOffFailed = false) }
        repository.turnOff(id).fold(
            ifLeft = { reduce { state.copy(isTurningOff = false, turnOffFailed = true) } },
            ifRight = {
                reduce {
                    state.copy(isTurningOff = false, turningOffId = null, banner = ShareBanner.LinkTurnedOff)
                        .showLinks(state.links.filterNot { it.id == id })
                }
            },
        )
    }

    /** At least the ingredients or the steps stay in. */
    private fun toggle(change: (ShareParts) -> ShareParts) = intent {
        reduce {
            val parts = change(state.parts)
            if (parts.ingredients || parts.steps) state.copy(parts = parts) else state
        }
    }
}

/** One working link opens on it, instead of offering to make another. */
private fun RecipeShareState.showLinks(links: List<ShareLinkUi>) = copy(
    links = links,
    currentId = links.firstOrNull()?.id,
    step = when (links.size) {
        0 -> ShareStep.New
        1 -> ShareStep.Ready
        else -> ShareStep.List
    },
)

private fun RecipeShareState.newLink() =
    copy(step = ShareStep.New, span = ShareSpan.Month, pickedDate = null, createFailed = false, banner = null)
