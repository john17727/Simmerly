package dev.juanrincon.simmerly.shoppinglists.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import dev.juanrincon.simmerly.shoppinglists.presentation.detail.ShoppingListDetailScreen
import dev.juanrincon.simmerly.shoppinglists.presentation.list.ShoppingListsScreen

/**
 * The Shopping List tab's destinations: the lists, and a list's items beside them on wide windows
 * or on top of them on a phone. [backStack] is this tab's own stack.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.shoppingListsSection(backStack: NavBackStack<NavKey>) {
    entry<ShoppingListDestinations.Lists>(
        metadata = ListDetailSceneStrategy.listPane(
            sceneKey = SHOPPING_LISTS_SCENE,
            detailPlaceholder = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Select a list to see its items")
                }
            }
        )
    ) {
        ShoppingListsScreen(
            selectedListId = backStack.openListId(),
            onListSelected = { listId ->
                backStack.removeAll { it is ShoppingListDestinations.Detail }
                backStack.add(ShoppingListDestinations.Detail(listId))
            },
            modifier = Modifier.fillMaxSize()
        )
    }
    entry<ShoppingListDestinations.Detail>(
        metadata = ListDetailSceneStrategy.detailPane(sceneKey = SHOPPING_LISTS_SCENE)
    ) { key ->
        ShoppingListDetailScreen(
            listId = key.listId,
            onNavigateBack = { backStack.removeLastOrNull() },
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** The list open in the detail pane, or null; remembered for the start screen. */
fun List<NavKey>.openListId(): String? =
    filterIsInstance<ShoppingListDestinations.Detail>().lastOrNull()?.listId

/** This tab's list-detail scene; see the Recipes section for why each tab has its own. */
private const val SHOPPING_LISTS_SCENE = "shopping-lists"
