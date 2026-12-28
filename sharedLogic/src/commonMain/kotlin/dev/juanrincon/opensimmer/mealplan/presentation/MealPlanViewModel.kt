package dev.juanrincon.opensimmer.mealplan.presentation

import androidx.lifecycle.ViewModel
import dev.juanrincon.opensimmer.core.presentation.StringKey
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asUiText
import dev.juanrincon.opensimmer.core.presentation.displayName
import dev.juanrincon.opensimmer.core.presentation.uiText
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanDraft
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanRepository
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanIntent
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanSideEffect
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanState
import dev.juanrincon.opensimmer.recipes.domain.LoadingResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Job
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer
import kotlin.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class MealPlanViewModel(
    private val repository: MealPlanRepository,
    clock: Clock = Clock.System,
    zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
    /** The day to open on, e.g. from a reminder; today when null. */
    initialDate: LocalDate? = null,
) : OrbitContainerHost<MealPlanState, MealPlanState, MealPlanSideEffect>, ViewModel() {

    private val today = clock.todayIn(zone)

    /** What is being viewed: the selected date and the week start it implies. */
    private val view = MutableStateFlow((initialDate ?: today) to DayOfWeek.MONDAY)

    override val container: OrbitContainer<MealPlanState, MealPlanState, MealPlanSideEffect> =
        orbitContainer(initialState = MealPlanState(today = today, selectedDate = initialDate ?: today)) {
            observeFirstDay()
            observePlan()
            refreshPreferences()
        }

    // Concrete, non-generic accessors for Swift.
    val stateFlow: StateFlow<MealPlanState> get() = container.stateFlow
    @Suppress("unused") // Used from Swift
    val sideEffectFlow: Flow<MealPlanSideEffect> get() = container.sideEffectFlow

    fun onEvent(event: MealPlanIntent) {
        when (event) {
            is MealPlanIntent.SelectDate -> select(event.date)
            MealPlanIntent.GoToToday -> select(today)
            is MealPlanIntent.StepWeeks -> select(container.stateFlow.value.selectedDate.plusDays(7 * event.weeks))
            MealPlanIntent.Refresh -> refresh()
            is MealPlanIntent.ChangeServings -> changeServings(event.entryId, event.delta)
            is MealPlanIntent.CookOnSelectedDay -> cook(event.entryId)
            is MealPlanIntent.Move -> move(event.entryId, event.date, event.type)
            is MealPlanIntent.Remove -> remove(event.entryId)
            is MealPlanIntent.UndoRemove -> undoRemove(event.entry)
            is MealPlanIntent.UndoMove -> undoMove(event.entry)
        }
    }

    /** For SwiftUI's `.refreshable`; Compose sends [MealPlanIntent.Refresh]. */
    @Suppress("unused") // Used from Swift
    suspend fun refreshAndAwait() {
        refresh().join()
    }

    private fun select(date: LocalDate) {
        view.value = date to view.value.second
        intent { reduce { state.copy(selectedDate = date) } }
    }

    private fun observeFirstDay() = intent {
        repository.observeFirstDayOfWeek().collect { first ->
            view.value = view.value.first to first
            reduce { state.copy(firstDay = first) }
        }
    }

    private fun refreshPreferences() = intent { repository.refreshFirstDayOfWeek() }

    /** The cached window is the month grid around the selected date, so the calendar dots work. */
    private fun observePlan() = intent {
        view.map { [date, first] -> date.monthGridStart(first) }
            .distinctUntilChanged()
            .flatMapLatest { start ->
                reduce { state.copy(isLoading = true, hasError = false, isOffline = false) }
                repository.observe(start, start.plusDays(MONTH_GRID_DAYS - 1))
            }
            .collect { result ->
                result.fold(
                    ifLeft = {
                        val hasData = state.entries.isNotEmpty()
                        reduce {
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                isOffline = hasData,
                                hasError = !hasData,
                            )
                        }
                    },
                    ifRight = { loading ->
                        when (loading) {
                            LoadingResult.Loading -> reduce { state.copy(isLoading = true) }
                            LoadingResult.Refreshing -> reduce { state.copy(isRefreshing = true) }
                            // A failure inside this refresh already set isOffline/hasError.
                            LoadingResult.RefreshComplete -> reduce { state.copy(isRefreshing = false) }
                            is LoadingResult.Loaded -> reduce {
                                state.copy(entries = loading.data, isLoading = false)
                            }
                        }
                    },
                )
            }
    }

    private fun refresh(): Job = intent {
        if (state.isPullRefreshing) return@intent
        reduce { state.copy(isPullRefreshing = true) }
        val start = state.selectedDate.monthGridStart(state.firstDay)
        repository.refresh(start, start.plusDays(MONTH_GRID_DAYS - 1)).fold(
            ifLeft = {
                val hasData = state.entries.isNotEmpty()
                reduce { state.copy(isOffline = hasData, hasError = !hasData) }
                if (hasData) postSideEffect(MealPlanSideEffect.ShowMessage(UiText.Resource(StringKey.MealPlanLoadFailed)))
            },
            ifRight = { reduce { state.copy(isOffline = false, hasError = false) } },
        )
        reduce { state.copy(isPullRefreshing = false) }
    }

    private fun changeServings(entryId: Int, delta: Int) = intent {
        if (!state.canEdit) return@intent
        val entry = state.entries.firstOrNull { it.id == entryId } ?: return@intent
        val recipe = entry.recipe ?: return@intent
        val current = recipe.servings * entry.recipeScale
        val next = (current + delta).coerceAtLeast(1.0)
        if (next == current) return@intent
        repository.update(entry.copy(recipeScale = next / recipe.servings)).onLeft {
            postSideEffect(MealPlanSideEffect.ShowMessage(UiText.Resource(StringKey.MealPlanSaveFailed)))
        }
    }

    private fun cook(entryId: Int) {
        val state = container.stateFlow.value
        val entry = state.entries.firstOrNull { it.id == entryId && it.isWholeWeek } ?: return
        move(entryId, state.selectedDate, entry.type)
    }

    /** Shows the entry in its new place right away, and puts it back if the server refuses. */
    private fun move(entryId: Int, day: LocalDate, type: MealType) = intent {
        if (!state.canEdit) return@intent
        val entry = state.entries.firstOrNull { it.id == entryId } ?: return@intent
        val moved = entry.copy(date = day, endDate = null, type = type)
        if (moved == entry) return@intent
        reduce { state.copy(entries = state.entries.map { if (it.id == entryId) moved else it }) }
        repository.update(moved).fold(
            ifLeft = {
                // Only undo our own change: a refresh or a later move may have replaced it.
                reduce { state.copy(entries = state.entries.map { if (it == moved) entry else it }) }
                postSideEffect(MealPlanSideEffect.ShowMessage(UiText.Resource(StringKey.MealPlanSaveFailed)))
            },
            ifRight = {
                val dayLabel = if (day == state.today) uiText(StringKey.TodayInline) else day.dayOfWeek.displayName().asUiText()
                postSideEffect(
                    MealPlanSideEffect.ShowUndo(
                        uiText(StringKey.MealPlanMoved, uiText(type.inlineName()), dayLabel),
                        MealPlanIntent.UndoMove(entry),
                    )
                )
            },
        )
    }

    private fun remove(entryId: Int) = intent {
        if (!state.canEdit) return@intent
        val entry = state.entries.firstOrNull { it.id == entryId } ?: return@intent
        repository.remove(entryId).fold(
            ifLeft = {
                postSideEffect(MealPlanSideEffect.ShowMessage(UiText.Resource(StringKey.MealPlanSaveFailed)))
            },
            ifRight = {
                postSideEffect(
                    MealPlanSideEffect.ShowUndo(
                        uiText(StringKey.MealPlanRemoved, entry.recipe?.name ?: entry.title),
                        MealPlanIntent.UndoRemove(entry),
                    )
                )
            },
        )
    }

    private fun undoRemove(entry: MealPlanEntry) = intent {
        repository.add(
            MealPlanDraft(
                date = entry.date,
                endDate = entry.endDate,
                type = entry.type,
                title = entry.title,
                text = entry.text,
                recipeId = entry.recipe?.id,
                recipeScale = entry.recipeScale,
            )
        ).onLeft {
            postSideEffect(MealPlanSideEffect.ShowMessage(UiText.Resource(StringKey.MealPlanSaveFailed)))
        }
    }

    private fun undoMove(entry: MealPlanEntry) = intent {
        repository.update(entry).onLeft {
            postSideEffect(MealPlanSideEffect.ShowMessage(UiText.Resource(StringKey.MealPlanSaveFailed)))
        }
    }
}

/** The meal inside a sentence: "Moved to dinner today". */
private fun MealType.inlineName(): StringKey = when (this) {
    MealType.Breakfast -> StringKey.MealBreakfastInline
    MealType.Lunch -> StringKey.MealLunchInline
    MealType.Dinner -> StringKey.MealDinnerInline
    MealType.Side -> StringKey.MealSideInline
    MealType.Snack -> StringKey.MealSnackInline
    MealType.Drink -> StringKey.MealDrinkInline
    MealType.Dessert -> StringKey.MealDessertInline
}
