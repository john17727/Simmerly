package dev.juanrincon.simmerly.recipes.presentation.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import dev.juanrincon.simmerly.core.presentation.navigation.BottomSheetSceneStrategy
import dev.juanrincon.simmerly.core.presentation.navigation.PaneWidths
import dev.juanrincon.simmerly.recipes.presentation.comments.RecipeCommentsPanel
import dev.juanrincon.simmerly.recipes.presentation.cookmode.CookModeScreen
import dev.juanrincon.simmerly.recipes.presentation.details.RecipeDetailsScreen
import dev.juanrincon.simmerly.recipes.presentation.list.RecipeListScreen
import dev.juanrincon.simmerly.recipes.presentation.search.RecipeSearchScreen
import dev.juanrincon.simmerly.timeline.presentation.TimelineEditScreen
import dev.juanrincon.simmerly.timeline.presentation.TimelineScreen
import kotlinx.datetime.LocalDate

/**
 * The Recipes tab's destinations: the list, and a recipe beside it on wide windows or on top of
 * it on a phone, with search, comments, the timeline and cook mode from there.
 *
 * [backStack] is this tab's own stack; [onOpenShoppingList] and [onOpenMealPlan] leave the tab.
 */
@OptIn(
    ExperimentalMaterial3AdaptiveApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalSharedTransitionApi::class,
)
fun EntryProviderScope<NavKey>.recipesSection(
    backStack: NavBackStack<NavKey>,
    sharedTransitionScope: SharedTransitionScope,
    onOpenShoppingList: (listId: String) -> Unit,
    onOpenMealPlan: (date: LocalDate) -> Unit,
) {
    val openRecipe: (String) -> Unit = { recipeId ->
        backStack.removeAll { it is RecipeDestinations.Detail || it is RecipeDestinations.Comments }
        backStack.add(RecipeDestinations.Detail(recipeId))
    }
    entry<RecipeDestinations.List>(
        metadata = ListDetailSceneStrategy.listPane(
            sceneKey = RECIPES_SCENE,
            detailPlaceholder = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Select a recipe to see details")
                }
            }
        )
    ) {
        RecipeListScreen(
            selectedRecipeId = backStack.openRecipeId().orEmpty(),
            modifier = Modifier.fillMaxSize(),
            sharedTransitionScope = sharedTransitionScope,
            onSearchClicked = { backStack.add(RecipeDestinations.Search) },
            onRecipeSelected = openRecipe,
        )
    }
    entry<RecipeDestinations.Search> {
        RecipeSearchScreen(
            onRecipeSelected = openRecipe,
            onNavigateBack = { backStack.removeLastOrNull() },
            sharedTransitionScope = sharedTransitionScope,
            modifier = Modifier.fillMaxSize()
        )
    }
    entry<RecipeDestinations.Detail>(
        metadata = ListDetailSceneStrategy.detailPane(sceneKey = RECIPES_SCENE)
    ) { key ->
        RecipeDetailsScreen(
            recipeId = key.recipeId,
            sharedTransitionScope = sharedTransitionScope,
            onNavigateBack = { backStack.removeLastOrNull() },
            commentsOpen = backStack.commentsOpen(),
            onToggleComments = { id ->
                // The header's Comments button toggles the extra pane on desktop.
                if (backStack.lastOrNull() is RecipeDestinations.Comments) {
                    backStack.removeLastOrNull()
                } else {
                    backStack.add(RecipeDestinations.Comments(id))
                }
            },
            onStartCooking = { backStack.add(RecipeDestinations.CookMode(it)) },
            onOpenTimeline = { backStack.add(RecipeDestinations.Timeline(it)) },
            onNavigateToShoppingList = onOpenShoppingList,
            onOpenMealPlan = onOpenMealPlan,
            modifier = Modifier.fillMaxSize()
        )
    }
    // Full screen at every width: it replaces the recipe rather than sitting beside it.
    entry<RecipeDestinations.Timeline> { key ->
        TimelineScreen(
            recipeId = key.recipeId,
            onNavigateBack = { backStack.removeLastOrNull() },
            onEditEvent = { backStack.add(RecipeDestinations.TimelineEdit(key.recipeId, it)) },
            modifier = Modifier.fillMaxSize()
        )
    }
    entry<RecipeDestinations.TimelineEdit> { key ->
        TimelineEditScreen(
            recipeId = key.recipeId,
            eventId = key.eventId,
            onClose = { backStack.removeLastOrNull() },
            modifier = Modifier.fillMaxSize()
        )
    }
    entry<RecipeDestinations.CookMode>(
        metadata = BottomSheetSceneStrategy.bottomSheet()
    ) { key ->
        CookModeScreen(
            recipeId = key.recipeId,
            onExit = { backStack.removeLastOrNull() },
            modifier = Modifier.fillMaxSize()
        )
    }
    // The extra pane: beside the detail pane where the window has room (400dp, as in the desktop
    // design), a full-screen replacement elsewhere. Same sheet either way.
    entry<RecipeDestinations.Comments>(
        metadata = ListDetailSceneStrategy.extraPane(sceneKey = RECIPES_SCENE) +
            ListDetailSceneStrategy.preferredPaneSize(width = PaneWidths.Comments)
    ) { key ->
        RecipeCommentsPanel(
            recipeId = key.recipeId,
            onClose = { backStack.removeLastOrNull() },
            // The activity resizes for the keyboard rather than panning, so the composer has to
            // lift itself above it.
            modifier = Modifier.fillMaxSize().imePadding()
        )
    }
}

/**
 * The recipe open in the detail pane, or null. Read from the back stack rather than kept in the
 * list's ViewModel, so it stays in step with the detail pane; also remembered for "Where I left off".
 */
fun List<NavKey>.openRecipeId(): String? =
    filterIsInstance<RecipeDestinations.Detail>().lastOrNull()?.recipeId

/** Whether the comments pane is open, which lets it sit beside the recipe on Expanded widths. */
fun List<NavKey>.commentsOpen(): Boolean = any { it is RecipeDestinations.Comments }

/**
 * The list-detail scene this tab's panes belong to. Every tab's entries share one NavDisplay, and
 * ListDetailSceneStrategy groups panes by scene key, so each tab needs its own.
 */
private const val RECIPES_SCENE = "recipes"
