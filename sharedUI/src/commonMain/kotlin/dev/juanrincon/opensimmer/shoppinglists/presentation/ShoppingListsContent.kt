package dev.juanrincon.opensimmer.shoppinglists.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.juanrincon.opensimmer.core.presentation.navigation.AppNavRequest
import dev.juanrincon.opensimmer.core.presentation.navigation.rememberTwoPaneDirective
import dev.juanrincon.opensimmer.shoppinglists.presentation.detail.ShoppingListDetailRoute
import dev.juanrincon.opensimmer.shoppinglists.presentation.list.ShoppingListsRoute
import dev.juanrincon.opensimmer.shoppinglists.presentation.navigation.ShoppingListDestinations
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.shopping_select_a_list_to_see_its

/** The Shopping List tab: the lists, and a list's items beside them on wide windows or on top of
 * them on a phone. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class, ExperimentalSerializationApi::class)
@Composable
fun ShoppingListsContent(
    modifier: Modifier = Modifier,
    onAtRootChanged: (Boolean) -> Unit = {},
    /** The list open in the detail pane, or null; remembered for the start screen. */
    onOpenListChanged: (String?) -> Unit = {},
    /** A list to open on top of the lists, e.g. from a recipe's "View list" action. */
    request: AppNavRequest.OpenShoppingList? = null,
    onRequestHandled: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(
        configuration = SavedStateConfiguration {
            serializersModule = SerializersModule {
                polymorphic(NavKey::class) {
                    subclassesOfSealed<ShoppingListDestinations>()
                }
            }
        },
        ShoppingListDestinations.Lists
    )

    val isAtRoot by remember { derivedStateOf { backStack.size <= 1 } }
    LaunchedEffect(isAtRoot) { onAtRootChanged(isAtRoot) }
    val openListId = backStack.filterIsInstance<ShoppingListDestinations.Detail>().lastOrNull()?.listId
    LaunchedEffect(openListId) { onOpenListChanged(openListId) }
    // An item to point out in the list being opened, e.g. from search. Not part of the destination:
    // it's done once, not again after a rotation.
    var itemToShow by remember { mutableStateOf<AppNavRequest.OpenShoppingList?>(null) }
    LaunchedEffect(request) {
        if (request != null) {
            itemToShow = request
            backStack.removeAll { it is ShoppingListDestinations.Detail }
            backStack.add(ShoppingListDestinations.Detail(request.listId))
            onRequestHandled()
        }
    }

    NavDisplay(
        backStack = backStack,
        sceneStrategies = listOf(rememberListDetailSceneStrategy(directive = rememberTwoPaneDirective())),
        modifier = modifier.fillMaxSize(),
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<ShoppingListDestinations.Lists>(
                metadata = ListDetailSceneStrategy.listPane(
                    detailPlaceholder = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(stringResource(Res.string.shopping_select_a_list_to_see_its))
                        }
                    }
                )
            ) {
                ShoppingListsRoute(
                    selectedListId = (backStack.lastOrNull() as? ShoppingListDestinations.Detail)?.listId,
                    onListSelected = { listId ->
                        itemToShow = null
                        backStack.removeAll { it is ShoppingListDestinations.Detail }
                        backStack.add(ShoppingListDestinations.Detail(listId))
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            entry<ShoppingListDestinations.Detail>(
                metadata = ListDetailSceneStrategy.detailPane()
            ) { key ->
                ShoppingListDetailRoute(
                    listId = key.listId,
                    showItemId = itemToShow?.takeIf { it.listId == key.listId }?.itemId,
                    onItemShown = { itemToShow = null },
                    onNavigateBack = { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    )
}
