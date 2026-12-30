package dev.juanrincon.opensimmer.recipes.presentation.details

import dev.juanrincon.opensimmer.core.presentation.ErrorMessage
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material3.AppBarRow
import androidx.compose.material3.AppBarRowScope
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarState
import androidx.compose.animation.core.animate
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import coil3.compose.AsyncImage
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.ifTrue
import dev.juanrincon.opensimmer.core.presentation.navigation.isMediumWidthOrWider
import dev.juanrincon.opensimmer.core.presentation.shimmer
import dev.juanrincon.opensimmer.core.presentation.shimmerColors
import dev.juanrincon.opensimmer.recipes.domain.model.Note
import dev.juanrincon.opensimmer.recipes.domain.model.Settings
import dev.juanrincon.opensimmer.recipes.presentation.details.models.IngredientUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.InstructionUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.NutritionUi
import dev.juanrincon.opensimmer.recipes.presentation.details.models.RecipeDetailUi
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsIntent
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeDetailsState
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.RecipeTab
import dev.juanrincon.opensimmer.recipes.presentation.details.orbit.label
import dev.juanrincon.opensimmer.recipes.presentation.imports.QuickLook
import dev.juanrincon.opensimmer.recipes.presentation.imports.QuickLookCard
import dev.juanrincon.opensimmer.recipes.presentation.shared.CategoriesAndTags
import dev.juanrincon.opensimmer.recipes.presentation.shared.HeroCategoryTagChips
import dev.juanrincon.opensimmer.recipes.presentation.shared.OnOrganizerClick
import dev.juanrincon.opensimmer.recipes.presentation.shared.RatingInput
import dev.juanrincon.opensimmer.recipes.presentation.shared.RecipeMetaRow
import dev.juanrincon.opensimmer.recipes.presentation.shared.RecipeTimes
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.launch
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookingBarAboveFooter
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.LocalCookingRecipeId
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_back
import opensimmer.shared.generated.resources.common_edit
import opensimmer.shared.generated.resources.recipe_action_add_to_meal_plan
import opensimmer.shared.generated.resources.recipe_action_add_to_shopping_list
import opensimmer.shared.generated.resources.recipe_action_comments
import opensimmer.shared.generated.resources.recipe_action_delete_recipe
import opensimmer.shared.generated.resources.recipe_action_duplicate
import opensimmer.shared.generated.resources.recipe_action_favorite
import opensimmer.shared.generated.resources.recipe_action_mark_as_made_today
import opensimmer.shared.generated.resources.recipe_action_open_original_recipe
import opensimmer.shared.generated.resources.recipe_action_print
import opensimmer.shared.generated.resources.recipe_action_settings
import opensimmer.shared.generated.resources.recipe_action_share
import opensimmer.shared.generated.resources.recipe_action_timeline
import opensimmer.shared.generated.resources.recipe_couldnt_load_recipe_check_your_connection
import opensimmer.shared.generated.resources.recipe_go_back
import opensimmer.shared.generated.resources.recipe_play
import opensimmer.shared.generated.resources.recipe_read_more
import opensimmer.shared.generated.resources.recipe_show_less

/**
 * Shared by the phone bottom bar and the medium top bar. AppBarRow measures its own items and
 * moves the ones that don't fit into its overflow menu. Items drop from the end, so they are
 * ordered by how often they are likely to be used, most used first. The overflow rows are drawn
 * by [actionItem] to match the design: leading icon, groups split by dividers.
 */
@Composable
internal fun recipeActions(
    state: RecipeDetailsState,
    onEvent: (RecipeDetailsIntent) -> Unit,
    onToggleComments: (recipeId: String) -> Unit,
    onOpenOriginal: (url: String) -> Unit,
    commentsOpen: Boolean = false,
    onAddToMealPlan: (recipeId: String) -> Unit = {},
    onShare: () -> Unit = {},
    onPrint: () -> Unit = {},
    onOpenTimeline: (recipeId: String) -> Unit = {},
    onEdit: (recipeId: String) -> Unit = {},
): AppBarRowScope.() -> Unit {
    // The row's builder isn't composable, so its labels are read here.
    val favoriteLabel = stringResource(Res.string.recipe_action_favorite)
    val addToListLabel = stringResource(Res.string.recipe_action_add_to_shopping_list)
    val commentsLabel = stringResource(Res.string.recipe_action_comments)
    val editLabel = stringResource(Res.string.common_edit)
    val settingsLabel = stringResource(Res.string.recipe_action_settings)
    val timelineLabel = stringResource(Res.string.recipe_action_timeline)
    val addToMealPlanLabel = stringResource(Res.string.recipe_action_add_to_meal_plan)
    val markMadeLabel = stringResource(Res.string.recipe_action_mark_as_made_today)
    val openOriginalLabel = stringResource(Res.string.recipe_action_open_original_recipe)
    val shareLabel = stringResource(Res.string.recipe_action_share)
    val duplicateLabel = stringResource(Res.string.recipe_action_duplicate)
    val printLabel = stringResource(Res.string.recipe_action_print)
    val deleteLabel = stringResource(Res.string.recipe_action_delete_recipe)
    val link = state.recipe.link
    return {
    actionItem(
        onClick = { onEvent(RecipeDetailsIntent.ToggleFavorite) },
        icon = if (state.recipe.favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
        accentIcon = state.recipe.favorite,
        label = favoriteLabel,
        enabled = !state.loading,
    )
    actionItem(
        onClick = { onEvent(RecipeDetailsIntent.OpenAddToList) },
        icon = Icons.Outlined.AddShoppingCart,
        label = addToListLabel,
        enabled = !state.loading,
        highlighted = true,
    )
    actionItem(
        onClick = { onToggleComments(state.recipe.id) },
        icon = Icons.AutoMirrored.Outlined.Comment,
        label = commentsLabel,
        enabled = !state.loading && !state.recipe.settings.disableComments,
        active = commentsOpen,
    )
    actionItem(
        onClick = { onEdit(state.recipe.id) },
        icon = Icons.Outlined.Edit,
        label = editLabel,
        enabled = !state.loading,
        // Still tappable: the tap says why it's locked.
        dimmed = state.editLocked,
    )
    actionItem(
        onClick = { onEvent(RecipeDetailsIntent.ShowSettings) },
        icon = Icons.Outlined.Settings,
        label = settingsLabel,
        enabled = !state.loading,
    )
    actionItem(
        onClick = { onOpenTimeline(state.recipe.id) },
        icon = Icons.AutoMirrored.Outlined.Article,
        label = timelineLabel,
        enabled = !state.loading,
    )
    actionItem(
        onClick = { onAddToMealPlan(state.recipe.id) },
        icon = Icons.Outlined.EditCalendar,
        label = addToMealPlanLabel,
        enabled = !state.loading,
    )
    actionItem(
        onClick = { onEvent(RecipeDetailsIntent.MarkMadeToday) },
        icon = Icons.Outlined.EventAvailable,
        label = markMadeLabel,
        enabled = !state.loading && !state.isMarkingMade,
    )
    if (link != null) {
        actionItem(
            onClick = { onOpenOriginal(link) },
            icon = Icons.AutoMirrored.Outlined.OpenInNew,
            label = openOriginalLabel,
            enabled = !state.loading,
            dividerBefore = true,
        )
    }
    actionItem(
        onClick = onShare,
        icon = Icons.Outlined.Share,
        label = shareLabel,
        enabled = !state.loading,
        dividerBefore = link == null,
    )
    actionItem(
        onClick = { onEvent(RecipeDetailsIntent.RequestDuplicate) },
        icon = Icons.Outlined.ContentCopy,
        label = duplicateLabel,
        enabled = !state.loading,
    )
    actionItem(
        onClick = onPrint,
        icon = Icons.Outlined.Print,
        label = printLabel,
        enabled = !state.loading,
    )
    actionItem(
        onClick = { onEvent(RecipeDetailsIntent.RequestDelete) },
        icon = Icons.Outlined.Delete,
        label = deleteLabel,
        enabled = !state.loading && !state.isDeleting,
        destructive = true,
        dividerBefore = true,
        )
        }
        }

/**
 * One [AppBarRow] action. In the bar it is a plain icon button with a tooltip, like
 * clickableItem; in the overflow menu it is a 48dp row with a leading icon, which clickableItem
 * can't draw (it is text only). [dividerBefore] starts a new group in the menu, [highlighted]
 * tints the row with the primary container and [destructive] uses the error color.
 */
@OptIn(ExperimentalMaterial3Api::class)
private fun AppBarRowScope.actionItem(
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    accentIcon: Boolean = false,
    highlighted: Boolean = false,
    active: Boolean = false,
    destructive: Boolean = false,
    dividerBefore: Boolean = false,
    dimmed: Boolean = false,
) {
    customItem(
        appbarContent = {
            TooltipBox(
                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
                tooltip = { PlainTooltip { Text(label) } },
                state = rememberTooltipState(),
            ) {
                IconButton(
                    onClick = onClick,
                    enabled = enabled,
                    colors = if (active) {
                        IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        IconButtonDefaults.iconButtonColors()
                    }
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = when {
                            accentIcon -> MaterialTheme.colorScheme.secondary
                            dimmed -> LocalContentColor.current.copy(alpha = 0.38f)
                            else -> LocalContentColor.current
                        }
                    )
                }
            }
        },
        menuContent = { menuState ->
            val scheme = MaterialTheme.colorScheme
            val contentColor = when {
                destructive -> scheme.error
                highlighted -> scheme.onPrimaryContainer
                dimmed -> scheme.onSurface.copy(alpha = 0.38f)
                else -> scheme.onSurface
            }
            val iconColor = when {
                destructive -> scheme.error
                highlighted -> scheme.onPrimaryContainer
                accentIcon -> scheme.secondary
                else -> scheme.onSurfaceVariant
            }
            if (dividerBefore) {
                HorizontalDivider(
                    color = scheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            DropdownMenuItem(
                text = { Text(label, style = MaterialTheme.typography.labelLarge) },
                leadingIcon = { Icon(icon, contentDescription = null) },
                enabled = enabled,
                onClick = {
                    onClick()
                    menuState.dismiss()
                },
                colors = MenuDefaults.itemColors(
                    textColor = contentColor,
                    leadingIconColor = iconColor,
                    disabledTextColor = contentColor.copy(alpha = 0.38f),
                    disabledLeadingIconColor = iconColor.copy(alpha = 0.38f),
                ),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier
                    .widthIn(min = 248.dp)
                    .height(48.dp)
                    .background(if (highlighted) scheme.primaryContainer else Color.Transparent)
            )
        },
    )
}

/** Top bar items while a side panel narrows the recipe: three icons plus the overflow button. */
private const val NARROW_TOP_BAR_MAX_ITEMS = 4

/** Most items the medium top bar shows before overflowing: five icons plus the overflow button (maxItemCount counts the overflow button). */
internal const val TOP_BAR_MAX_ITEMS = 6

@Composable
internal fun CompactRecipeDetails(
    state: RecipeDetailsState,
    onEvent: (RecipeDetailsIntent) -> Unit,
    onNavigateBack: () -> Unit,
    onToggleComments: (recipeId: String) -> Unit,
    modifier: Modifier = Modifier,
    onStartCooking: (recipeId: String) -> Unit = {},
    onOpenTimeline: (recipeId: String) -> Unit = {},
    onEdit: (recipeId: String) -> Unit = {},
    onOrganizerClick: OnOrganizerClick = { _, _ -> },
    onAddToMealPlan: (recipeId: String) -> Unit = {},
    onShare: () -> Unit = {},
    onPrint: () -> Unit = {},
    /** A side panel (comments or settings) shares the window: use the phone's sections on a wide window. */
    narrow: Boolean = false,
    /** The comments extra pane is open beside the recipe: highlights the Comments action. */
    commentsOpen: Boolean = false,
    sharedTransitionScope: SharedTransitionScope? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    /** The card on a recipe that was just imported. */
    quickLook: QuickLook? = null,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val wideWindow = isMediumWidthOrWider()
    // narrow only changes the content layout. The actions stay in the top bar on wide windows:
    // Workaround: the bottom bar's AppBarRow appearing while a side panel animates open threw
    // "LookaheadDelegate has not been measured yet" on desktop. Not root-caused; keeping the
    // actions in the top bar avoids that path.
    val medium = wideWindow && !narrow
    // While it's being cooked, the cooking bar leads back to it.
    val canStartCooking = !state.loading && state.recipe.instructions.isNotEmpty() &&
        state.recipe.id != LocalCookingRecipeId.current
    val uriHandler = LocalUriHandler.current
    val recipeActions = recipeActions(
        state, onEvent, onToggleComments, uriHandler::openUri, commentsOpen,
        onAddToMealPlan = onAddToMealPlan, onShare = onShare, onPrint = onPrint, onOpenTimeline = onOpenTimeline, onEdit = onEdit,
    )
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        // Wide windows show messages beside Start cooking instead; see WideSnackbarHost.
        snackbarHost = { if (!wideWindow) SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                MediumFlexibleTopAppBar(
                    title = {
                        if (state.loading) {
                            val colors = shimmerColors()
                            Box(
                                modifier = Modifier
                                    .width(160.dp)
                                    .height(20.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .shimmer(colors, MaterialTheme.shapes.small)
                            )
                        } else {
                            val isCollapsed = scrollBehavior.state.collapsedFraction > 0.5f
                            Text(
                                text = state.recipe.title.asString(),
                                maxLines = if (isCollapsed) 1 else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.common_back)
                            )
                        }
                    },
                    actions = {
                        if (wideWindow) {
                            AppBarRow(
                                maxItemCount = if (narrow) NARROW_TOP_BAR_MAX_ITEMS else TOP_BAR_MAX_ITEMS,
                                content = recipeActions
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior
                )
                AnimatedVisibility(
                    visible = state.isRefreshing,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainer,
                    )
                }
            }
        },
        bottomBar = {
            if (!wideWindow) Column {
                CookingBarAboveFooter()
                BottomAppBar(
                    actions = { AppBarRow(content = recipeActions) },
                    floatingActionButton = {
                        // No steps to cook means nothing for Cook Mode to show — keep the FAB hidden
                        // rather than opening an empty stepper.
                        AnimatedVisibility(visible = canStartCooking) {
                            FloatingActionButton(
                                onClick = { onStartCooking(state.recipe.id) },
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = stringResource(Res.string.recipe_play))
                            }
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (wideWindow) {
                // Medium and foldable widths drop the bottom bar: the actions move to the top bar
                // and Start cooking floats on its own, as the design draws it.
                StartCookingFab(
                    visible = canStartCooking,
                    onClick = { onStartCooking(state.recipe.id) },
                )
            }
        }
    ) { paddingValues ->
        if (state.error != null) {
            ErrorMessage(
                message = stringResource(Res.string.recipe_couldnt_load_recipe_check_your_connection),
                onAction = onNavigateBack,
                actionLabel = stringResource(Res.string.recipe_go_back),
                modifier = modifier.padding(paddingValues),
            )
        } else {
            // Pull-to-refresh refetches the recipe even while its cached copy is still fresh.
            val pullState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = state.isPullRefreshing,
                onRefresh = { onEvent(RecipeDetailsIntent.Refresh) },
                state = pullState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullState,
                        isRefreshing = state.isPullRefreshing,
                        // The content scrolls under the top bar, so the indicator starts below it.
                        modifier = Modifier.align(Alignment.TopCenter)
                            .padding(top = paddingValues.calculateTopPadding()),
                    )
                },
                modifier = modifier.fillMaxSize()
            ) {
                CompactContent(
                    state = state,
                    quickLook = quickLook,
                    onEvent = onEvent,
                    onOrganizerClick = onOrganizerClick,
                    paddingValues = paddingValues,
                    sharedTransitionScope = sharedTransitionScope,
                    medium = medium,
                    floatingFab = wideWindow,
                    topBarState = scrollBehavior.state,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun CompactContent(
    state: RecipeDetailsState,
    onEvent: (RecipeDetailsIntent) -> Unit,
    onOrganizerClick: OnOrganizerClick,
    paddingValues: PaddingValues,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    medium: Boolean = false,
    /** Whether Start cooking floats over the content (wide windows) rather than sitting in a bottom bar. */
    floatingFab: Boolean = medium,
    topBarState: TopAppBarState? = null,
    quickLook: QuickLook? = null,
) {
    val recipe = state.recipe
    val tabs = state.mobileTabs
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tabRowHeightPx = remember(density) { with(density) { TAB_ROW_HEIGHT.roundToPx() } }

    var programmaticScrollTargetIndex by remember { mutableStateOf<Int?>(null) }
    var showRateSheet by rememberSaveable { mutableStateOf(false) }
    var showTagsSheet by rememberSaveable { mutableStateOf(false) }

    if (showTagsSheet) {
        CategoriesAndTagsSheet(
            categories = recipe.categories,
            tags = recipe.tags,
            onDismiss = { showTagsSheet = false },
            onOrganizerClick = { group, organizer ->
                showTagsSheet = false
                onOrganizerClick(group, organizer)
            },
        )
    }

    if (showRateSheet) {
        RateRecipeSheet(
            recipeTitle = recipe.title.asString(),
            currentRating = recipe.rating,
            onSave = { onEvent(RecipeDetailsIntent.SetRating(it)) },
            onDismiss = { showRateSheet = false },
        )
    }

    // The medium layout folds the hero and summary into one item, so everything shifts up by one.
    val contentStartIndex = if (medium) CONTENT_START_INDEX - 1 else CONTENT_START_INDEX

    val selectedTabIndex by remember(tabs, medium) {
        derivedStateOf {
            programmaticScrollTargetIndex?.let { return@derivedStateOf it }

            if (!listState.canScrollForward) return@derivedStateOf tabs.lastIndex

            val visibleItems = listState.layoutInfo.visibleItemsInfo

            val activeItem = visibleItems
                .filter { it.index >= contentStartIndex && it.index < contentStartIndex + tabs.size - CONTENT_TAB_OFFSET }
                .lastOrNull { it.offset <= tabRowHeightPx }
                ?: return@derivedStateOf OVERVIEW_TAB_INDEX

            (activeItem.index - contentStartIndex + CONTENT_TAB_OFFSET).coerceIn(
                OVERVIEW_TAB_INDEX,
                tabs.lastIndex
            )
        }
    }

    // Section cards are tinted (Neutral50) on every layout.
    val cardColors = CardDefaults.outlinedCardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    )

    LazyColumn(
        state = listState,
        modifier = modifier.padding(paddingValues),
        contentPadding = PaddingValues(
            top = 8.dp,
            // Medium widths float the FAB over the list (56dp + 16dp margin), so leave room to
            // scroll the last item clear of it. Phones keep the FAB inside the bottom bar.
            bottom = if (floatingFab) 96.dp else 8.dp
        )
    ) {

        if (medium) {
            // Hero beside the description + meta: stacked, each would stretch across the window.
            item {
                HeroBesideSummary(
                    hero = {
                        RecipeHero(
                            state = state,
                            sharedTransitionScope = sharedTransitionScope,
                            showTags = false,
                            modifier = Modifier.fillMaxSize()
                        )
                    },
                    summary = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            quickLook?.let { QuickLookCard(it) }
                            MediumRecipeSummary(
                                state = state,
                                onRatingChange = { onEvent(RecipeDetailsIntent.SetRating(it)) },
                                onOrganizerClick = onOrganizerClick,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                )
            }
        } else {
            // Hero image
            item {
                RecipeHero(
                    state = state,
                    sharedTransitionScope = sharedTransitionScope,
                    onTagsClick = { showTagsSheet = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight(0.45f)
                        .padding(horizontal = 16.dp)
                )
            }

            // Description + meta
            item {
                // Shares the item: the section tabs count on the ones after it.
                quickLook?.let { QuickLookCard(it, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) }
                RecipeSummary(
                    state,
                    onRatingClick = { showRateSheet = true },
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }

        // Sticky tab row
        if (tabs.isNotEmpty()) {
            stickyHeader {
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = {
                                // A section tab jumps down the page, so collapse the top bar the way
                                // scrolling down would. Overview goes back to the top: leave it be.
                                if (index != OVERVIEW_TAB_INDEX && topBarState != null) {
                                    coroutineScope.launch {
                                        animate(
                                            initialValue = topBarState.heightOffset,
                                            targetValue = topBarState.heightOffsetLimit,
                                        ) { value, _ -> topBarState.heightOffset = value }
                                    }
                                }
                                coroutineScope.launch {
                                    programmaticScrollTargetIndex = index
                                    try {
                                        if (index == OVERVIEW_TAB_INDEX) {
                                            listState.animateScrollToItem(index = 0)
                                        } else {
                                            listState.animateScrollToItem(
                                                index = index - CONTENT_TAB_OFFSET + contentStartIndex,
                                                scrollOffset = tabRowHeightPx * -1
                                            )
                                        }
                                    } finally {
                                        programmaticScrollTargetIndex = null
                                    }
                                }
                            },
                            text = { Text(title.label.asString()) }
                        )
                    }
                }
            }
        }

        // Ingredients & Tools (always shown, index 3)
        item {
            RecipeSectionCard(
                colors = cardColors,
                loadingHeight = if (state.loading) 400.dp else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .padding(horizontal = 16.dp)
            ) {
                IngredientAndToolView(
                    recipe = recipe,
                    onRemoveServingButtonClick = { onEvent(RecipeDetailsIntent.RemoveServing) },
                    onAddServingButtonClick = { onEvent(RecipeDetailsIntent.AddServing) },
                    onAddToListClick = { onEvent(RecipeDetailsIntent.OpenAddToList) },
                    columns = if (medium) MEDIUM_INGREDIENT_COLUMNS else 1,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Instructions (always shown, index 4)
        item {
            RecipeSectionCard(
                colors = cardColors,
                loadingHeight = if (state.loading) 600.dp else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .padding(horizontal = 16.dp)
            ) {
                InstructionView(
                    instructions = recipe.instructions,
                    ingredients = recipe.ingredients,
                    imagesOnSide = medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Notes (conditional)
        if (recipe.notes.isNotEmpty()) {
            item {
                RecipeSectionCard(
                    colors = cardColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .padding(horizontal = 16.dp)
                ) {
                    NotesView(
                        recipe.notes,
                        columns = if (medium) 2 else 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Nutrition (conditional)
        if (recipe.settings.showNutrition) {
            item {
                RecipeSectionCard(
                    colors = cardColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .padding(horizontal = 16.dp)
                ) {
                    NutritionView(
                        recipe.nutrition,
                        tileColumns = if (medium) 4 else 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
internal fun RecipeHero(
    state: RecipeDetailsState,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    showTags: Boolean = true,
    onTagsClick: () -> Unit = {},
) {
    val recipe = state.recipe
    val [sharedModifier, isNavTransitionRunning] = if (sharedTransitionScope != null) {
        val animatedScope = LocalNavAnimatedContentScope.current
        val shared = with(sharedTransitionScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "recipe-image-${recipe.id}"),
                animatedVisibilityScope = animatedScope,
            )
        }
        shared to animatedScope.transition.isRunning
    } else {
        Modifier to false
    }
    Box(modifier = modifier) {
        AsyncImage(
            model = recipe.image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .then(sharedModifier)
                .ifTrue(state.loading) {
                    shimmer(
                        colors = shimmerColors(),
                        shape = MaterialTheme.shapes.medium
                    )
                }.clip(MaterialTheme.shapes.medium)
        )
        AnimatedVisibility(
            showTags && !state.loading && (recipe.tags.isNotEmpty() || recipe.categories.isNotEmpty()) &&
                    !isNavTransitionRunning,
            modifier = Modifier.align(Alignment.BottomStart),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            HeroCategoryTagChips(
                categories = recipe.categories,
                tags = recipe.tags,
                onClick = onTagsClick,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
internal fun RecipeSummary(
    state: RecipeDetailsState,
    onRatingClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recipe = state.recipe
    val colors = shimmerColors()
    var descriptionExpanded by remember { mutableStateOf(false) }
    var descriptionOverflowing by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Spacer(modifier = Modifier.height(8.dp))
        if (state.loading) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.width(64.dp).height(16.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer(colors, MaterialTheme.shapes.small)
                )
                Box(
                    modifier = Modifier.width(80.dp).height(16.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer(colors, MaterialTheme.shapes.small)
                )
                Box(
                    modifier = Modifier.width(72.dp).height(16.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer(colors, MaterialTheme.shapes.small)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(14.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer(colors, MaterialTheme.shapes.small)
                )
                Box(
                    modifier = Modifier.fillMaxWidth().height(14.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer(colors, MaterialTheme.shapes.small)
                )
                Box(
                    modifier = Modifier.fillMaxWidth(0.9f).height(14.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer(colors, MaterialTheme.shapes.small)
                )
                Box(
                    modifier = Modifier.fillMaxWidth(0.55f).height(14.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer(colors, MaterialTheme.shapes.small)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        } else {
            RecipeMetaRow(
                recipe.rating,
                recipe.totalTime,
                recipe.prepTime,
                recipe.performTime,
                onRatingClick = onRatingClick
            )
            Spacer(modifier = Modifier.height(16.dp))
            recipe.description?.let {
                Column(modifier = Modifier.animateContentSize()) {
                    Text(
                        it.asString(),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (descriptionExpanded) Int.MAX_VALUE else DESCRIPTION_MAX_LINES,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { layoutResult ->
                            if (!descriptionExpanded) {
                                descriptionOverflowing = layoutResult.hasVisualOverflow
                            }
                        }
                    )
                    if (descriptionOverflowing || descriptionExpanded) {
                        TextButton(
                            onClick = { descriptionExpanded = !descriptionExpanded },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(if (descriptionExpanded) stringResource(Res.string.recipe_show_less) else stringResource(Res.string.recipe_read_more))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

/**
 * The summary beside the hero on medium and foldable widths, as the Foldable design draws it:
 * your rating (tappable, as on the desktop card), the whole description (no clamp), the times group, then categories and tags. The title
 * lives in the top app bar, so it is not repeated here.
 */
@Composable
internal fun MediumRecipeSummary(
    state: RecipeDetailsState,
    onRatingChange: (Double?) -> Unit,
    onOrganizerClick: OnOrganizerClick,
    modifier: Modifier = Modifier,
) {
    val recipe = state.recipe
    val colors = shimmerColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.padding(top = 4.dp)
    ) {
        if (state.loading) {
            Box(
                modifier = Modifier.width(120.dp).height(20.dp)
                    .clip(MaterialTheme.shapes.small)
                    .shimmer(colors, MaterialTheme.shapes.small)
            )
            listOf(1f, 1f, 0.9f, 0.55f).forEach { fraction ->
                Box(
                    modifier = Modifier.fillMaxWidth(fraction).height(16.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer(colors, MaterialTheme.shapes.small)
                )
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(64.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .shimmer(colors, MaterialTheme.shapes.medium)
            )
        } else {
            RatingInput(recipe.rating, onRatingChange = onRatingChange)
            recipe.description?.asString()?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge)
            }
            RecipeTimes(recipe.totalTime, recipe.prepTime, recipe.performTime)
            CategoriesAndTags(recipe.categories, recipe.tags, onOrganizerClick = onOrganizerClick)
        }
    }
}

/**
 * Two equal columns: the summary takes the height it needs and the hero fills that whole height
 * (never below [MEDIUM_HERO_MIN_HEIGHT]). A Row with IntrinsicSize.Min would do this but crashes,
 * because the summary contains subcomposing layouts that can't report intrinsics.
 */
@Composable
private fun HeroBesideSummary(
    hero: @Composable () -> Unit,
    summary: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        content = {
            Box { hero() }
            Box { summary() }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val gap = 24.dp.roundToPx()
        val columnWidth = ((constraints.maxWidth - gap) / 2).coerceAtLeast(0)
        val summaryPlaceable = measurables[1].measure(
            Constraints(maxWidth = columnWidth, minWidth = columnWidth)
        )
        val height = maxOf(summaryPlaceable.height, MEDIUM_HERO_MIN_HEIGHT.roundToPx())
        val heroPlaceable = measurables[0].measure(
            Constraints.fixed(columnWidth, height)
        )
        layout(constraints.maxWidth, height) {
            heroPlaceable.place(0, 0)
            summaryPlaceable.place(columnWidth + gap, 0)
        }
    }
}

// Lazy list layout: image(0), meta(1), stickyHeader(2), content sections start at 3. In the
// medium layout the image and meta share item 0, so the sections start at 2.
private const val CONTENT_START_INDEX = 3

// Shortest the hero beside the summary gets when the summary is brief; otherwise it fills the row
private val MEDIUM_HERO_MIN_HEIGHT = 240.dp

// Columns the ingredient list uses in the medium layout
private const val MEDIUM_INGREDIENT_COLUMNS = 2

// Number of tabs before the first content tab (just Overview)
private const val CONTENT_TAB_OFFSET = 1

// Index of the Overview tab
private const val OVERVIEW_TAB_INDEX = 0

// Approximate height of the sticky tab row — used to trigger tab switches and align scroll targets
private val TAB_ROW_HEIGHT = 48.dp

// Max collapsed lines for the recipe description before a "Read more" button appears
private const val DESCRIPTION_MAX_LINES = 4

private val previewRecipe = RecipeDetailUi(
    id = "1",
    title = UiText.Dynamic("Spaghetti Carbonara"),
    image = "",
    description = UiText.Dynamic(
        "A classic Roman pasta dish made with eggs, Pecorino Romano, guanciale, and black pepper. " +
                "Rich, creamy, and deeply satisfying without a drop of cream."
    ),
    rating = 4.8,
    totalTime = "30 min",
    prepTime = "10 min",
    performTime = "20 min",
    servings = 2.0,
    favorite = false,
    ingredients = listOf(
        IngredientUi(
            referenceId = "ingredient-1",
            quantity = null,
            display = "200g spaghetti",
            food = null,
            unit = null,
            note = null
        ),
        IngredientUi(
            referenceId = "ingredient-2",
            quantity = null,
            display = "100g guanciale",
            food = null,
            unit = null,
            note = null
        ),
        IngredientUi(
            referenceId = "ingredient-3",
            quantity = null,
            display = "2 large eggs",
            food = null,
            unit = null,
            note = null
        ),
        IngredientUi(
            referenceId = "ingredient-4",
            quantity = null,
            display = "50g Pecorino Romano",
            food = null,
            unit = null,
            note = null
        ),
    ),
    instructions = listOf(
        InstructionUi(
            id = "1",
            title = "Cook the pasta",
            summary = UiText.Dynamic("Boil spaghetti in salted water until al dente."),
            text = "Bring a large pot of salted water to a boil. Cook spaghetti according to package instructions until al dente. Reserve 1 cup of pasta water before draining.",
            ingredientIds = listOf("ingredient-1")
        ),
        InstructionUi(
            id = "2",
            title = "Prepare the sauce",
            summary = UiText.Dynamic("Whisk eggs and cheese, then combine with pasta."),
            text = "Whisk together eggs and Pecorino Romano in a bowl. Remove pasta from heat, add guanciale, then stir in egg mixture, adding pasta water gradually to achieve a creamy consistency.",
            ingredientIds = listOf("ingredient-2", "ingredient-3", "ingredient-4")
        ),
    ),
    tools = emptyList(),
    nutrition = NutritionUi(
        calories = "620 kcal",
        carbohydrateContent = "72g",
        cholesterolContent = "210mg",
        fatContent = "24g",
        fiberContent = "3g",
        proteinContent = "28g",
        saturatedFatContent = "9g",
        sodiumContent = "580mg",
        sugarContent = "2g",
        transFatContent = "0g",
        unsaturatedFatContent = "13g"
    ),
    notes = emptyList(),
    tags = emptyList(),
    link = null,
    settings = Settings(
        public = true,
        showNutrition = false,
        showAssets = false,
        landscapeView = false,
        disableComments = false,
        locked = false
    )
)

private val previewTabs = listOf(RecipeTab.Overview, RecipeTab.Ingredients, RecipeTab.Instructions)

// Fuller recipe for the medium previews, so the two-column notes and the nutrition tiles show.
private val previewMediumRecipe = previewRecipe.copy(
    notes = listOf(
        Note(id = 1, title = "A word on guanciale.", text = "Guanciale is a salty cured pork product made from pork jowls. If you can't find it, use pancetta."),
        Note(id = 2, title = "The cheese.", text = "Carbonara is a Roman pasta, so Pecorino Romano is traditional. Parmigiano Reggiano works with a little extra salt."),
        Note(id = 3, title = "Avoid scrambled eggs.", text = "Take the pan off the heat before the eggs go in so they thicken into a sauce."),
    ),
    settings = previewRecipe.settings.copy(showNutrition = true)
)

private val previewMediumTabs = RecipeTab.entries.filter {
    it in listOf(
        RecipeTab.Overview, RecipeTab.Ingredients, RecipeTab.Instructions,
        RecipeTab.Notes, RecipeTab.Nutrition
    )
}

@Preview(apiLevel = 36, showSystemUi = true, device = "spec:width=700dp,height=900dp,dpi=320")
@Composable
private fun MediumPreview() {
    OpenSimmerTheme {
        CompactRecipeDetails(
            state = RecipeDetailsState(
                loading = false,
                recipe = previewMediumRecipe,
                mobileTabs = previewMediumTabs
            ),
            onEvent = {},
            onNavigateBack = {},
            onToggleComments = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = "spec:width=700dp,height=900dp,dpi=320")
@Composable
private fun MediumDarkPreview() {
    OpenSimmerTheme(darkTheme = true) {
        CompactRecipeDetails(
            state = RecipeDetailsState(
                loading = false,
                recipe = previewMediumRecipe,
                mobileTabs = previewMediumTabs
            ),
            onEvent = {},
            onNavigateBack = {},
            onToggleComments = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO, wallpaper = 1)
@Composable
private fun DynamicPreview() {
    OpenSimmerTheme(dynamicColor = true) {
        CompactRecipeDetails(
            state = RecipeDetailsState(
                loading = false,
                recipe = previewRecipe,
                mobileTabs = previewTabs
            ),
            onEvent = {},
            onNavigateBack = {},
            onToggleComments = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun LightPreview() {
    OpenSimmerTheme {
        CompactRecipeDetails(
            state = RecipeDetailsState(
                loading = false,
                recipe = previewRecipe,
                mobileTabs = previewTabs
            ),
            onEvent = {},
            onNavigateBack = {},
            onToggleComments = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO, wallpaper = 1)
@Composable
private fun DynamicDarkPreview() {
    OpenSimmerTheme(darkTheme = true, dynamicColor = true) {
        CompactRecipeDetails(
            state = RecipeDetailsState(
                loading = false,
                recipe = previewRecipe,
                mobileTabs = previewTabs
            ),
            onEvent = {},
            onNavigateBack = {},
            onToggleComments = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun DarkPreview() {
    OpenSimmerTheme(darkTheme = true) {
        CompactRecipeDetails(
            state = RecipeDetailsState(
                loading = false,
                recipe = previewRecipe,
                mobileTabs = previewTabs
            ),
            onEvent = {},
            onNavigateBack = {},
            onToggleComments = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = Devices.PIXEL_9_PRO)
@Composable
private fun LoadingPreview() {
    OpenSimmerTheme {
        CompactRecipeDetails(
            state = RecipeDetailsState(loading = true),
            onEvent = {},
            onNavigateBack = {},
            onToggleComments = {}
        )
    }
}


@Preview(apiLevel = 36, showSystemUi = true, device = "spec:width=1280dp,height=800dp,dpi=160")
@Composable
private fun ExpandedPreview() {
    OpenSimmerTheme {
        ExpandedView(
            state = RecipeDetailsState(
                loading = false,
                recipe = previewMediumRecipe,
                mobileTabs = previewMediumTabs
            ),
            onEvent = {},
            onToggleComments = {},
            commentsOpen = false,
            onStartCooking = {}
        )
    }
}

@Preview(apiLevel = 36, showSystemUi = true, device = "spec:width=1280dp,height=800dp,dpi=160")
@Composable
private fun ExpandedDarkPreview() {
    OpenSimmerTheme(darkTheme = true) {
        ExpandedView(
            state = RecipeDetailsState(
                loading = false,
                recipe = previewMediumRecipe,
                mobileTabs = previewMediumTabs
            ),
            onEvent = {},
            onToggleComments = {},
            commentsOpen = false,
            onStartCooking = {}
        )
    }
}
