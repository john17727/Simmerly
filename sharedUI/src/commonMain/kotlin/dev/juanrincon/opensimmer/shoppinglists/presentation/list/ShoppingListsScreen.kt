package dev.juanrincon.opensimmer.shoppinglists.presentation.list

import dev.juanrincon.opensimmer.core.presentation.ChipIcon
import dev.juanrincon.opensimmer.core.presentation.ChipTone
import dev.juanrincon.opensimmer.core.presentation.OpenSimmerChip
import dev.juanrincon.opensimmer.core.presentation.SelectableChip
import dev.juanrincon.opensimmer.core.presentation.SyncedTextField
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.opensimmer.core.presentation.shimmer
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.models.ListCardFooterUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.models.RecipeThumbUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.models.ShoppingListCardUi
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.orbit.ListDialog
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.orbit.ListFilter
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.orbit.ShoppingListsIntent
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.orbit.ShoppingListsSideEffect
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.orbit.ShoppingListsState
import dev.juanrincon.opensimmer.shoppinglists.presentation.shared.ConfirmDeleteListDialog
import dev.juanrincon.opensimmer.shoppinglists.presentation.shared.ListNameDialog
import dev.juanrincon.opensimmer.shoppinglists.presentation.shared.ListProgressBar
import dev.juanrincon.opensimmer.shoppinglists.presentation.shared.RecipeAvatar
import dev.juanrincon.opensimmer.shoppinglists.presentation.shared.RecipeThumb
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_delete
import opensimmer.shared.generated.resources.common_items
import opensimmer.shared.generated.resources.common_recipes
import opensimmer.shared.generated.resources.common_rename
import opensimmer.shared.generated.resources.common_save
import opensimmer.shared.generated.resources.common_try_again
import opensimmer.shared.generated.resources.shopping_added_by_hand
import opensimmer.shared.generated.resources.shopping_added_by_hand_text
import opensimmer.shared.generated.resources.shopping_all_checked_text
import opensimmer.shared.generated.resources.shopping_checked
import opensimmer.shared.generated.resources.shopping_close_search
import opensimmer.shared.generated.resources.shopping_create
import opensimmer.shared.generated.resources.shopping_extras
import opensimmer.shared.generated.resources.shopping_from_recipes
import opensimmer.shared.generated.resources.shopping_household
import opensimmer.shared.generated.resources.shopping_items_from_recipe
import opensimmer.shared.generated.resources.shopping_mine
import opensimmer.shared.generated.resources.shopping_more_options_for
import opensimmer.shared.generated.resources.shopping_new_list
import opensimmer.shared.generated.resources.shopping_no_items_yet
import opensimmer.shared.generated.resources.shopping_no_lists_match
import opensimmer.shared.generated.resources.shopping_none_checked
import opensimmer.shared.generated.resources.shopping_quantity
import opensimmer.shared.generated.resources.shopping_recipe_photo
import opensimmer.shared.generated.resources.shopping_recipes_and_extras
import opensimmer.shared.generated.resources.shopping_rename_list
import opensimmer.shared.generated.resources.shopping_search_lists
import opensimmer.shared.generated.resources.shopping_shopping_lists
import opensimmer.shared.generated.resources.shopping_start_one_with_new_list_then
import opensimmer.shared.generated.resources.shopping_you_have_no_shopping_lists_yet
import opensimmer.shared.generated.resources.shopping_your_household_has_no_shopping_lists

@Composable
fun ShoppingListsRoute(
    onListSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedListId: String? = null,
    viewModel: ShoppingListsViewModel = koinViewModel(),
) {
    val state by viewModel.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    viewModel.collectSideEffect { sideEffect ->
        when (sideEffect) {
            is ShoppingListsSideEffect.OpenList -> onListSelected(sideEffect.listId)
            is ShoppingListsSideEffect.ShowMessage ->
                snackbarHostState.showSnackbar(sideEffect.message.asStringSuspend())
        }
    }

    ShoppingListsScreen(
        state = state,
        selectedListId = selectedListId,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@Composable
internal fun ShoppingListsScreen(
    state: ShoppingListsState,
    selectedListId: String?,
    onEvent: (ShoppingListsIntent) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    if (isTwoPaneWidth()) {
        ShoppingListsExpanded(
            state = state,
            selectedListId = selectedListId,
            onEvent = onEvent,
            snackbarHostState = snackbarHostState,
            modifier = modifier,
        )
    } else {
        ShoppingListsCompact(
            state = state,
            onEvent = onEvent,
            snackbarHostState = snackbarHostState,
            modifier = modifier,
        )
    }
}

@Composable
private fun ShoppingListsCompact(
    state: ShoppingListsState,
    onEvent: (ShoppingListsIntent) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopBar(
                isSearching = state.isSearching,
                query = state.query,
                scrollBehavior = scrollBehavior,
                onEvent = onEvent,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onEvent(ShoppingListsIntent.OnNewListClicked) },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(Res.string.shopping_new_list), fontWeight = FontWeight.SemiBold) },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            FilterRow(selected = state.filter, onEvent = onEvent)
            PullToRefreshBox(
                isRefreshing = state.isLoading && state.allLists != null,
                onRefresh = { onEvent(ShoppingListsIntent.OnRefresh) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.allLists == null && state.error != null -> ErrorState(
                        message = state.error?.asString().orEmpty(),
                        onRetry = { onEvent(ShoppingListsIntent.OnRefresh) },
                    )

                    state.allLists == null -> LoadingState()

                    state.lists.isEmpty() -> EmptyState(state)

                    // One column on a phone; more as the window widens (an unfolded foldable).
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 320.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.lists, key = { it.id }) { list ->
                            ShoppingListCard(
                                list = list,
                                onClick = { onEvent(ShoppingListsIntent.OnListClicked(list.id)) },
                                onRename = { onEvent(ShoppingListsIntent.OnRenameClicked(list.id)) },
                                onDelete = { onEvent(ShoppingListsIntent.OnDeleteClicked(list.id)) },
                                modifier = Modifier.fillMaxHeight().animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    ListDialogs(state = state, onEvent = onEvent)
}

/** The create, rename and delete dialogs, shared by the phone and desktop layouts. */
@Composable
internal fun ListDialogs(state: ShoppingListsState, onEvent: (ShoppingListsIntent) -> Unit) {
    when (val dialog = state.dialog) {
        ListDialog.None -> Unit
        ListDialog.Create -> ListNameDialog(
            title = stringResource(Res.string.shopping_new_list),
            confirmLabel = stringResource(Res.string.shopping_create),
            initialName = "",
            onConfirm = { onEvent(ShoppingListsIntent.OnCreateConfirmed(it)) },
            onDismiss = { onEvent(ShoppingListsIntent.OnDialogDismissed) },
        )

        is ListDialog.Rename -> ListNameDialog(
            title = stringResource(Res.string.shopping_rename_list),
            confirmLabel = stringResource(Res.string.common_save),
            initialName = dialog.currentName,
            onConfirm = { onEvent(ShoppingListsIntent.OnRenameConfirmed(it)) },
            onDismiss = { onEvent(ShoppingListsIntent.OnDialogDismissed) },
        )

        is ListDialog.ConfirmDelete -> ConfirmDeleteListDialog(
            name = dialog.name.asString(),
            onConfirm = { onEvent(ShoppingListsIntent.OnDeleteConfirmed) },
            onDismiss = { onEvent(ShoppingListsIntent.OnDialogDismissed) },
        )
    }
}

/**
 * "Shopping lists" in the large collapsing bar shared with Recipes and Profile, with search on the right. Searching swaps the title for the search field.
 */
@Composable
private fun TopBar(
    isSearching: Boolean,
    query: String,
    scrollBehavior: TopAppBarScrollBehavior,
    onEvent: (ShoppingListsIntent) -> Unit,
) {
    if (isSearching) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
        TopAppBar(
            title = {
                SyncedTextField(
                    value = query,
                    onValueChange = { onEvent(ShoppingListsIntent.OnQueryChanged(it)) },
                    placeholder = { Text(stringResource(Res.string.shopping_search_lists)) },
                    singleLine = true,
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedIndicatorColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
            },
            actions = {
                IconButton(onClick = { onEvent(ShoppingListsIntent.OnSearchToggled) }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.shopping_close_search))
                }
            },
            scrollBehavior = scrollBehavior,
        )
    } else {
        LargeFlexibleTopAppBar(
            title = { Text(stringResource(Res.string.shopping_shopping_lists)) },
            actions = {
                IconButton(onClick = { onEvent(ShoppingListsIntent.OnSearchToggled) }) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = stringResource(Res.string.shopping_search_lists),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            scrollBehavior = scrollBehavior,
        )
    }
}

@Composable
private fun FilterRow(selected: ListFilter, onEvent: (ShoppingListsIntent) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
    ) {
        FilterChips(selected = selected, onEvent = onEvent)
    }
}

/** The Mine / Household chips. */
@Composable
internal fun FilterChips(selected: ListFilter, onEvent: (ShoppingListsIntent) -> Unit) {
    ListFilter.entries.forEach { filter ->
        SelectableChip(
            label = when (filter) {
                ListFilter.Mine -> stringResource(Res.string.shopping_mine)
                ListFilter.Household -> stringResource(Res.string.shopping_household)
            },
            selected = filter == selected,
            onClick = { onEvent(ShoppingListsIntent.OnFilterSelected(filter)) },
        )
    }
}

@Composable
private fun ShoppingListCard(
    list: ShoppingListCardUi,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = list.name.asString(),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = itemSummary(list.itemCount, list.checkedCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ListMenu(
                    listName = list.name.asString(),
                    onRename = onRename,
                    onDelete = onDelete,
                    modifier = Modifier.offset(x = 12.dp, y = (-12).dp),
                )
            }
            ListProgressBar(progress = list.progress)
            if (list.footer != ListCardFooterUi.Empty) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CardFooter(list.footer)
            }
        }
    }
}

@Composable
private fun ListMenu(
    listName: String,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = stringResource(Res.string.shopping_more_options_for, listName),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.common_rename)) },
                onClick = { expanded = false; onRename() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.common_delete), color = MaterialTheme.colorScheme.error) },
                onClick = { expanded = false; onDelete() },
            )
        }
    }
}

@Composable
private fun CardFooter(footer: ListCardFooterUi) {
    when (footer) {
        ListCardFooterUi.Empty -> Unit

        is ListCardFooterUi.OneRecipe -> FooterRow(
            leading = {
                RecipeThumb(
                    imageUrl = footer.recipe.imageUrl,
                    contentDescription = stringResource(Res.string.shopping_recipe_photo, footer.recipe.name.asString()),
                    size = 48.dp,
                )
            },
            title = footer.recipe.name.asString(),
            subtitle = pluralStringResource(Res.plurals.shopping_items_from_recipe, footer.itemCount, footer.itemCount),
            trailing = { QuantityPill(footer.quantity) },
        )

        is ListCardFooterUi.SeveralRecipes -> FooterRow(
            leading = { AvatarStack(footer.recipes, footer.recipeCount) },
            title = pluralStringResource(Res.plurals.common_recipes, footer.recipeCount, footer.recipeCount),
            subtitle = footer.recipeNames.map { it.asString() }.joinToString(),
        )

        is ListCardFooterUi.AddedByHand -> FooterRow(
            leading = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Icon(
                        Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            title = stringResource(Res.string.shopping_added_by_hand),
            subtitle = buildString {
                append(footer.itemNames.map { it.asString() }.joinToString())
                val more = footer.itemCount - footer.itemNames.size
                if (more > 0) append(", +$more")
            },
        )

        is ListCardFooterUi.RecipesAndExtras -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FooterRow(
                leading = { AvatarStack(footer.recipes, footer.recipeCount) },
                title = stringResource(Res.string.shopping_recipes_and_extras, pluralStringResource(Res.plurals.common_recipes, footer.recipeCount, footer.recipeCount), pluralStringResource(Res.plurals.shopping_extras, footer.byHandCount, footer.byHandCount)),
                subtitle = footer.recipeNames.map { it.asString() }.joinToString(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OpenSimmerChip(
                    label = stringResource(Res.string.shopping_from_recipes, footer.fromRecipesCount),
                    icon = { ChipIcon(Icons.Rounded.Restaurant) },
                )
                OpenSimmerChip(
                    label = stringResource(Res.string.shopping_added_by_hand_text, footer.byHandCount),
                    tone = ChipTone.Neutral,
                    icon = { ChipIcon(Icons.Rounded.EditNote) },
                )
            }
        }
    }
}

@Composable
private fun FooterRow(
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun QuantityPill(quantity: Int) {
    val description = stringResource(Res.string.shopping_quantity, quantity)
    Text(
        text = "×$quantity",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .semantics { contentDescription = description }
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** Overlapping recipe avatars, ending in a "+N" bubble when there are more recipes than shown. */
@Composable
private fun AvatarStack(recipes: List<RecipeThumbUi>, recipeCount: Int) {
    val ring = MaterialTheme.colorScheme.surfaceContainerLow
    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
        recipes.forEach { recipe ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(ring),
            ) {
                RecipeAvatar(recipe.imageUrl)
            }
        }
        val overflow = recipeCount - recipes.size
        if (overflow > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .border(2.dp, ring, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Text(
                    text = "+$overflow",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
internal fun LoadingState() {
    val shimmerColors = listOf(
        MaterialTheme.colorScheme.surfaceContainer,
        MaterialTheme.colorScheme.surfaceContainerHighest,
        MaterialTheme.colorScheme.surfaceContainer,
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .shimmer(shimmerColors, shape = RoundedCornerShape(12.dp))
            )
        }
    }
}

@Composable
internal fun EmptyState(state: ShoppingListsState) {
    CenteredMessage(
        title = when {
            state.query.isNotBlank() -> stringResource(Res.string.shopping_no_lists_match, state.query.trim())
            state.filter == ListFilter.Mine -> stringResource(Res.string.shopping_you_have_no_shopping_lists_yet)
            else -> stringResource(Res.string.shopping_your_household_has_no_shopping_lists)
        },
        body = if (state.query.isNotBlank()) null else stringResource(Res.string.shopping_start_one_with_new_list_then),
    )
}

@Composable
internal fun ErrorState(message: String, onRetry: () -> Unit) {
    CenteredMessage(title = message, body = null) {
        OutlinedButton(onClick = onRetry) { Text(stringResource(Res.string.common_try_again)) }
    }
}

@Composable
private fun CenteredMessage(
    title: String,
    body: String?,
    action: (@Composable () -> Unit)? = null,
) {
    // Scrollable so pull-to-refresh still works on an empty screen.
    LazyColumn(
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 64.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Icon(
                Icons.Rounded.ShoppingCart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            if (body != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (action != null) {
                Spacer(Modifier.height(16.dp))
                action()
            }
        }
    }
}

@Composable
private fun itemSummary(itemCount: Int, checkedCount: Int): String {
    val items = pluralStringResource(Res.plurals.common_items, itemCount, itemCount)
    val checked = when {
        itemCount == 0 -> return stringResource(Res.string.shopping_no_items_yet)
        checkedCount == 0 -> stringResource(Res.string.shopping_none_checked)
        checkedCount == itemCount -> stringResource(Res.string.shopping_all_checked_text)
        else -> stringResource(Res.string.shopping_checked, checkedCount)
    }
    return "$items · $checked"
}

@Preview
@Composable
private fun ShoppingListsPreview() {
    OpenSimmerTheme {
        ShoppingListsCompact(
            state = ShoppingListsState(
                allLists = previewLists,
                lists = previewLists,
            ),
            onEvent = {},
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}

private val previewLists = run {
    val recipe = RecipeThumbUi("r1", UiText.Dynamic("Beef and broccoli"), "")
    fun names(vararg names: String) = names.map { UiText.Dynamic(it) }
    listOf(
        ShoppingListCardUi(
            "1", UiText.Dynamic("Tonight's dinner"), "u", 11, 1, 1 / 11f,
            ListCardFooterUi.OneRecipe(recipe, 11, 1),
        ),
        ShoppingListCardUi(
            "2", UiText.Dynamic("Week of Oct 26"), "u", 34, 0, 0f,
            ListCardFooterUi.SeveralRecipes(
                List(3) { recipe.copy(recipeId = "r$it") }, 4,
                names("Beef and broccoli", "Shakshuka", "Pad see ew", "Miso salmon"),
            ),
        ),
        ShoppingListCardUi(
            "3", UiText.Dynamic("Costco run"), "u", 9, 6, 6 / 9f,
            ListCardFooterUi.AddedByHand(names("Paper towels", "olive oil", "coffee beans"), 9),
        ),
        ShoppingListCardUi(
            "4", UiText.Dynamic("Sunday brunch"), "u", 15, 3, 0.2f,
            ListCardFooterUi.RecipesAndExtras(
                List(2) { recipe.copy(recipeId = "r$it") }, 2,
                names("Shakshuka", "Lemon ricotta pancakes"), 10, 5,
            ),
        ),
    )
}
