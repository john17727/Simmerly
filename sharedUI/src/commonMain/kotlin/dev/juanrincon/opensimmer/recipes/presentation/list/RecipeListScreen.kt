package dev.juanrincon.opensimmer.recipes.presentation.list

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.juanrincon.opensimmer.recipes.domain.query.OrganizerGroup
import dev.juanrincon.opensimmer.recipes.domain.query.Organizer
import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.paging.compose.LazyPagingItems
import androidx.paging.LoadState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.text.font.FontWeight
import dev.juanrincon.opensimmer.core.presentation.asStringSuspend
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListSideEffect
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
import kotlinx.coroutines.launch
import androidx.paging.compose.collectAsLazyPagingItems
import coil3.compose.AsyncImage
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookShelf
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbooksViewModel
import dev.juanrincon.opensimmer.cookbooks.presentation.DeletedCookbook
import dev.juanrincon.opensimmer.cookbooks.presentation.DeletedCookbookSnackbar
import dev.juanrincon.opensimmer.cookbooks.presentation.RefreshCookbooksOnResume
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksIntent
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.opensimmer.core.presentation.shimmer
import dev.juanrincon.opensimmer.core.presentation.shimmerColors
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportHubIntent
import dev.juanrincon.opensimmer.recipes.presentation.imports.RecipeImports
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FilterText
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.opensimmer.recipes.presentation.shared.CategoriesAndTags
import dev.juanrincon.opensimmer.recipes.presentation.shared.OnOrganizerClick
import dev.juanrincon.opensimmer.recipes.presentation.shared.RatingInput
import dev.juanrincon.opensimmer.recipes.presentation.shared.RatingStars
import dev.juanrincon.opensimmer.recipes.presentation.shared.RecipeTimes
import dev.juanrincon.opensimmer.recipes.presentation.shared.TagRow
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_open
import opensimmer.shared.generated.resources.common_undo
import opensimmer.shared.generated.resources.recipes_add_to_favorites
import opensimmer.shared.generated.resources.recipes_couldnt_refresh_recipes
import opensimmer.shared.generated.resources.recipes_couldnt_save_the_cookbook_check_your
import opensimmer.shared.generated.resources.recipes_favorite
import opensimmer.shared.generated.resources.recipes_imported
import opensimmer.shared.generated.resources.recipes_is_in_cookbooks
import opensimmer.shared.generated.resources.recipes_is_now_a_shortcut_youve_picked
import opensimmer.shared.generated.resources.recipes_pinned_it_stays_in_your_row
import opensimmer.shared.generated.resources.recipes_remove_from_favorites
import opensimmer.shared.generated.resources.recipes_removed_from_shortcuts
import opensimmer.shared.generated.resources.recipes_shuffled_pull_down_on_the_list

@Composable
fun RecipeListRoute(
    selectedRecipeId: String,
    onRecipeSelected: (recipeId: String) -> Unit,
    onSearchClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenCookbook: (cookbookId: String) -> Unit = {},
    onSeeAllCookbooks: () -> Unit = {},
    /** A cookbook just deleted from its screen: this screen shows its Undo snackbar. */
    deletedCookbook: DeletedCookbook? = null,
    onDeletedCookbookShown: () -> Unit = {},
    /** New cookbook from All cookbooks: open the Filters sheet, then Save makes it. */
    openFilters: Boolean = false,
    onOpenFiltersHandled: () -> Unit = {},
    imports: RecipeImports? = null,
    /** A category or tag tapped on a recipe, to filter by alone. */
    showOnly: ShowOnly? = null,
    onShowOnlyHandled: () -> Unit = {},
    /** Undo on its message: the filters are back already, and this reopens the cookbook it left. */
    onUndoShowOnly: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    viewModel: RecipeListViewModel = koinViewModel(),
    cookbooksViewModel: CookbooksViewModel = koinViewModel(),
) {
    val lazyPagingItems = viewModel.recipes.collectAsLazyPagingItems()
    val state by viewModel.stateFlow.collectAsState()
    val cookbooks by cookbooksViewModel.stateFlow.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    CollectListEffects(viewModel, snackbarHostState, onOpenCookbook, onUndoShowOnly)
    ShowOnlyEffect(showOnly, viewModel, cookbooks.shelf, onShowOnlyHandled)
    RefreshCookbooksOnResume(cookbooksViewModel)
    DeletedCookbookSnackbar(deletedCookbook, snackbarHostState, cookbooksViewModel::onEvent, onDeletedCookbookShown)
    imports?.let { ImportedSnackbar(it, snackbarHostState) }
    // The shelf is for browsing: it steps aside while anything is filtered or sorted.
    val shelf: (@Composable () -> Unit)? = if (cookbooks.loaded && !cookbooks.isEmpty && state.query.isDefault) {
        { CookbookShelf(cookbooks.shelf, onOpen = { onOpenCookbook(it.id) }, onSeeAll = onSeeAllCookbooks) }
    } else null
    RecipeListScreen(
        lazyPagingItems = lazyPagingItems,
        state = state,
        selectedRecipeId = selectedRecipeId,
        onEvent = viewModel::onEvent,
        onRecipeSelected = onRecipeSelected,
        onSearchClicked = onSearchClicked,
        onRefreshed = { cookbooksViewModel.onEvent(CookbooksIntent.OnRefresh) },
        snackbarHostState = snackbarHostState,
        shelf = shelf,
        imports = imports,
        openFilters = openFilters,
        onOpenFiltersHandled = onOpenFiltersHandled,
        sharedTransitionScope = sharedTransitionScope,
        modifier = modifier
    )
}

/** A category or tag tapped on a recipe, and the cookbook the recipe was opened from. */
@Immutable
data class ShowOnly(val group: OrganizerGroup, val organizer: Organizer, val leftCookbookId: String?)

/** Makes [showOnly] the only filter, once. */
@Composable
internal fun ShowOnlyEffect(
    showOnly: ShowOnly?,
    viewModel: RecipeListViewModel,
    cookbooks: List<Cookbook>,
    onHandled: () -> Unit,
) {
    LaunchedEffect(showOnly) {
        if (showOnly == null) return@LaunchedEffect
        val left = cookbooks.firstOrNull { it.id == showOnly.leftCookbookId }?.name
        viewModel.onEvent(RecipeListIntent.OnShowOnly(showOnly.group, showOnly.organizer, left))
        onHandled()
    }
}

/** Says when an import finished out of sight. The recipe is already in the list by then. */
@Composable
internal fun ImportedSnackbar(imports: RecipeImports, snackbar: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    val done = imports.state.jobs.firstOrNull { it.phase is ImportPhase.Done }
    LaunchedEffect(done?.id) {
        val recipe = (done?.phase as? ImportPhase.Done)?.recipe ?: return@LaunchedEffect
        imports.onEvent(ImportHubIntent.Dismissed(done.id))
        // Dismissing changes this effect's key, which would take the message away with it.
        scope.launch {
            val result = snackbar.showSnackbar(getString(Res.string.recipes_imported, recipe.name), actionLabel = getString(Res.string.common_open), duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) imports.onOpenImported(recipe.id)
        }
    }
}

/** Messages from the list: saved cookbooks, shuffles, and shortcut changes with their Undo. */
@Composable
internal fun CollectListEffects(
    viewModel: RecipeListViewModel,
    snackbar: SnackbarHostState,
    onOpenCookbook: (String) -> Unit,
    onUndoShowOnly: () -> Unit,
) {
    LaunchedEffect(viewModel) {
        // Each snackbar runs in its own child of this effect, so a waiting one doesn't hold up the
        // next side effect.
        val effectScope = this
        viewModel.sideEffectFlow.collect { effect ->
            effectScope.launch {
                when (effect) {
                    is RecipeListSideEffect.CookbookSaved -> {
                        val result = snackbar.showSnackbar(getString(Res.string.recipes_is_in_cookbooks, effect.name), actionLabel = getString(Res.string.common_open))
                        if (result == SnackbarResult.ActionPerformed) onOpenCookbook(effect.cookbookId)
                    }
                    is RecipeListSideEffect.ShowingOnly -> {
                        // An earlier one's Undo would put back the wrong filters.
                        snackbar.currentSnackbarData?.dismiss()
                        val result = snackbar.showSnackbar(
                            FilterText.showingOnly(effect.group, effect.organizer.name, effect.leftCookbook).asStringSuspend(),
                            actionLabel = getString(Res.string.common_undo),
                            duration = SnackbarDuration.Long,
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.onEvent(RecipeListIntent.OnFiltersChanged(effect.previous))
                            onUndoShowOnly()
                        }
                    }
                    RecipeListSideEffect.CookbookSaveFailed ->
                        snackbar.showSnackbar(getString(Res.string.recipes_couldnt_save_the_cookbook_check_your))
                    RecipeListSideEffect.Shuffled -> snackbar.showSnackbar(getString(Res.string.recipes_shuffled_pull_down_on_the_list))
                    RecipeListSideEffect.ShortcutPinned -> snackbar.showSnackbar(getString(Res.string.recipes_pinned_it_stays_in_your_row))
                    is RecipeListSideEffect.ShortcutLearned -> {
                        val result = snackbar.showSnackbar(
                            getString(Res.string.recipes_is_now_a_shortcut_youve_picked, FilterText.shortcut(effect.shortcut).asStringSuspend(), effect.days),
                            actionLabel = getString(Res.string.common_undo),
                            duration = SnackbarDuration.Long,
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.onEvent(RecipeListIntent.OnShortcutRemoved(effect.shortcut.key, fromMenu = false))
                        }
                    }
                    is RecipeListSideEffect.ShortcutRemoved -> {
                        val result = snackbar.showSnackbar(
                            getString(Res.string.recipes_removed_from_shortcuts),
                            actionLabel = getString(Res.string.common_undo),
                            duration = SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.onEvent(RecipeListIntent.OnShortcutRestored(effect.index, effect.shortcut))
                        }
                    }
                }
            }
        }
    }
}

/** Whether a refresh is replacing recipes that are already on screen (not the first load). */
internal val LazyPagingItems<*>.isRefreshingExistingItems: Boolean
    get() = loadState.refresh is LoadState.Loading && itemCount > 0

@Composable
internal fun RecipeListScreen(
    lazyPagingItems: LazyPagingItems<RecipeSummary>,
    state: RecipeListState,
    selectedRecipeId: String,
    onEvent: (RecipeListIntent) -> Unit,
    onRecipeSelected: (recipeId: String) -> Unit,
    onSearchClicked: () -> Unit,
    /** Pulled to refresh: the shelf refreshes along with the recipes. */
    onRefreshed: () -> Unit,
    snackbarHostState: SnackbarHostState,
    shelf: (@Composable () -> Unit)?,
    imports: RecipeImports?,
    openFilters: Boolean,
    onOpenFiltersHandled: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null
) {
    val lazyListState = rememberLazyListState()
    val lazyGridState = rememberLazyGridState()

    // A failed refresh keeps the cached recipes on screen, so it is reported as a message. The
    // load state is a new object per failure, so each one shows once.
    val refreshState = lazyPagingItems.loadState.refresh
    LaunchedEffect(refreshState) {
        if (refreshState is LoadState.Error && lazyPagingItems.itemCount > 0) {
            snackbarHostState.showSnackbar(getString(Res.string.recipes_couldnt_refresh_recipes))
        }
    }

    if (isTwoPaneWidth()) {
        SelectableList(
            lazyPagingItems = lazyPagingItems,
            onFavoriteToggled = { id, favorite -> onEvent(RecipeListIntent.OnFavoriteToggled(id, favorite)) },
            onRatingChanged = { id, rating -> onEvent(RecipeListIntent.OnRatingChanged(id, rating)) },
            selected = selectedRecipeId,
            onRecipeSelected = onRecipeSelected,
            state = lazyListState,
            onRefreshed = onRefreshed,
            snackbarHostState = snackbarHostState,
            modifier = modifier
        )
    } else {
        CompactRecipeList(
            lazyPagingItems = lazyPagingItems,
            state = state,
            onEvent = onEvent,
            onSearchClicked = onSearchClicked,
            onRefreshed = onRefreshed,
            onRecipeSelected = onRecipeSelected,
            sharedTransitionScope = sharedTransitionScope,
            lazyGridState = lazyGridState,
            snackbarHostState = snackbarHostState,
            shelf = shelf,
            imports = imports,
            openFilters = openFilters,
            onOpenFiltersHandled = onOpenFiltersHandled,
            modifier = modifier
        )
    }
}

@Composable
fun RecipeCard(
    recipe: RecipeSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    sharedTransitionScope: SharedTransitionScope? = null,
    /** Called with the new favorite state when the heart is tapped. `null` makes it display-only. */
    onFavoriteClick: ((Boolean) -> Unit)? = null,
    /** Called with a whole-star rating (or `null` to clear) from the expanded card's stars. The
     * expanded card only exists in the desktop list pane. `null` makes the stars display-only. */
    onRatingChange: ((Double?) -> Unit)? = null,
    /** Cross-fades between the collapsed and expanded card. Only the two-pane list needs it; leaving
     * it off avoids an `AnimatedContent` (and its transition) per card everywhere else. */
    animateSelection: Boolean = false,
    /** A category or tag tapped on the expanded card. */
    onOrganizerClick: OnOrganizerClick = { _, _ -> },
    /** "Made 3 weeks ago", shown in the meta row while the list is sorted by last made. */
    madeLabel: String? = null,
) {
    val content: @Composable (Boolean) -> Unit = { isSelected ->
        if (isSelected) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 32.dp),
            ) {
                AsyncImage(
                    model = recipe.image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(200.dp, 400.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
                Text(
                    recipe.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                if (onRatingChange != null) {
                    RatingInput(
                        recipe.rating,
                        onRatingChange = onRatingChange,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                } else {
                    RatingStars(recipe.rating, modifier = Modifier.padding(horizontal = 8.dp))
                }
                if (recipe.description.isNotBlank()) {
                    Text(
                        recipe.description,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
                RecipeTimes(
                    recipe.totalTime,
                    recipe.prepTime,
                    recipe.performTime,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                )
                CategoriesAndTags(recipe.categories, recipe.tags, onOrganizerClick = onOrganizerClick)
            }
        } else {
            val interactionSource = remember { MutableInteractionSource() }
            val hovered by interactionSource.collectIsHoveredAsState()
            Box(modifier = modifier) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth().hoverable(interactionSource),
                onClick = onClick,
                interactionSource = interactionSource,
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.outlinedCardColors(
                    containerColor = if (hovered) MaterialTheme.colorScheme.surfaceContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                ) {
                    val sharedModifier = if (sharedTransitionScope != null) {
                        // Only here: it throws outside a NavDisplay, as in previews.
                        val animatedScope = LocalNavAnimatedContentScope.current
                        with(sharedTransitionScope) {
                            Modifier.sharedElement(
                                sharedContentState = rememberSharedContentState(key = "recipe-image-${recipe.id}"),
                                animatedVisibilityScope = animatedScope,
                            )
                        }
                    } else Modifier
                    AsyncImage(
                        model = recipe.image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(100.dp).then(sharedModifier)
                            .clip(MaterialTheme.shapes.small)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        // Leaves room for the favorite indicator in the top-right corner.
                        modifier = Modifier.fillMaxWidth().padding(end = 32.dp)
                    ) {
                        Text(
                            recipe.name,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        RecipeLimitedMetaRow(
                            recipe.rating,
                            recipe.totalTime,
                            madeLabel = madeLabel,
                        )
                        TagRow(recipe.tags)
                    }
                }
            }
            FavoriteHeart(
                favorite = recipe.isFavorite,
                onClick = onFavoriteClick?.let { click -> { click(!recipe.isFavorite) } },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp)
            )
            }
        }
    }
    if (animateSelection) {
        AnimatedContent(
            selected,
            transitionSpec = {
                fadeIn() togetherWith fadeOut() using SizeTransform(clip = false)
            },
            label = "RecipeCardExpand",
            content = { content(it) }
        )
    } else {
        content(selected)
    }
}

/** The heart in a card's top-right corner: outlined, or filled coral for a favorite. */
@Composable
private fun FavoriteHeart(
    favorite: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val icon: @Composable () -> Unit = {
        Icon(
            if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = if (onClick != null) {
                if (favorite) stringResource(Res.string.recipes_remove_from_favorites) else stringResource(Res.string.recipes_add_to_favorites)
            } else if (favorite) stringResource(Res.string.recipes_favorite) else null,
            tint = if (favorite) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
    if (onClick != null) {
        IconButton(onClick = onClick, modifier = modifier.size(40.dp), content = icon)
    } else {
        Box(modifier = modifier.size(40.dp), contentAlignment = Alignment.Center) { icon() }
    }
}

@Composable
fun RecipeCardSkeleton(modifier: Modifier = Modifier) {
    val shimmerColors = shimmerColors()
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .shimmer(shimmerColors, shape = MaterialTheme.shapes.medium)
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer(shimmerColors, shape = MaterialTheme.shapes.small)
                )
                Box(
                    modifier = Modifier
                        .width(80.dp)
                        .height(14.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer(shimmerColors, shape = MaterialTheme.shapes.small)
                )
            }
        }
    }
}

@Composable
private fun RecipeLimitedMetaRow(
    rating: Double?,
    totalTime: String?,
    modifier: Modifier = Modifier,
    madeLabel: String? = null,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        madeLabel?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        }
        RatingStars(rating)
        totalTime?.let {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Outlined.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
