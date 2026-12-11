package dev.juanrincon.simmerly.navigation.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.juanrincon.simmerly.settings.domain.AppTab
import dev.juanrincon.simmerly.settings.domain.StartDestination
import dev.juanrincon.simmerly.settings.presentation.AppStartViewModel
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import dev.juanrincon.simmerly.core.presentation.navigation.AppNavRequest
import dev.juanrincon.simmerly.core.presentation.navigation.ExternalNavRequests
import dev.juanrincon.simmerly.core.presentation.asString
import dev.juanrincon.simmerly.profile.presentation.ProfileViewModel
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import dev.juanrincon.simmerly.core.presentation.navigation.BottomSheetSceneStrategy
import dev.juanrincon.simmerly.core.presentation.navigation.isProfileTwoPane
import dev.juanrincon.simmerly.core.presentation.navigation.rememberSheetOrDialogSceneStrategy
import dev.juanrincon.simmerly.core.presentation.navigation.rememberTwoPaneDirective
import dev.juanrincon.simmerly.mealplan.presentation.navigation.mealPlanSection
import dev.juanrincon.simmerly.mealplan.presentation.navigation.mealPlanStack
import dev.juanrincon.simmerly.profile.presentation.ProfileBackStackEffect
import dev.juanrincon.simmerly.profile.presentation.isProfileAtRoot
import dev.juanrincon.simmerly.profile.presentation.navigation.rememberProfileTwoPaneSceneStrategy
import dev.juanrincon.simmerly.profile.presentation.profileSection
import dev.juanrincon.simmerly.recipes.presentation.navigation.commentsOpen
import dev.juanrincon.simmerly.recipes.presentation.navigation.openRecipeId
import dev.juanrincon.simmerly.recipes.presentation.navigation.recipeDetailStack
import dev.juanrincon.simmerly.recipes.presentation.navigation.recipesSection
import dev.juanrincon.simmerly.shoppinglists.presentation.navigation.openListId
import dev.juanrincon.simmerly.shoppinglists.presentation.navigation.shoppingListDetailStack
import dev.juanrincon.simmerly.shoppinglists.presentation.navigation.shoppingListsSection

@Composable
fun AppContent(
    profileViewModel: ProfileViewModel = koinViewModel(),
    appStartViewModel: AppStartViewModel = koinViewModel(),
    modifier: Modifier = Modifier,
) {
    // The start screen is read from local data only, so this blank moment is a frame or two.
    val start = appStartViewModel.start.collectAsState().value
    if (start == null) {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
        return
    }
    AppShell(start, profileViewModel, appStartViewModel, modifier)
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun AppShell(
    start: StartDestination,
    profileViewModel: ProfileViewModel,
    appStartViewModel: AppStartViewModel,
    modifier: Modifier,
) {
    val navigationState = rememberNavigationState(
        startRoute = start.tab(),
        initialStacks = start.initialStacks(),
    )
    val navigator = remember(navigationState) { Navigator(navigationState) }
    val currentRoute = navigationState.topLevelRoute
    val recipes = navigationState.stack(TopLevelRoute.RECIPES)
    val mealPlan = navigationState.stack(TopLevelRoute.MEAL_PLAN)
    val shoppingLists = navigationState.stack(TopLevelRoute.SHOPPING_LIST)
    val profile = navigationState.stack(TopLevelRoute.PROFILE)
    val profileTwoPane = isProfileTwoPane()
    // The signed-in app's ViewModels, for those shared by every entry in a tab.
    val appViewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current)

    // Remembered for "Where I left off" and "Most recent list".
    val openRecipeId = recipes.openRecipeId()
    val openListId = shoppingLists.openListId()
    LaunchedEffect(currentRoute) { appStartViewModel.onTabChanged(currentRoute.tab()) }
    LaunchedEffect(openRecipeId) { appStartViewModel.onOpenRecipeChanged(openRecipeId) }
    LaunchedEffect(openListId) { appStartViewModel.onOpenListChanged(openListId) }
    // A tapped reminder wins over the start screen.
    LaunchedEffect(navigator) {
        ExternalNavRequests.requests.collect { request ->
            if (request != null) {
                navigator.navigateTo(request.stack())
                ExternalNavRequests.consumed(request)
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { appStartViewModel.onBackgrounded() }
    ProfileBackStackEffect(profile, profileTwoPane)

    val user by profileViewModel.user.collectAsState()
    val baseNavSuiteType =
        NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfoV2())
    // Drilling into a recipe or a list should hide the *bottom bar* on a phone, where the detail
    // screen owns the whole window — but never the rail, which the design keeps alongside it.
    val isRail = baseNavSuiteType in RAIL_TYPES
    val isAtTabRoot = when (currentRoute) {
        TopLevelRoute.RECIPES -> recipes.size <= 1
        TopLevelRoute.SHOPPING_LIST -> shoppingLists.size <= 1
        TopLevelRoute.PROFILE -> profile.isProfileAtRoot(profileTwoPane)
        // Its cart opens over the plan, bar and all.
        TopLevelRoute.MEAL_PLAN -> true
    }
    val effectiveNavSuiteType =
        if (!isAtTabRoot && !isRail) NavigationSuiteType.None else baseNavSuiteType
    NavigationSuiteScaffold(
        modifier = modifier,
        navigationSuiteType = effectiveNavSuiteType,
        navigationItems = {
            TopLevelRoute.entries.forEach { destination ->
                NavigationSuiteItem(
                    icon = {
                        if (destination == TopLevelRoute.PROFILE) {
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
                            if (destination == TopLevelRoute.PROFILE)
                                user?.name ?: destination.label.asString()
                            else
                                destination.label.asString()
                        )
                    },
                    selected = destination == currentRoute,
                    onClick = { navigator.selectTab(destination) },
                )
            }
        }
    ) {
        SharedTransitionLayout {
            val entryProvider: (NavKey) -> NavEntry<NavKey> = entryProvider {
                recipesSection(
                    backStack = recipes,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    onOpenShoppingList = { navigator.navigateTo(shoppingListDetailStack(it)) },
                    onOpenMealPlan = { navigator.navigateTo(mealPlanStack(it)) },
                )
                mealPlanSection(
                    backStack = mealPlan,
                    onOpenRecipe = { navigator.navigateTo(recipeDetailStack(it)) },
                    onOpenShoppingList = { navigator.navigateTo(shoppingListDetailStack(it)) },
                )
                shoppingListsSection(backStack = shoppingLists)
                profileSection(
                    backStack = profile,
                    twoPane = profileTwoPane,
                    viewModelStoreOwner = appViewModelStoreOwner,
                )
            }
            NavDisplay(
                entries = navigationState.toDecoratedEntries(entryProvider),
                onBack = navigator::goBack,
                // Overlay strategies (the sheets) must come before the layouts beneath them.
                sceneStrategies = listOf(
                    BottomSheetSceneStrategy(),
                    rememberSheetOrDialogSceneStrategy(),
                    rememberProfileTwoPaneSceneStrategy(),
                    rememberListDetailSceneStrategy(
                        directive = rememberTwoPaneDirective(
                            extraPaneOpen = currentRoute == TopLevelRoute.RECIPES && recipes.commentsOpen()
                        )
                    ),
                ),
                modifier = Modifier.fillMaxSize(),
            )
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

private fun StartDestination.tab(): TopLevelRoute = when (this) {
    StartDestination.Recipes, is StartDestination.Recipe -> TopLevelRoute.RECIPES
    is StartDestination.MealPlan -> TopLevelRoute.MEAL_PLAN
    StartDestination.ShoppingLists, is StartDestination.ShoppingList -> TopLevelRoute.SHOPPING_LIST
    StartDestination.Profile -> TopLevelRoute.PROFILE
}

/** The start screen as the stacks to open with: a recipe, plan day or list on top of its tab's root. */
internal fun StartDestination.initialStacks(): Map<TopLevelRoute, List<NavKey>> = when (this) {
    is StartDestination.Recipe -> mapOf(TopLevelRoute.RECIPES to recipeDetailStack(recipeId))
    is StartDestination.MealPlan -> mapOf(TopLevelRoute.MEAL_PLAN to mealPlanStack(date))
    is StartDestination.ShoppingList -> mapOf(TopLevelRoute.SHOPPING_LIST to shoppingListDetailStack(listId))
    StartDestination.Recipes, StartDestination.ShoppingLists, StartDestination.Profile -> emptyMap()
}

/** A request from outside the app's UI as the back stack it opens. */
private fun AppNavRequest.stack(): List<NavKey> = when (this) {
    is AppNavRequest.OpenRecipe -> recipeDetailStack(recipeId)
    is AppNavRequest.OpenShoppingList -> shoppingListDetailStack(listId)
    is AppNavRequest.OpenMealPlan -> mealPlanStack(date, openCart)
}

private fun TopLevelRoute.tab(): AppTab = when (this) {
    TopLevelRoute.RECIPES -> AppTab.Recipes
    TopLevelRoute.MEAL_PLAN -> AppTab.MealPlan
    TopLevelRoute.SHOPPING_LIST -> AppTab.ShoppingList
    TopLevelRoute.PROFILE -> AppTab.Profile
}
