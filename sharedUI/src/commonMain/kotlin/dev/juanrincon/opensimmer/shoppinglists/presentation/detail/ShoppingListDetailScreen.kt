package dev.juanrincon.opensimmer.shoppinglists.presentation.detail

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.key
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.LargeFlexibleTopAppBar
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookingBarAboveFooter
import dev.juanrincon.opensimmer.core.presentation.EmptyMessage
import dev.juanrincon.opensimmer.core.presentation.ErrorMessage
import dev.juanrincon.opensimmer.core.presentation.OutlinedSurface
import dev.juanrincon.opensimmer.core.presentation.StepperPill
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.opensimmer.core.presentation.rememberAppHaptics
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ItemSectionUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.LinkedRecipeUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.SectionKind
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.models.ShoppingItemUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.DetailDialog
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailIntent
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailSideEffect
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.orbit.ShoppingListDetailState
import dev.juanrincon.opensimmer.shoppinglists.presentation.shared.ConfirmDeleteListDialog
import dev.juanrincon.opensimmer.shoppinglists.presentation.shared.ListNameDialog
import dev.juanrincon.opensimmer.shoppinglists.presentation.shared.ListProgressBar
import dev.juanrincon.opensimmer.shoppinglists.presentation.shared.RecipeThumb
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_rename
import opensimmer.shared.generated.resources.common_save
import opensimmer.shared.generated.resources.common_undo
import opensimmer.shared.generated.resources.shopping_added_by_hand
import opensimmer.shared.generated.resources.shopping_back_to_shopping_lists
import opensimmer.shared.generated.resources.shopping_collapsed
import opensimmer.shared.generated.resources.shopping_delete_checked_items
import opensimmer.shared.generated.resources.shopping_delete_list
import opensimmer.shared.generated.resources.shopping_edit
import opensimmer.shared.generated.resources.shopping_expanded
import opensimmer.shared.generated.resources.shopping_fewer_servings_of
import opensimmer.shared.generated.resources.shopping_items_checked
import opensimmer.shared.generated.resources.shopping_linked_recipes
import opensimmer.shared.generated.resources.shopping_list_options
import opensimmer.shared.generated.resources.shopping_more_servings_of
import opensimmer.shared.generated.resources.shopping_no_aisle
import opensimmer.shared.generated.resources.shopping_nothing_on_this_list_yet_add_your
import opensimmer.shared.generated.resources.shopping_quantity
import opensimmer.shared.generated.resources.shopping_recipe_photo
import opensimmer.shared.generated.resources.shopping_remove_from_this_list
import opensimmer.shared.generated.resources.shopping_rename_list
import opensimmer.shared.generated.resources.shopping_scroll_to_top

@Composable
fun ShoppingListDetailRoute(
    listId: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** An item to scroll to and mark for a moment. */
    showItemId: String? = null,
    onItemShown: () -> Unit = {},
    viewModel: ShoppingListDetailViewModel = koinViewModel { parametersOf(listId) },
) {
    val state by viewModel.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(showItemId) {
        if (showItemId != null) {
            viewModel.onEvent(ShoppingListDetailIntent.OnShowItem(showItemId))
            onItemShown()
        }
    }

    viewModel.collectSideEffect { sideEffect ->
        when (sideEffect) {
            ShoppingListDetailSideEffect.NavigateBack -> onNavigateBack()
            is ShoppingListDetailSideEffect.ShowMessage ->
                snackbarHostState.showSnackbar(sideEffect.message.asStringSuspend())

            is ShoppingListDetailSideEffect.ShowCheckedAll -> {
                val result = snackbarHostState.showSnackbar(
                    message = getPluralString(Res.plurals.shopping_items_checked, sideEffect.count, sideEffect.count),
                    actionLabel = getString(Res.string.common_undo),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.onEvent(ShoppingListDetailIntent.OnUndoCheckAllClicked)
                }
            }
        }
    }

    ShoppingListDetailScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@Composable
internal fun ShoppingListDetailScreen(
    state: ShoppingListDetailState,
    onEvent: (ShoppingListDetailIntent) -> Unit,
    onNavigateBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    if (isTwoPaneWidth()) {
        ShoppingListDetailExpanded(
            state = state,
            onEvent = onEvent,
            snackbarHostState = snackbarHostState,
            modifier = modifier,
        )
        ListDetailDialogs(state = state, onEvent = onEvent)
    } else {
        ShoppingListDetailCompact(
            state = state,
            onEvent = onEvent,
            onNavigateBack = onNavigateBack,
            snackbarHostState = snackbarHostState,
            modifier = modifier,
        )
    }
}

@Composable
private fun ShoppingListDetailCompact(
    state: ShoppingListDetailState,
    onEvent: (ShoppingListDetailIntent) -> Unit,
    onNavigateBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    var addFieldFocused by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    val listState = rememberLazyStaggeredGridState()
    val coroutineScope = rememberCoroutineScope()
    // Long lists only: the button appears once the summary has scrolled out of view.
    val showScrollToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopBar(
                name = state.name?.asString().orEmpty(),
                scrollBehavior = scrollBehavior,
                onNavigateBack = onNavigateBack,
                showDeleteChecked = !state.checkedToBottom && state.checkedCount > 0,
                onEvent = onEvent,
            )
        },
        bottomBar = {
            Column {
                CookingBarAboveFooter()
                AddItemBar(
                    text = state.addText,
                    isAdding = state.isAdding,
                    onTextChanged = { onEvent(ShoppingListDetailIntent.OnAddTextChanged(it)) },
                    onSubmit = { onEvent(ShoppingListDetailIntent.OnAddItemSubmitted) },
                    onFocusChanged = { addFieldFocused = it },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isLoading -> Unit
                state.name == null && state.error != null -> ErrorMessage(
                    message = state.error?.asString().orEmpty(),
                    onAction = { onEvent(ShoppingListDetailIntent.OnRefresh) },
                    modifier = Modifier.padding(padding),
                )

                else -> {
                    // Pull-to-refresh refetches the list; the indicator starts below the top bar.
                    val pullState = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { onEvent(ShoppingListDetailIntent.OnRefresh) },
                        state = pullState,
                        indicator = {
                            PullToRefreshDefaults.Indicator(
                                state = pullState,
                                isRefreshing = state.isRefreshing,
                                modifier = Modifier.align(Alignment.TopCenter)
                                    .padding(top = padding.calculateTopPadding()),
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        ListBody(
                            state = state,
                            onEvent = onEvent,
                            listState = listState,
                            contentPadding = padding,
                        )
                    }
                }
            }
            ScrollToTopButton(
                // Hidden while the suggestions card has the space above the add bar.
                visible = showScrollToTop && !(addFieldFocused && state.addSuggestions.isNotEmpty()),
                // Sits above the snackbar while one is showing, as in the design.
                liftedForSnackbar = snackbarHostState.currentSnackbarData != null,
                onClick = {
                    coroutineScope.launch {
                        listState.animateScrollToItem(0)
                        // A programmatic scroll doesn't reach the bar's nested scroll, so bring
                        // the large title back explicitly.
                        scrollBehavior.state.heightOffset = 0f
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            )
            if (addFieldFocused && state.addSuggestions.isNotEmpty()) {
                AddItemSuggestions(
                    suggestions = state.addSuggestions,
                    query = state.addSuggestionQuery,
                    highlightedId = state.addHighlightedId,
                    onPicked = { onEvent(ShoppingListDetailIntent.OnAddSuggestionPicked(it)) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = padding.calculateBottomPadding() + 8.dp,
                        ),
                )
            }
        }
    }

    state.editor?.let { editor ->
        EditItemSheet(
            editor = editor,
            units = state.units,
            foodSuggestions = state.foodSuggestions,
            onEvent = onEvent,
        )
    }

    ListDetailDialogs(state = state, onEvent = onEvent)
}

/** The rename and delete dialogs, shared by the phone and desktop layouts. */
@Composable
private fun ListDetailDialogs(state: ShoppingListDetailState, onEvent: (ShoppingListDetailIntent) -> Unit) {
    when (val dialog = state.dialog) {
        DetailDialog.None -> Unit
        is DetailDialog.Rename -> ListNameDialog(
            title = stringResource(Res.string.shopping_rename_list),
            confirmLabel = stringResource(Res.string.common_save),
            initialName = dialog.currentName,
            onConfirm = { onEvent(ShoppingListDetailIntent.OnRenameConfirmed(it)) },
            onDismiss = { onEvent(ShoppingListDetailIntent.OnDialogDismissed) },
        )

        DetailDialog.ConfirmDelete -> ConfirmDeleteListDialog(
            name = state.name?.asString().orEmpty(),
            onConfirm = { onEvent(ShoppingListDetailIntent.OnDeleteListConfirmed) },
            onDismiss = { onEvent(ShoppingListDetailIntent.OnDialogDismissed) },
        )
    }
}

/** The list's name as a large title that collapses into the bar on scroll, like Recipes. */
@Composable
private fun TopBar(
    name: String,
    scrollBehavior: TopAppBarScrollBehavior,
    onNavigateBack: () -> Unit,
    /** "Delete checked items" lives here when checked items stay in their sections. */
    showDeleteChecked: Boolean,
    onEvent: (ShoppingListDetailIntent) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    LargeFlexibleTopAppBar(
        title = { Text(text = name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.shopping_back_to_shopping_lists))
            }
        },
        actions = {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = stringResource(Res.string.shopping_list_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.common_rename)) },
                        onClick = {
                            menuExpanded = false
                            onEvent(ShoppingListDetailIntent.OnRenameClicked)
                        },
                    )
                    if (showDeleteChecked) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.shopping_delete_checked_items)) },
                            onClick = {
                                menuExpanded = false
                                onEvent(ShoppingListDetailIntent.OnDeleteCheckedClicked)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.shopping_delete_list), color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onEvent(ShoppingListDetailIntent.OnDeleteListClicked)
                        },
                    )
                }
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

/** Minimum width of an item column; below twice this the list stays a single column. */
private val ITEM_COLUMN_MIN_WIDTH = 360.dp

/** Spans a grid item across every column. */
private val FullSpan = StaggeredGridItemSpan.FullLine

@Composable
private fun ListBody(
    state: ShoppingListDetailState,
    onEvent: (ShoppingListDetailIntent) -> Unit,
    listState: LazyStaggeredGridState,
    contentPadding: PaddingValues,
) {
    val highlight = rememberItemHighlight(state, itemsBeforeSections = if (state.linkedRecipes.isEmpty()) 3 else 4) {
        listState.scrollToItem(it)
    }
    // Items flow into columns as the window widens (an unfolded foldable) while everything else
    // spans the full width. The count is worked out here rather than with GridCells.Adaptive
    // because the item dividers need to know it.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = (maxWidth / ITEM_COLUMN_MIN_WIDTH).toInt().coerceAtLeast(1)
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns),
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 8.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "summary", span = FullSpan) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 16.dp),
                ) {
                    Text(
                        text = progressSummary(state.remainingCount, state.checkedCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ListProgressBar(progress = state.progress)
                }
            }

            if (state.linkedRecipes.isNotEmpty()) {
                item(key = "recipes", span = FullSpan) {
                    LinkedRecipesCard(
                        recipes = state.linkedRecipes,
                        onQuantityChanged = { recipeId, delta ->
                            onEvent(ShoppingListDetailIntent.OnRecipeQuantityChanged(recipeId, delta))
                        },
                    )
                }
            }

            if (state.sections.isEmpty() && state.checkedItems.isEmpty()) {
                item(key = "empty", span = FullSpan) {
                    EmptyMessage(text = stringResource(Res.string.shopping_nothing_on_this_list_yet_add_your))
                }
                return@LazyVerticalStaggeredGrid
            }

            item(key = "grouping", span = FullSpan) {
                GroupingToggle(
                    selected = state.grouping,
                    onSelected = { onEvent(ShoppingListDetailIntent.OnGroupingSelected(it)) },
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                )
            }

            if (state.sections.isNotEmpty()) {
                item(key = "sections-control", span = FullSpan) {
                    SectionsControl(
                        sectionCount = state.sections.size,
                        grouping = state.grouping,
                        anyExpanded = state.anySectionExpanded,
                        showCheckAll = state.remainingCount > 0,
                        onCheckAll = { onEvent(ShoppingListDetailIntent.OnCheckAllClicked) },
                        onToggleAll = { onEvent(ShoppingListDetailIntent.OnToggleAllSectionsClicked) },
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
                    )
                }
            }

            state.sections.forEach { section ->
                section(
                    section = section,
                    collapsed = section.key in state.collapsedSections,
                    highlight = highlight,
                    onEvent = onEvent,
                )
            }

            if (state.checkedItems.isNotEmpty()) {
                item(key = "checked", span = FullSpan) {
                    CheckedCard(
                        items = state.checkedItems,
                        expanded = state.checkedExpanded,
                        highlight = highlight,
                        onEvent = onEvent,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

/** One aisle or recipe as a bordered card: a tinted header row that toggles it, then its items. */
private fun LazyStaggeredGridScope.section(
    section: ItemSectionUi,
    collapsed: Boolean,
    highlight: ItemHighlight,
    onEvent: (ShoppingListDetailIntent) -> Unit,
) {
    item(key = "section-${section.key}") {
        val expandedState = if (collapsed) stringResource(Res.string.shopping_collapsed) else stringResource(Res.string.shopping_expanded)
        val title = when (section.kind) {
            SectionKind.Aisle, SectionKind.Recipe -> section.title.asString()
            SectionKind.NoAisle -> stringResource(Res.string.shopping_no_aisle)
            SectionKind.AddedByHand -> stringResource(Res.string.shopping_added_by_hand)
        }
        OutlinedSurface(
            modifier = Modifier.fillMaxWidth().animateItem(),
        ) {
            Column(modifier = Modifier.animateContentSize()) {
                // The whole header row toggles the section, so the target is far larger than the icon.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) {
                            onEvent(ShoppingListDetailIntent.OnSectionToggled(section.key))
                        }
                        .semantics {
                            stateDescription = expandedState
                        }
                        .padding(start = 16.dp, end = 12.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    )
                    Text(
                        text = section.items.count { !it.checked }.toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        if (collapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                        // The row already reads as "<title>, <count>, Expanded/Collapsed".
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
                if (!collapsed) {
                    section.items.forEach { item ->
                        key(item.id) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ItemRow(
                                item = item,
                                onCheckedChange = { onEvent(ShoppingListDetailIntent.OnItemCheckedChanged(item.id, it)) },
                                onEdit = { onEvent(ShoppingListDetailIntent.OnEditItemClicked(item.id)) },
                                modifier = Modifier.highlighted(item.id, highlight),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemRow(
    item: ShoppingItemUi,
    onCheckedChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            // On the whole row, before its padding, so the press reaches the card's edges.
            .toggleable(value = item.checked, role = Role.Checkbox, onValueChange = {
                haptics.toggle(it)
                onCheckedChange(it)
            })
            .padding(start = 16.dp, end = 4.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 12.dp),
        ) {
            Checkbox(
                checked = item.checked,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.size(24.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // Checked items only show up here when "Move checked items to the bottom" is off;
                // they're struck through like the rows in the bottom card.
                Text(
                    text = itemText(item.quantityText.asString(), item.name.asString(), item.nameIsFood),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                    textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                )
                item.note?.let {
                    Text(
                        text = it.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item.attribution?.let { Attribution(it, muted = item.checked) }
            }
        }
        IconButton(onClick = onEdit) {
            Icon(
                Icons.Rounded.Edit,
                contentDescription = stringResource(Res.string.shopping_edit, item.name.asString()),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun LinkedRecipesCard(
    recipes: List<LinkedRecipeUi>,
    onQuantityChanged: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedSurface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
            Text(
                text = stringResource(Res.string.shopping_linked_recipes),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                modifier = Modifier.padding(bottom = 4.dp),
            )
            recipes.forEachIndexed { index, recipe ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    RecipeThumb(
                        imageUrl = recipe.imageUrl,
                        contentDescription = stringResource(Res.string.shopping_recipe_photo, recipe.name.asString()),
                        size = 40.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = recipe.name.asString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = recipeSummary(recipe),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StepperPill(
                        label = recipe.quantity.toString(),
                        onDecrease = { onQuantityChanged(recipe.recipeId, -1) },
                        onIncrease = { onQuantityChanged(recipe.recipeId, 1) },
                        decreaseDescription = if (recipe.quantity <= 1) stringResource(Res.string.shopping_remove_from_this_list, recipe.name.asString())
                        else stringResource(Res.string.shopping_fewer_servings_of, recipe.name.asString()),
                        increaseDescription = stringResource(Res.string.shopping_more_servings_of, recipe.name.asString()),
                        labelMinWidth = 24.dp,
                        labelDescription = stringResource(Res.string.shopping_quantity, recipe.quantity),
                    )
                }
            }
        }
    }
}

/** The small outlined button that jumps back to the top of a long list. */
@Composable
private fun ScrollToTopButton(
    visible: Boolean,
    liftedForSnackbar: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A snackbar is 48dp tall with a 12dp gap above it.
    val lift by animateDpAsState(if (liftedForSnackbar) 60.dp else 0.dp)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
        modifier = modifier.offset { IntOffset(0, -lift.roundToPx()) },
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 6.dp,
            modifier = Modifier.size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(Res.string.shopping_scroll_to_top))
            }
        }
    }
}

@Preview
@Composable
private fun ShoppingListDetailPreview() {
    fun text(value: String) = UiText.Dynamic(value)
    fun item(id: String, qty: String, name: String, note: String? = null, from: String? = null, checked: Boolean = false) =
        ShoppingItemUi(
            id = id,
            quantityText = text(qty),
            name = text(name),
            nameIsFood = true,
            note = note?.let(::text),
            attribution = from?.let(::text),
            checked = checked,
        )
    OpenSimmerTheme {
        ShoppingListDetailCompact(
            state = ShoppingListDetailState(
                isLoading = false,
                name = text("Sunday brunch"),
                remainingCount = 12,
                checkedCount = 3,
                progress = 0.2f,
                linkedRecipes = listOf(
                    LinkedRecipeUi("r1", text("Shakshuka"), "", 1, 6),
                    LinkedRecipeUi("r2", text("Lemon ricotta pancakes"), "", 2, 5),
                ),
                sections = listOf(
                    ItemSectionUi(
                        "produce", SectionKind.Aisle, text("Produce"), listOf(
                            item("1", "1", "yellow onion", "diced", "Shakshuka"),
                            item("2", "4", "lemons", "zested and juiced", "Lemon ricotta pancakes ×2"),
                            item("3", "1 pint", "strawberries"),
                        )
                    ),
                    ItemSectionUi("none", SectionKind.NoAisle, text(""), listOf(item("4", "2 tsp", "baking powder"))),
                ),
                checkedItems = listOf(item("5", "1 tsp", "ground cumin", from = "Shakshuka", checked = true)),
            ),
            onEvent = {},
            onNavigateBack = {},
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}
