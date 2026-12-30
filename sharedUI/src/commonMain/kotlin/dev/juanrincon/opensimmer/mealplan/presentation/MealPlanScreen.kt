package dev.juanrincon.opensimmer.mealplan.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import dev.juanrincon.opensimmer.core.presentation.dayTitle
import dev.juanrincon.opensimmer.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.opensimmer.core.presentation.weekRangeLabel
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.CartScope
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanAddArgs
import dev.juanrincon.opensimmer.search.presentation.SearchButton
import kotlinx.coroutines.launch
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanIntent
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanSideEffect
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanState
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.result.ResultEffect
import dev.juanrincon.opensimmer.mealplan.presentation.navigation.MealPlanDestinations
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_today
import opensimmer.shared.generated.resources.common_undo
import opensimmer.shared.generated.resources.common_view_list
import opensimmer.shared.generated.resources.meal_plan_jump_to_a_date
import opensimmer.shared.generated.resources.meal_plan_meal_plan
import opensimmer.shared.generated.resources.meal_plan_next_week
import opensimmer.shared.generated.resources.meal_plan_previous_week
import opensimmer.shared.generated.resources.meal_plan_this_week

/** The Meal plan tab on a phone: week strip, any-day entries, and the selected day's meals. */
@Composable
fun MealPlanRoute(
    onOpenRecipe: (recipeId: String) -> Unit,
    onOpenShoppingList: (listId: String) -> Unit,
    onOpenCart: (MealPlanDestinations.Cart) -> Unit,
    modifier: Modifier = Modifier,
    /** The day to show; today when null. The plan follows it when it changes. */
    date: LocalDate? = null,
    /** The day shown, as the user moves around, so the back stack's key can follow it. */
    onDateChanged: (LocalDate) -> Unit = {},
    viewModel: MealPlanViewModel = koinViewModel { if (date != null) parametersOf(date) else parametersOf() },
) {
    val state by viewModel.collectAsState()
    LaunchedEffect(date) {
        if (date != null && date != viewModel.stateFlow.value.selectedDate) {
            viewModel.onEvent(MealPlanIntent.SelectDate(date))
        }
    }
    LaunchedEffect(state.selectedDate) { onDateChanged(state.selectedDate) }
    val snackbarHostState = remember { SnackbarHostState() }
    var addArgs by remember { mutableStateOf<MealPlanAddArgs?>(null) }
    var showCalendar by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    ResultEffect<MealPlanCartResult> { result ->
        when (result) {
            is MealPlanCartResult.Added -> scope.launch {
                val action = snackbarHostState.showSnackbar(
                    message = result.message.asStringSuspend(),
                    actionLabel = getString(Res.string.common_view_list),
                    duration = SnackbarDuration.Long,
                )
                if (action == SnackbarResult.ActionPerformed) onOpenShoppingList(result.listId)
            }
            is MealPlanCartResult.Message -> scope.launch {
                snackbarHostState.showSnackbar(result.message.asStringSuspend())
            }
        }
    }

    viewModel.collectSideEffect { effect ->
        when (effect) {
            is MealPlanSideEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message.asStringSuspend())
            is MealPlanSideEffect.ShowUndo -> {
                val result = snackbarHostState.showSnackbar(
                    message = effect.message.asStringSuspend(),
                    actionLabel = getString(Res.string.common_undo),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.onEvent(effect.undo)
            }
        }
    }

    val actions = PlanActions(
        onEvent = viewModel::onEvent,
        onOpenRecipe = onOpenRecipe,
        onPlan = { type, date -> addArgs = MealPlanAddArgs(date = date, type = type) },
        onEdit = { entry ->
            addArgs = MealPlanAddArgs(date = state.selectedDate, type = entry.type, entryId = entry.id)
        },
        onAddToList = { scope, entryId ->
            onOpenCart(
                MealPlanDestinations.Cart(
                    date = state.selectedDate,
                    scope = if (scope == CartRequestScope.Week) CartScope.Week else CartScope.Day,
                    entryId = entryId,
                )
            )
        },
    )
    MealPlanScreen(state, actions, snackbarHostState, onOpenCalendar = { showCalendar = true }, modifier = modifier)

    if (showCalendar) {
        MealPlanCalendarSheet(
            selected = state.selectedDate,
            today = state.today,
            firstDay = state.firstDay,
            plannedDays = state.plannedDays,
            onSelect = { viewModel.onEvent(MealPlanIntent.SelectDate(it)); showCalendar = false },
            onToday = { viewModel.onEvent(MealPlanIntent.GoToToday); showCalendar = false },
            onDismiss = { showCalendar = false },
        )
    }
    addArgs?.let { args ->
        MealPlanAddSheet(
            args = args,
            plannedDays = state.plannedDays,
            onDismiss = { addArgs = null },
            onSaved = { entry ->
                addArgs = null
                // Follow the entry so the user sees what they just planned.
                if (!entry.isWholeWeek && entry.date != state.selectedDate) {
                    viewModel.onEvent(MealPlanIntent.SelectDate(entry.date))
                }
            },
        )
    }
}

/** Which "Add to shopping list" a button opens: the day, the week, or one entry. */
enum class CartRequestScope { Day, Week, Entry }

@Composable
internal fun MealPlanScreen(
    state: MealPlanState,
    actions: PlanActions,
    snackbarHostState: SnackbarHostState,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        isTwoPaneWidth() -> MealPlanDesktop(state, actions, snackbarHostState, modifier)
        isMediumWidthOrWider() -> MealPlanFoldable(state, actions, snackbarHostState, modifier)
        else -> MealPlanPhone(state, actions, snackbarHostState, onOpenCalendar, modifier)
    }
}

@Composable
internal fun MealPlanPhone(
    state: MealPlanState,
    actions: PlanActions,
    snackbarHostState: SnackbarHostState,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val onEvent = actions.onEvent
    val scheme = MaterialTheme.colorScheme
    // Same behaviour as Recipes and Shopping lists: the large title collapses and the bar slides away on scroll.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = scheme.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(Res.string.meal_plan_meal_plan)) },
                actions = {
                    SearchButton()
                    IconButton(onClick = onOpenCalendar) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = stringResource(Res.string.meal_plan_jump_to_a_date))
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        // The week strip stays put under the bar; once the bar has slid away it keeps clear of the status bar.
        val topInset = (statusBarTop - paddingValues.calculateTopPadding()).coerceAtLeast(0.dp)
        Column(Modifier.fillMaxSize().padding(paddingValues).padding(top = topInset)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            ) {
                Text(
                    weekRangeLabel(state.weekDays.first(), state.weekDays.last()),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onEvent(MealPlanIntent.GoToToday) }) { Text(stringResource(Res.string.common_today)) }
                IconButton(onClick = { onEvent(MealPlanIntent.StepWeeks(-1)) }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = stringResource(Res.string.meal_plan_previous_week))
                }
                IconButton(onClick = { onEvent(MealPlanIntent.StepWeeks(1)) }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = stringResource(Res.string.meal_plan_next_week))
                }
            }
            SwipeableWeekStrip(state, onEvent)
            androidx.compose.material3.HorizontalDivider(color = scheme.outlineVariant)
            if (state.isLoading || state.isRefreshing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            when {
                state.hasError -> ErrorState(onRetry = { onEvent(MealPlanIntent.Refresh) })

                else -> PullToRefreshBox(
                    isRefreshing = state.isPullRefreshing,
                    onRefresh = { onEvent(MealPlanIntent.Refresh) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    PlanList(state, actions)
                }
            }
        }
    }
}

@Composable
private fun PlanList(state: MealPlanState, actions: PlanActions) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (state.isOffline) {
            item(key = "offline") { OfflineBanner(onRetry = { actions.onEvent(MealPlanIntent.Refresh) }) }
        }
        if (!state.isLoading && state.isEmptyWeek) {
            item(key = "empty") { EmptyWeek(state, actions) }
            return@LazyColumn
        }
        anyDayItems(state, actions, title = Res.string.meal_plan_this_week)
        item(key = "dayTitle") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(state.selectedDate.dayTitle(), style = MaterialTheme.typography.headlineSmall)
                if (state.selectedDate == state.today) TodayBadge()
                Spacer(Modifier.weight(1f))
                DayCartButton(state, actions)
            }
        }
        daySectionItems(state, actions)
    }
}


/** Weeks either side of today that the strip can be swiped through. */
private const val WEEKS_EACH_WAY = 520

/**
 * The week strip as a pager: swiping moves to the next or previous week and keeps the weekday
 * selected, like the arrows do. Selecting a date elsewhere (arrows, calendar, Today) scrolls it.
 */
@Composable
private fun SwipeableWeekStrip(state: MealPlanState, onEvent: (MealPlanIntent) -> Unit) {
    val baseWeek = remember(state.today, state.firstDay) { state.today.startOfWeek(state.firstDay) }
    fun pageFor(date: LocalDate): Int =
        WEEKS_EACH_WAY + baseWeek.daysUntil(date.startOfWeek(state.firstDay)) / 7
    val targetPage = pageFor(state.selectedDate)
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = targetPage,
        pageCount = { WEEKS_EACH_WAY * 2 + 1 },
    )
    val currentTarget by androidx.compose.runtime.rememberUpdatedState(targetPage)
    val currentOnEvent by androidx.compose.runtime.rememberUpdatedState(onEvent)

    // Selection moved by something other than a swipe: bring the strip to that week.
    androidx.compose.runtime.LaunchedEffect(targetPage) {
        if (pagerState.currentPage != targetPage) pagerState.animateScrollToPage(targetPage)
    }
    // A swipe settled on another week: select the same weekday there.
    androidx.compose.runtime.LaunchedEffect(pagerState) {
        androidx.compose.runtime.snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != currentTarget) currentOnEvent(MealPlanIntent.StepWeeks(page - currentTarget))
        }
    }
    androidx.compose.foundation.pager.HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth()) { page ->
        val start = baseWeek.plusDays((page - WEEKS_EACH_WAY) * 7)
        WeekStrip(
            days = start.weekDays(state.firstDay),
            selected = state.selectedDate,
            today = state.today,
            plannedDays = state.plannedDays,
            onSelect = { onEvent(MealPlanIntent.SelectDate(it)) },
        )
    }
}
