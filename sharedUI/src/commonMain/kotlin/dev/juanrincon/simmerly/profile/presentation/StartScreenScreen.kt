package dev.juanrincon.simmerly.profile.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.juanrincon.simmerly.core.presentation.OutlinedSurface
import dev.juanrincon.simmerly.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.simmerly.settings.domain.MealPlanStart
import dev.juanrincon.simmerly.settings.domain.ShoppingStart
import dev.juanrincon.simmerly.settings.domain.StartScreen
import dev.juanrincon.simmerly.settings.presentation.StartScreenViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.*

/** Start screen as its own phone screen. */
@Composable
fun StartScreenScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StartScreenViewModel = koinViewModel(),
) {
    SubScreenScaffold(
        title = stringResource(Res.string.profile_row_start_screen),
        onBack = onBack,
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        StartScreenContent(
            viewModel,
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        )
    }
}

/** The Start screen setting without a header, so the two-pane layout can supply its own. */
@Composable
fun StartScreenContent(
    viewModel: StartScreenViewModel = koinViewModel(),
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.settings.collectAsState()
    val recentList by viewModel.recentListName.collectAsState()
    StartScreenBody(
        start = settings.startScreen,
        mealPlanStart = settings.mealPlanStart,
        shoppingStart = settings.shoppingStart,
        recentListName = recentList,
        onStart = viewModel::onStartScreenSelected,
        onMealPlanStart = viewModel::onMealPlanStartSelected,
        onShoppingStart = viewModel::onShoppingStartSelected,
        modifier = modifier,
    )
}

@Composable
internal fun StartScreenBody(
    start: StartScreen,
    mealPlanStart: MealPlanStart,
    shoppingStart: ShoppingStart,
    recentListName: String?,
    onStart: (StartScreen) -> Unit,
    onMealPlanStart: (MealPlanStart) -> Unit,
    onShoppingStart: (ShoppingStart) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.fillMaxWidth().padding(bottom = 32.dp),
    ) {
        Text(
            stringResource(Res.string.start_screen_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        // Two cards a row, in the order of the bottom bar's tabs where they have one.
        val options = listOf(StartScreen.MealPlan, StartScreen.Recipes, StartScreen.ShoppingList, StartScreen.LastScreen)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.selectableGroup()) {
            options.chunked(2).forEach { pair ->
                // Even heights per row, like a grid, whichever card's line wraps.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                ) {
                    pair.forEach { option ->
                        StartCard(
                            option = option,
                            selected = option == start,
                            mockTitle = when (option) {
                                StartScreen.ShoppingList -> recentListName
                                    ?.takeIf { shoppingStart == ShoppingStart.RecentList }
                                    ?: stringResource(option.label())
                                StartScreen.LastScreen -> stringResource(Res.string.start_screen_mock_last)
                                else -> stringResource(option.label())
                            },
                            onClick = { onStart(option) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }

        AnimatedContent(
            targetState = start,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentKey = { it },
        ) { shown ->
            when (shown) {
                StartScreen.MealPlan -> RadioSection(
                    heading = stringResource(Res.string.start_screen_meal_heading),
                    options = listOf(
                        RadioOption(MealPlanStart.Today, Res.string.start_screen_meal_today, stringResource(Res.string.start_screen_meal_today_sub)),
                        RadioOption(MealPlanStart.NextPlannedMeal, Res.string.start_screen_meal_next, stringResource(Res.string.start_screen_meal_next_sub)),
                    ),
                    selected = mealPlanStart,
                    onSelect = onMealPlanStart,
                )
                StartScreen.ShoppingList -> RadioSection(
                    heading = stringResource(Res.string.start_screen_list_heading),
                    options = listOf(
                        RadioOption(
                            ShoppingStart.RecentList,
                            Res.string.start_screen_list_recent,
                            recentListName?.let { stringResource(Res.string.start_screen_list_recent_sub_named, it) }
                                ?: stringResource(Res.string.start_screen_list_recent_sub),
                        ),
                        RadioOption(ShoppingStart.AllLists, Res.string.start_screen_list_all, stringResource(Res.string.start_screen_list_all_sub)),
                    ),
                    selected = shoppingStart,
                    onSelect = onShoppingStart,
                )
                StartScreen.LastScreen -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        stringResource(Res.string.start_screen_last_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StartScreen.Recipes -> Box(Modifier)
            }
        }
    }
}

/** One choice: a small sketch of the screen it opens, then a radio, label and line. */
@Composable
private fun StartCard(
    option: StartScreen,
    selected: Boolean,
    mockTitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) colors.primary.copy(alpha = 0.08f).compositeOver(colors.surface) else colors.surfaceContainerLow,
    )
    val ring by animateColorAsState(if (selected) colors.primary else colors.outlineVariant)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = container,
        // The tinted container isn't a scheme color, so the content color has to be given.
        contentColor = colors.onSurface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, ring),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
        ) {
            ScreenSketch(option, mockTitle)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                // The card is the radio; this one only shows its state.
                RadioButton(
                    selected = selected,
                    onClick = null,
                    modifier = Modifier.size(20.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(option.label()),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        stringResource(option.sub()),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** A tiny, decorative picture of the screen: title, three rows and the bottom bar. */
@Composable
private fun ScreenSketch(option: StartScreen, title: String) {
    val colors = MaterialTheme.colorScheme
    val tint = colors.primary
    val thumbColors: List<Color> = when (option) {
        StartScreen.ShoppingList -> listOf(tint, colors.outlineVariant, colors.outlineVariant)
        StartScreen.LastScreen -> List(3) { colors.surfaceContainerHigh }
        else -> listOf(
            colors.primaryContainer,
            colors.secondaryContainer,
            colors.surfaceContainerHigh,
        )
    }
    val thumbWidth: Dp = when (option) {
        StartScreen.Recipes -> 56.dp
        StartScreen.ShoppingList -> 10.dp
        else -> 30.dp
    }
    val lineWidths = when (option) {
        StartScreen.MealPlan -> listOf(0.7f, 0.55f, 0.62f)
        StartScreen.Recipes -> listOf(0.8f, 0.6f, 0.7f)
        StartScreen.ShoppingList -> listOf(0.75f, 0.58f, 0.66f)
        StartScreen.LastScreen -> listOf(0.65f, 0.5f, 0.58f)
    }
    // Bottom bar order: Recipes, Meal plan, Shopping, Profile. "Where I left off" has no tab.
    val activeTab = when (option) {
        StartScreen.Recipes -> 0
        StartScreen.MealPlan -> 1
        StartScreen.ShoppingList -> 2
        StartScreen.LastScreen -> -1
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            // Drawn over the content, so the bottom bar doesn't cover the frame.
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(10.dp))
            .clearAndSetSemantics { },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 10.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = MaterialTheme.typography.headlineSmall.fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                ),
                maxLines = 1,
            )
            thumbColors.forEachIndexed { i, thumb ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = thumbWidth, height = 18.dp).clip(RoundedCornerShape(4.dp)).background(thumb))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth(lineWidths[i]).height(5.dp).clip(CircleShape).background(colors.outlineVariant))
                        Box(Modifier.fillMaxWidth(0.4f).height(4.dp).clip(CircleShape).background(colors.surfaceContainerHigh))
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(20.dp)
                .background(colors.surfaceContainer),
        ) {
            repeat(4) { i ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.width(14.dp).height(6.dp).clip(CircleShape)
                            .background(if (i == activeTab) tint else colors.outline.copy(alpha = 0.45f)),
                    )
                }
            }
        }
    }
}

private data class RadioOption<T>(val value: T, val label: StringResource, val sub: String)

/** A heading over a card of radio rows, the radio at the trailing edge. */
@Composable
private fun <T> RadioSection(
    heading: String,
    options: List<RadioOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            heading,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.selectableGroup()) {
                options.forEachIndexed { index, option ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .selectable(
                                selected = option.value == selected,
                                role = Role.RadioButton,
                                onClick = { onSelect(option.value) },
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(option.label),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                option.sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        RadioButton(selected = option.value == selected, onClick = null)
                    }
                }
            }
        }
    }
}

internal fun StartScreen.label(): StringResource = when (this) {
    StartScreen.MealPlan -> Res.string.start_screen_meal_plan
    StartScreen.Recipes -> Res.string.start_screen_recipes
    StartScreen.ShoppingList -> Res.string.start_screen_shopping
    StartScreen.LastScreen -> Res.string.start_screen_last
}

private fun StartScreen.sub(): StringResource = when (this) {
    StartScreen.MealPlan -> Res.string.start_screen_meal_plan_sub
    StartScreen.Recipes -> Res.string.start_screen_recipes_sub
    StartScreen.ShoppingList -> Res.string.start_screen_shopping_sub
    StartScreen.LastScreen -> Res.string.start_screen_last_sub
}
