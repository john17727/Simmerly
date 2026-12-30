package dev.juanrincon.opensimmer.navigation.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookingHost
import dev.juanrincon.opensimmer.recipes.presentation.imports.ImportDropArea
import dev.juanrincon.opensimmer.search.presentation.LocalOpenSearch
import dev.juanrincon.opensimmer.search.presentation.SearchRoute
import dev.juanrincon.opensimmer.search.presentation.SearchShortcut
import dev.juanrincon.opensimmer.search.presentation.isSearchShortcut
import dev.juanrincon.opensimmer.settings.domain.AppTab
import dev.juanrincon.opensimmer.settings.domain.StartDestination
import dev.juanrincon.opensimmer.settings.presentation.AppStartViewModel
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import dev.juanrincon.opensimmer.core.presentation.navigation.AppNavRequest
import dev.juanrincon.opensimmer.core.presentation.navigation.ExternalNavRequests
import dev.juanrincon.opensimmer.mealplan.presentation.MealPlanTab
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.profile.presentation.ProfileContent
import dev.juanrincon.opensimmer.profile.presentation.ProfileViewModel
import dev.juanrincon.opensimmer.recipes.presentation.RecipesContent
import dev.juanrincon.opensimmer.shoppinglists.presentation.ShoppingListsContent
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AppContent(
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = koinViewModel(),
    appStartViewModel: AppStartViewModel = koinViewModel(),
) {
    // The start screen is read from local data only, so this blank moment is a frame or two.
    val start = appStartViewModel.start.collectAsState().value
    if (start == null) {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
        return
    }
    AppShell(start, profileViewModel, appStartViewModel, modifier)
}

@Composable
private fun AppShell(
    start: StartDestination,
    profileViewModel: ProfileViewModel,
    appStartViewModel: AppStartViewModel,
    modifier: Modifier,
) {
    var currentDestination by rememberSaveable { mutableStateOf(start.tab()) }
    var isAtRecipesRoot by rememberSaveable { mutableStateOf(true) }
    var isAtShoppingListsRoot by rememberSaveable { mutableStateOf(true) }
    var isAtProfileRoot by rememberSaveable { mutableStateOf(true) }
    // The start screen is applied once per launch, not again after rotation or process restore.
    var startApplied by rememberSaveable { mutableStateOf(false) }
    // A request from one tab for another to handle; that tab consumes it once it is showing.
    var pendingRequest by remember { mutableStateOf(if (startApplied) null else start.request()) }
    SideEffect { startApplied = true }
    // Search goes over the tabs, which stay as they are underneath.
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var isSearchNew by rememberSaveable { mutableStateOf(false) }
    // On a phone a result fills the window, and leaving it goes back to the other results.
    var returnsToSearch by rememberSaveable { mutableStateOf(false) }
    var searchOrigin by rememberSaveable { mutableStateOf(currentDestination) }
    val openSearch = {
        // Already open: the shortcut again shouldn't throw away what was typed.
        if (!isSearchOpen) {
            searchOrigin = currentDestination
            isSearchNew = true
            isSearchOpen = true
            returnsToSearch = false
        }
    }
    val goTo: (AppNavRequest) -> Unit = { request ->
        isSearchOpen = false
        returnsToSearch = false
        pendingRequest = request
        currentDestination = request.destination()
    }
    val returnToSearch = {
        returnsToSearch = false
        isSearchOpen = true
    }
    LaunchedEffect(currentDestination) { appStartViewModel.onTabChanged(currentDestination.tab()) }
    // A tapped reminder wins over the start screen.
    LaunchedEffect(Unit) {
        ExternalNavRequests.requests.collect { request ->
            if (request != null) {
                goTo(request)
                ExternalNavRequests.consumed(request)
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { appStartViewModel.onBackgrounded() }
    val user by profileViewModel.user.collectAsState()
    val baseNavSuiteType =
        NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfoV2())
    // Drilling into a recipe or a list should hide the *bottom bar* on a phone, where the detail
    // screen owns the whole window — but never the rail, which the design keeps alongside it.
    val isRail = baseNavSuiteType in RAIL_TYPES
    val isAtTabRoot = when (currentDestination) {
        AppDestinations.RECIPES -> isAtRecipesRoot
        AppDestinations.SHOPPING_LIST -> isAtShoppingListsRoot
        AppDestinations.PROFILE -> isAtProfileRoot
        else -> true
    }
    val effectiveNavSuiteType =
        if ((!isAtTabRoot || isSearchOpen) && !isRail) NavigationSuiteType.None else baseNavSuiteType
    val saveableStateHolder = rememberSaveableStateHolder()
    // The recipe editor takes dropped pictures itself, and a drop that misses its photo shouldn't leave it.
    var isEditingRecipe by remember { mutableStateOf(false) }
    var isCookModeOpen by remember { mutableStateOf(false) }
    // From the desktop window, which hears it whatever has the focus.
    LaunchedEffect(Unit) { SearchShortcut.presses.collect { if (!isCookModeOpen) openSearch() } }
    ImportDropArea(
        enabled = currentDestination != AppDestinations.RECIPES || !isEditingRecipe,
        onDrop = { drop -> goTo(AppNavRequest.StartImport(drop)) },
        modifier = modifier.onPreviewKeyEvent { event ->
            val searches = event.isSearchShortcut() && !isCookModeOpen
            if (searches) openSearch()
            searches
        },
    ) {
        NavigationSuiteScaffold(
            navigationSuiteType = effectiveNavSuiteType,
            navigationItems = {
                AppDestinations.entries.forEach { destination ->
                    NavigationSuiteItem(
                        icon = {
                            if (destination == AppDestinations.PROFILE) {
                                BadgedBox(badge = { if (user?.hasUpdate == true) Badge() }) {
                                SubcomposeAsyncImage(
                                    model = user?.image,
                                    contentDescription = destination.contentDescription.asString(),
                                    error = {
                                        Icon(
                                            imageVector = Icons.Default.AccountCircle,
                                            contentDescription = destination.contentDescription.asString(),
                                        )
                                    },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(24.dp).clip(CircleShape),
                                )
                                }
                            } else {
                                Icon(
                                    painter = destination.icon.painter(),
                                    contentDescription = destination.contentDescription.asString(),
                                )
                            }
                        },
                        label = {
                            Text(
                                if (destination == AppDestinations.PROFILE)
                                    user?.name ?: destination.label.asString()
                                else
                                    destination.label.asString()
                            )
                        },
                        selected = destination == currentDestination,
                        onClick = {
                            isSearchOpen = false
                            returnsToSearch = false
                            currentDestination = destination
                        },
                    )
                }
            }
        ) {
            CookingHost(Modifier.fillMaxSize(), onCookModeChanged = { isCookModeOpen = it }) { startCooking ->
                // NavigationSuiteScaffold uses a plain `when` block, which fully removes a destination
                // from the composition tree when switching tabs. Without SaveableStateProvider, all
                // rememberSaveable state (e.g. nested nav back stacks, scroll positions) is destroyed
                // and lost when switching away. SaveableStateProvider snapshots and restores that state
                // per destination, so each tab picks up exactly where it left off.
                Box(
                    // Covered by search, so not there for a screen reader either.
                    if (isSearchOpen) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize()
                ) {
                    CompositionLocalProvider(LocalOpenSearch provides openSearch) {
                        saveableStateHolder.SaveableStateProvider(currentDestination) {
                            when (currentDestination) {
                                AppDestinations.RECIPES -> RecipesContent(
                                    onAtRootChanged = { atRoot ->
                                        if (atRoot && !isAtRecipesRoot && returnsToSearch) returnToSearch()
                                        isAtRecipesRoot = atRoot
                                    },
                                    onBrowse = { returnsToSearch = false },
                                    onOpenRecipeChanged = appStartViewModel::onOpenRecipeChanged,
                                    onNavigate = goTo,
                                    onStartCooking = startCooking,
                                    onEditingChanged = { isEditingRecipe = it },
                                    request = pendingRequest?.takeIf { it.destination() == AppDestinations.RECIPES },
                                    onRequestHandled = { pendingRequest = null },
                                    modifier = Modifier.fillMaxSize()
                                )

                                AppDestinations.MEAL_PLAN -> MealPlanTab(
                                    request = pendingRequest as? AppNavRequest.OpenMealPlan,
                                    onRequestHandled = { pendingRequest = null },
                                    onNavigate = goTo,
                                    modifier = Modifier.fillMaxSize()
                                )

                                AppDestinations.SHOPPING_LIST -> ShoppingListsContent(
                                    onAtRootChanged = { atRoot ->
                                        if (atRoot && !isAtShoppingListsRoot && returnsToSearch) returnToSearch()
                                        isAtShoppingListsRoot = atRoot
                                    },
                                    onOpenListChanged = appStartViewModel::onOpenListChanged,
                                    request = pendingRequest as? AppNavRequest.OpenShoppingList,
                                    onRequestHandled = { pendingRequest = null },
                                    modifier = Modifier.fillMaxSize()
                                )

                                AppDestinations.PROFILE -> ProfileContent(
                                    onAtRootChanged = { isAtProfileRoot = it },
                                    request = pendingRequest as? AppNavRequest.OpenGroupSettings,
                                    onRequestHandled = { pendingRequest = null },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
                // The plan has nothing to go back from itself, so its Back is the one that returns.
                BackHandler(enabled = returnsToSearch && currentDestination == AppDestinations.MEAL_PLAN, onBack = returnToSearch)
                if (isSearchOpen) {
                    SearchRoute(
                        isNew = isSearchNew,
                        onStarted = { isSearchNew = false },
                        onOpen = { request ->
                            goTo(request)
                            returnsToSearch = !isRail
                        },
                        onDismiss = {
                            isSearchOpen = false
                            // A result may have been looked at in another tab.
                            currentDestination = searchOrigin
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

// NavigationSuiteScaffoldDefaults.navigationSuiteType() resolves to WideNavigationRailCollapsed on
// a desktop window; the other two are only reachable if the suite type is ever set explicitly.
private val RAIL_TYPES = setOf(
    NavigationSuiteType.WideNavigationRailCollapsed,
    NavigationSuiteType.WideNavigationRailExpanded,
    NavigationSuiteType.NavigationRail,
)

private fun StartDestination.tab(): AppDestinations = when (this) {
    StartDestination.Recipes, is StartDestination.Recipe -> AppDestinations.RECIPES
    is StartDestination.MealPlan -> AppDestinations.MEAL_PLAN
    StartDestination.ShoppingLists, is StartDestination.ShoppingList -> AppDestinations.SHOPPING_LIST
    StartDestination.Profile -> AppDestinations.PROFILE
}

private fun AppNavRequest.destination(): AppDestinations = when (this) {
    is AppNavRequest.OpenShoppingList -> AppDestinations.SHOPPING_LIST
    is AppNavRequest.OpenRecipe, is AppNavRequest.StartImport, is AppNavRequest.OpenImport -> AppDestinations.RECIPES
    is AppNavRequest.OpenMealPlan -> AppDestinations.MEAL_PLAN
    AppNavRequest.OpenGroupSettings -> AppDestinations.PROFILE
}

private fun StartDestination.request(): AppNavRequest? = when (this) {
    is StartDestination.Recipe -> AppNavRequest.OpenRecipe(recipeId)
    is StartDestination.MealPlan -> AppNavRequest.OpenMealPlan(date)
    is StartDestination.ShoppingList -> AppNavRequest.OpenShoppingList(listId)
    else -> null
}

private fun AppDestinations.tab(): AppTab = when (this) {
    AppDestinations.RECIPES -> AppTab.Recipes
    AppDestinations.MEAL_PLAN -> AppTab.MealPlan
    AppDestinations.SHOPPING_LIST -> AppTab.ShoppingList
    AppDestinations.PROFILE -> AppTab.Profile
}
