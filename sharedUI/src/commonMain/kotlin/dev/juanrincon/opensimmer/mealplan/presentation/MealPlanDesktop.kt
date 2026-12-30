package dev.juanrincon.opensimmer.mealplan.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import dev.juanrincon.opensimmer.core.presentation.StepperPill
import dev.juanrincon.opensimmer.core.presentation.StepperPillSize
import dev.juanrincon.opensimmer.core.presentation.dayTitle
import dev.juanrincon.opensimmer.core.presentation.shortName
import dev.juanrincon.opensimmer.core.presentation.weekRangeLabel
import dev.juanrincon.opensimmer.core.presentation.weekRangeYearLabel
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanEntry
import dev.juanrincon.opensimmer.mealplan.domain.MealType
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanIntent
import dev.juanrincon.opensimmer.mealplan.presentation.orbit.MealPlanState
import dev.juanrincon.opensimmer.search.presentation.SearchButton
import opensimmer.shared.generated.resources.recipes_search
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_edit
import opensimmer.shared.generated.resources.common_fewer_servings
import opensimmer.shared.generated.resources.common_more_servings
import opensimmer.shared.generated.resources.common_recipes
import opensimmer.shared.generated.resources.common_servings_text
import opensimmer.shared.generated.resources.common_today
import opensimmer.shared.generated.resources.meal_plan_add_to_shopping_list
import opensimmer.shared.generated.resources.meal_plan_any_day
import opensimmer.shared.generated.resources.meal_plan_breakfast
import opensimmer.shared.generated.resources.meal_plan_choose_week_or_day
import opensimmer.shared.generated.resources.meal_plan_dinner
import opensimmer.shared.generated.resources.meal_plan_lunch
import opensimmer.shared.generated.resources.meal_plan_meal_plan
import opensimmer.shared.generated.resources.meal_plan_next_week
import opensimmer.shared.generated.resources.meal_plan_no_recipes_planned
import opensimmer.shared.generated.resources.meal_plan_options_for
import opensimmer.shared.generated.resources.meal_plan_pick_a_day_below_then_cook
import opensimmer.shared.generated.resources.meal_plan_pick_a_day_in_the_week
import opensimmer.shared.generated.resources.meal_plan_plan
import opensimmer.shared.generated.resources.meal_plan_plan_a_meal
import opensimmer.shared.generated.resources.meal_plan_previous_week
import opensimmer.shared.generated.resources.meal_plan_remove_from_meal_plan
import opensimmer.shared.generated.resources.meal_plan_sides_and_more
import opensimmer.shared.generated.resources.meal_plan_this_week
import opensimmer.shared.generated.resources.meal_plan_this_week_any_day

private val LabelColumn = 104.dp

/** Desktop: a header with the week cart, a week-long any-day strip, and a day x meal board. */
@Composable
internal fun MealPlanDesktop(
    state: MealPlanState,
    actions: PlanActions,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val drag = remember { PlanDragState() }
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    PlanDragAutoScroll(drag, vertical, horizontal)
    val onDrop: (MealPlanEntry, PlanSlotKey) -> Unit = { entry, slot ->
        val type = slot.typeFor(entry)
        if (entry.isWholeWeek || entry.date != slot.date || entry.type != type) {
            // A new move replaces the previous "Undo" instead of queueing behind it.
            snackbarHostState.currentSnackbarData?.dismiss()
            actions.onEvent(MealPlanIntent.Move(entry.id, slot.date, type))
        }
    }
    Box(modifier.fillMaxSize().background(scheme.surface).onGloballyPositioned { drag.root = it }.planDragCursor(drag)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            DesktopHeader(state, actions)
            if (state.isLoading || state.isRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 32.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.weight(1f).onGloballyPositioned { drag.viewport = it }.verticalScroll(vertical).padding(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 96.dp),
            ) {
                if (state.isOffline) OfflineBanner(onRetry = { actions.onEvent(MealPlanIntent.Refresh) })
                when {
                    state.hasError -> Box(Modifier.fillMaxWidth().height(560.dp)) { ErrorState(onRetry = { actions.onEvent(MealPlanIntent.Refresh) }) }
                    !state.isLoading && state.isEmptyWeek -> EmptyWeek(state, actions, Modifier.fillMaxWidth().heightIn(min = 560.dp))
                    else -> {
                        if (state.anyDayEntries.isNotEmpty()) AnyDayStrip(state, actions, drag, onDrop)
                        WeekBoard(state, actions, drag, horizontal, onDrop)
                    }
                }
            }
        }
        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).widthIn(max = 440.dp))
        PlanDragGhost(drag) { entry -> BoardCard(entry, showType = !entry.type.isMainMeal, canEdit = false, actions = actions) }
    }
}

@Composable
private fun DesktopHeader(state: MealPlanState, actions: PlanActions) {
    val days = state.weekDays
    var cartMenu by remember { mutableStateOf(false) }
    var calendar by remember { mutableStateOf(false) }
    var month by remember(state.selectedDate.year, state.selectedDate.month) { mutableStateOf(state.selectedDate) }
    Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.meal_plan_meal_plan), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            HoverTip(stringResource(Res.string.recipes_search)) { SearchButton() }
            if (state.canEdit && state.weekRecipeEntries.isNotEmpty()) {
                Box {
                    SplitButtonLayout(
                        leadingButton = {
                            SplitButtonDefaults.TonalLeadingButton(onClick = { actions.onAddToList(CartRequestScope.Week, null) }) {
                                Icon(Icons.Rounded.AddShoppingCart, null, modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize))
                                Spacer(Modifier.size(8.dp))
                                Text(stringResource(Res.string.meal_plan_add_to_shopping_list))
                            }
                        },
                        trailingButton = {
                            SplitButtonDefaults.TonalTrailingButton(checked = cartMenu, onCheckedChange = { cartMenu = it }) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(Res.string.meal_plan_choose_week_or_day))
                            }
                        },
                    )
                    DropdownMenu(expanded = cartMenu, onDismissRequest = { cartMenu = false }) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.DateRange, null) },
                            text = {
                                Column {
                                    Text(stringResource(Res.string.meal_plan_this_week))
                                    Text(
                                        weekRangeLabel(days.first(), days.last()) + " · " + pluralStringResource(Res.plurals.common_recipes, state.weekRecipeEntries.size, state.weekRecipeEntries.size),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = { cartMenu = false; actions.onAddToList(CartRequestScope.Week, null) },
                        )
                        val n = state.dayRecipeEntries.size
                        DropdownMenuItem(
                            enabled = n > 0,
                            leadingIcon = { Icon(Icons.Rounded.Today, null) },
                            text = {
                                Column {
                                    Text(state.selectedDate.dayTitle())
                                    Text(
                                        if (n == 0) stringResource(Res.string.meal_plan_no_recipes_planned) else pluralStringResource(Res.plurals.common_recipes, n, n),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = { cartMenu = false; actions.onAddToList(CartRequestScope.Day, null) },
                        )
                        Text(
                            stringResource(Res.string.meal_plan_pick_a_day_in_the_week),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).widthIn(max = 280.dp),
                        )
                    }
                }
            }
            if (state.canEdit) {
                Button(onClick = { actions.onPlan(MealType.Dinner, state.selectedDate) }) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(Res.string.meal_plan_plan_a_meal))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box {
                TextButton(onClick = { calendar = true }) {
                    Icon(Icons.Rounded.CalendarMonth, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(weekRangeYearLabel(days.first(), days.last()), style = MaterialTheme.typography.titleMedium)
                    Icon(Icons.Rounded.KeyboardArrowDown, null)
                }
                DropdownMenu(expanded = calendar, onDismissRequest = { calendar = false }) {
                    Box(Modifier.width(344.dp).padding(horizontal = 8.dp)) {
                        MonthCalendar(
                            month = month,
                            firstDay = state.firstDay,
                            selected = state.selectedDate,
                            today = state.today,
                            plannedDays = state.plannedDays,
                            onSelect = { calendar = false; month = it; actions.onEvent(MealPlanIntent.SelectDate(it)) },
                            onMonthChange = { month = it },
                        )
                    }
                }
            }
            HoverTip(stringResource(Res.string.meal_plan_previous_week)) {
                IconButton(onClick = { actions.onEvent(MealPlanIntent.StepWeeks(-1)) }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = stringResource(Res.string.meal_plan_previous_week))
                }
            }
            HoverTip(stringResource(Res.string.meal_plan_next_week)) {
                IconButton(onClick = { actions.onEvent(MealPlanIntent.StepWeeks(1)) }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = stringResource(Res.string.meal_plan_next_week))
                }
            }
            TextButton(onClick = { actions.onEvent(MealPlanIntent.GoToToday) }) { Text(stringResource(Res.string.common_today)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HoverTip(text: String, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
        content = content,
    )
}

@Composable
private fun AnyDayStrip(
    state: MealPlanState,
    actions: PlanActions,
    drag: PlanDragState,
    onDrop: (MealPlanEntry, PlanSlotKey) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.DateRange, null, tint = scheme.primary, modifier = Modifier.size(18.dp))
            Text(stringResource(Res.string.meal_plan_this_week_any_day), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
            Text(stringResource(Res.string.meal_plan_pick_a_day_below_then_cook), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            state.anyDayEntries.forEach { entry -> key(entry.id) {
                val recipe = entry.recipe
                val shape = RoundedCornerShape(12.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.width(400.dp).alpha(drag.alphaOf(entry)).planDraggable(entry, drag, state.canEdit, onDrop).clip(shape).background(scheme.surfaceContainerLow)
                        .border(1.dp, scheme.outlineVariant, shape)
                        .then(if (recipe != null) Modifier.clickable { actions.onOpenRecipe(recipe.id) } else Modifier)
                        .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                ) {
                    Thumb(recipe?.image, 56)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(Res.string.meal_plan_any_day, entry.type.label()), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        Text(
                            recipe?.name ?: entry.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (state.canEdit) {
                        FilledTonalButton(
                            onClick = { actions.onEvent(MealPlanIntent.CookOnSelectedDay(entry.id)) },
                            // A button, not a place to grab the card.
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Default),
                        ) {
                            Icon(Icons.Rounded.Restaurant, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(cookLabelFor(state))
                        }
                        EntryMenu(entry, actions)
                    }
                }
            } }
        }
    }
}

@Composable
private fun Thumb(image: String?, size: Int) {
    val scheme = MaterialTheme.colorScheme
    if (image != null) {
        SubcomposeAsyncImage(
            model = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size.dp).clip(RoundedCornerShape(8.dp)).background(scheme.surfaceContainer),
        )
    } else {
        Box(Modifier.size(size.dp).clip(RoundedCornerShape(8.dp)).background(scheme.surfaceContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, tint = scheme.onSurfaceVariant)
        }
    }
}

/** The ⋮ menu: servings live inside it on desktop. */
@Composable
private fun EntryMenu(entry: MealPlanEntry, actions: PlanActions, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val title = entry.recipe?.name ?: entry.title
    // The card around it shows a grab hand; this is a button, so it gets the normal pointer back.
    Box(modifier.pointerHoverIcon(PointerIcon.Default)) {
        IconButton(onClick = { open = true }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(Res.string.meal_plan_options_for, title), modifier = Modifier.size(20.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.common_edit)) },
                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                onClick = { open = false; actions.onEdit(entry) },
            )
            val servings = entry.servings
            if (servings != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp).widthIn(min = 240.dp),
                ) {
                    Icon(Icons.Rounded.Group, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(Res.string.common_servings_text), modifier = Modifier.weight(1f))
                    StepperPill(
                        label = formatServings(servings),
                        onDecrease = { actions.onEvent(MealPlanIntent.ChangeServings(entry.id, -1)) },
                        onIncrease = { actions.onEvent(MealPlanIntent.ChangeServings(entry.id, 1)) },
                        decreaseDescription = stringResource(Res.string.common_fewer_servings),
                        increaseDescription = stringResource(Res.string.common_more_servings),
                        canDecrease = servings > 1.0,
                        size = StepperPillSize.Compact,
                        labelMinWidth = 28.dp,
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.meal_plan_add_to_shopping_list)) },
                    leadingIcon = { Icon(Icons.Rounded.AddShoppingCart, null) },
                    onClick = { open = false; actions.onAddToList(CartRequestScope.Entry, entry.id) },
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.meal_plan_remove_from_meal_plan)) },
                leadingIcon = { Icon(Icons.Outlined.EventBusy, null) },
                onClick = { open = false; actions.onEvent(MealPlanIntent.Remove(entry.id)) },
            )
        }
    }
}

private val BoardRows = listOf(
    Res.string.meal_plan_breakfast to listOf(MealType.Breakfast),
    Res.string.meal_plan_lunch to listOf(MealType.Lunch),
    Res.string.meal_plan_dinner to listOf(MealType.Dinner),
    Res.string.meal_plan_sides_and_more to listOf(MealType.Side, MealType.Snack, MealType.Drink, MealType.Dessert),
)

@Composable
private fun WeekBoard(
    state: MealPlanState,
    actions: PlanActions,
    drag: PlanDragState,
    horizontal: ScrollState,
    onDrop: (MealPlanEntry, PlanSlotKey) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // Below ~1100dp the board keeps its width and scrolls sideways. The width must be explicit:
    // the columns use weight, which collapses under the scroll container's unbounded width.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val boardWidth = if (maxWidth > 1000.dp) maxWidth else 1000.dp
        Box(Modifier.fillMaxWidth().horizontalScroll(horizontal)) {
        Column(Modifier.width(boardWidth)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.width(LabelColumn))
                state.weekDays.forEach { day ->
                    val selected = day == state.selectedDate
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.weight(1f).height(72.dp)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                            .background(if (selected) scheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent)
                            .clickable { actions.onEvent(MealPlanIntent.SelectDate(day)) },
                    ) {
                        Text(day.dayOfWeek.shortName(), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(40.dp).clip(CircleShape)
                                .background(if (selected) scheme.primary else Color.Transparent)
                                .then(if (day == state.today && !selected) Modifier.border(1.5.dp, scheme.primary, CircleShape) else Modifier),
                        ) {
                            Text(
                                day.day.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) scheme.onPrimary else scheme.onSurface,
                            )
                        }
                    }
                }
            }
            BoardRows.forEachIndexed { rowIndex, [label, types] ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                ) {
                    Row(
                        Modifier.width(LabelColumn).padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(types.first().icon(), null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
                    }
                    state.weekDays.forEach { day ->
                        val entries = state.entries.filter { !it.isWholeWeek && it.date == day && it.type in types }
                        BoardCell(
                            slot = PlanSlotKey(day, types),
                            drag = drag,
                            onDrop = onDrop,
                            entries = entries,
                            selected = day == state.selectedDate,
                            canEdit = state.canEdit,
                            showTypes = types.size > 1,
                            isLastRow = rowIndex == BoardRows.lastIndex,
                            // "Sides and more" starts on Side; the meal can be changed in the dialog.
                            onPlan = { actions.onPlan(types.first(), day) },
                            actions = actions,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun BoardCell(
    slot: PlanSlotKey,
    drag: PlanDragState,
    onDrop: (MealPlanEntry, PlanSlotKey) -> Unit,
    entries: List<MealPlanEntry>,
    selected: Boolean,
    canEdit: Boolean,
    showTypes: Boolean,
    isLastRow: Boolean,
    onPlan: () -> Unit,
    actions: PlanActions,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.heightIn(min = 120.dp).fillMaxHeight()
            .planDropSlot(slot, drag)
            // The last row closes the selected column with rounded bottom corners, like the header's top.
            .background(
                if (selected) scheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
                if (isLastRow) RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp) else RoundedCornerShape(0.dp),
            )
            .then(
                if (drag.target == slot) {
                    Modifier.background(scheme.primary.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .border(2.dp, scheme.primary, RoundedCornerShape(12.dp))
                } else Modifier,
            )
            .hoverable(interaction)
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 12.dp),
    ) {
        entries.forEach { entry ->
            key(entry.id) {
                BoardCard(
                    entry, showTypes, canEdit, actions,
                    Modifier.alpha(drag.alphaOf(entry)).planDraggable(entry, drag, canEdit, onDrop),
                )
            }
        }
        // The slot shows on the selected day, and on any empty cell under the pointer.
        if (canEdit && entries.isEmpty() && (selected || (hovered && drag.entry == null))) PlanSlot(stringResource(Res.string.meal_plan_plan), onClick = onPlan)
    }
}

@Composable
private fun BoardCard(
    entry: MealPlanEntry,
    showType: Boolean,
    canEdit: Boolean,
    actions: PlanActions,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val recipe = entry.recipe
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.fillMaxWidth().clip(shape).background(scheme.surface).border(1.dp, scheme.outlineVariant, shape)
            // The whole card opens the recipe; notes aren't clickable. The ⋮ button handles its own taps.
            .then(if (recipe != null) Modifier.clickable { actions.onOpenRecipe(recipe.id) } else Modifier),
    ) {
        Column {
            if (recipe != null) {
                SubcomposeAsyncImage(
                    model = recipe.image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(84.dp).background(scheme.surfaceContainer),
                )
            }
            Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showType) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(entry.type.icon(), null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                        Text(entry.type.label(), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
                Text(
                    recipe?.name ?: entry.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = entry.servings?.let { servingsLabel(it) } ?: entry.text.takeIf { it.isNotBlank() }
                if (meta != null) {
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (canEdit) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).clip(CircleShape)
                    .background(scheme.surface.copy(alpha = 0.85f)),
            ) { EntryMenu(entry, actions) }
        }
    }
}
