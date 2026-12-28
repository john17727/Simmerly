package dev.juanrincon.opensimmer.recipes.presentation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import dev.juanrincon.opensimmer.cookbooks.presentation.AllCookbooksRoute
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookFiltersRoute
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookRoute
import dev.juanrincon.opensimmer.cookbooks.presentation.DeletedCookbook
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.navigation.AppNavRequest
import dev.juanrincon.opensimmer.core.presentation.navigation.BottomSheetSceneStrategy
import dev.juanrincon.opensimmer.core.presentation.navigation.PaneWidths
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportDrop
import dev.juanrincon.opensimmer.recipes.imports.domain.way
import dev.juanrincon.opensimmer.recipes.presentation.imports.ImportSceneStrategy
import dev.juanrincon.opensimmer.recipes.presentation.imports.rememberImportSceneStrategy
import dev.juanrincon.opensimmer.recipes.presentation.library.rememberRecipeLibraryState
import dev.juanrincon.opensimmer.recipes.presentation.library.RecipeLibraryRoute
import dev.juanrincon.opensimmer.recipes.presentation.library.LibraryDetailPlaceholder
import dev.juanrincon.opensimmer.core.presentation.navigation.recipeLibraryPaneWidth
import dev.juanrincon.opensimmer.core.presentation.navigation.isRecipeLibraryWidth
import dev.juanrincon.opensimmer.core.presentation.navigation.rememberTwoPaneDirective
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportPhase
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.presentation.ImportHubViewModel
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.ImportHubIntent
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.opensimmer.recipes.presentation.comments.RecipeCommentsPanel
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookModeRoute
import dev.juanrincon.opensimmer.recipes.presentation.details.RecipeDetailsRoute
import dev.juanrincon.opensimmer.recipes.presentation.list.RecipeListRoute
import dev.juanrincon.opensimmer.recipes.presentation.list.ShowOnly
import dev.juanrincon.opensimmer.recipes.presentation.navigation.RecipeDestinations
import dev.juanrincon.opensimmer.recipes.presentation.navigation.RecipeTrailStop
import dev.juanrincon.opensimmer.recipes.presentation.shared.OnOrganizerClick
import org.koin.compose.viewmodel.koinViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.juanrincon.opensimmer.recipes.presentation.search.RecipeSearchRoute
import dev.juanrincon.opensimmer.timeline.presentation.TimelineEditRoute
import dev.juanrincon.opensimmer.recipes.presentation.edit.RecipeEditRoute
import dev.juanrincon.opensimmer.recipes.presentation.imports.ImportReportRoute
import dev.juanrincon.opensimmer.recipes.presentation.imports.RecipeImportRoute
import dev.juanrincon.opensimmer.recipes.presentation.imports.RecipeImports
import dev.juanrincon.opensimmer.timeline.presentation.TimelineRoute
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3AdaptiveApi::class, ExperimentalMaterial3Api::class, ExperimentalSerializationApi::class)
@Composable
fun RecipesContent(
    modifier: Modifier = Modifier,
    onAtRootChanged: (Boolean) -> Unit = {},
    /** The recipe open in the detail pane, or null; remembered for "Where I left off". */
    onOpenRecipeChanged: (String?) -> Unit = {},
    onNavigate: (AppNavRequest) -> Unit = {},
    /** While a recipe is being edited, which takes dropped pictures itself. */
    onEditingChanged: (Boolean) -> Unit = {},
    /** A recipe to open on top of the list, e.g. from a meal plan card, or an import to start. */
    request: AppNavRequest? = null,
    onRequestHandled: () -> Unit = {},
    importHubViewModel: ImportHubViewModel = koinViewModel(),
) {
    val backStack = rememberNavBackStack(
        configuration = SavedStateConfiguration {
            serializersModule = SerializersModule {
                polymorphic(NavKey::class) {
                    subclassesOfSealed<RecipeDestinations>()
                }
            }
        },
        RecipeDestinations.List
    )

    val commentsOpen = backStack.any { it is RecipeDestinations.Comments }
    val isAtRoot by remember { derivedStateOf { backStack.size <= 1 } }
    // The open recipe is whatever Detail destination is on the back stack. Deriving it here, rather
    // than keeping a copy in the list's ViewModel, keeps it in step with the detail pane: the back
    // stack is saved across tab switches, but the ViewModel is cleared with the list entry.
    val selectedRecipeId = backStack.filterIsInstance<RecipeDestinations.Detail>()
        .lastOrNull()?.recipeId.orEmpty()
    // A cookbook deleted from its screen waits here for the next screen's Undo snackbar.
    var deletedCookbook by remember { mutableStateOf<DeletedCookbook?>(null) }
    // New cookbook (from All cookbooks) opens the Filters sheet back on the list.
    var openFiltersOnList by remember { mutableStateOf(false) }
    val openCookbook: (String) -> Unit = { id ->
        backStack.removeAll { it is RecipeDestinations.Cookbook || it is RecipeDestinations.CookbookFilters }
        backStack.add(RecipeDestinations.Cookbook(id))
    }
    val showRecipe: (RecipeDestinations.Detail) -> Unit = { detail ->
        backStack.removeAll { it is RecipeDestinations.Detail || it is RecipeDestinations.Comments }
        backStack.add(detail)
    }
    val openRecipe: (String) -> Unit = { showRecipe(RecipeDestinations.Detail(it)) }
    val importHub by importHubViewModel.stateFlow.collectAsState()
    // Links kept while offline go out as soon as the app is looked at again.
    LifecycleResumeEffect(importHubViewModel) {
        importHubViewModel.onEvent(ImportHubIntent.Resumed)
        onPauseOrDispose { }
    }
    // Results stay on the list until they've been looked at, however their screen is left.
    val openReportId = backStack.filterIsInstance<RecipeDestinations.ImportReport>().lastOrNull()?.reportId
    var seenReportId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(openReportId) {
        val seen = seenReportId
        if (seen != null && seen != openReportId) {
            importHub.jobs.firstOrNull { (it.phase as? ImportPhase.Finished)?.report?.id == seen }
                ?.let { importHubViewModel.onEvent(ImportHubIntent.Dismissed(it.id)) }
        }
        seenReportId = openReportId
    }
    // What was dropped, for the form being opened. Files are too big for the back stack.
    var drop by remember { mutableStateOf<ImportDrop?>(null) }
    val importOpen = backStack.any { it is RecipeDestinations.Import }
    LaunchedEffect(importOpen) { if (!importOpen) drop = null }
    val closeReport: () -> Unit = { backStack.removeAll { it is RecipeDestinations.ImportReport } }
    val imports = RecipeImports(
        state = importHub,
        onEvent = importHubViewModel::onEvent,
        onOpen = { backStack.add(RecipeDestinations.Import(it.way, it.url, it.jobId)) },
        onOpenReport = { backStack.add(RecipeDestinations.ImportReport(it)) },
        onOpenImported = { showRecipe(RecipeDestinations.Detail(it, justImported = true)) },
        onSetUpAi = { onNavigate(AppNavRequest.OpenGroupSettings) },
    )
    // Foldable and desktop: the library replaces the shelf, All cookbooks and the cookbook screens.
    val library = rememberRecipeLibraryState()
    val libraryWidth = isRecipeLibraryWidth()
    // Crossing the width carries an open cookbook between the two designs.
    LaunchedEffect(libraryWidth) {
        if (libraryWidth) {
            val book = backStack.filterIsInstance<RecipeDestinations.Cookbook>().lastOrNull()
            val filters = backStack.filterIsInstance<RecipeDestinations.CookbookFilters>().lastOrNull()
            backStack.removeAll {
                it is RecipeDestinations.Cookbook || it is RecipeDestinations.Cookbooks || it is RecipeDestinations.CookbookFilters
            }
            when {
                filters != null -> library.startEditing(filters.cookbookId)
                book != null -> library.select(book.cookbookId)
            }
        } else {
            val selection = library.selection
            if (selection != null) {
                // Under any open recipe, so back still goes recipe → cookbook → list.
                backStack.add(1, RecipeDestinations.Cookbook(selection))
                if (library.editing != null) backStack.add(2, RecipeDestinations.CookbookFilters(selection))
            }
            library.select(null)
        }
    }
    // Tapping a category or tag on a recipe shows the list with only that filter on. The list is the
    // bottom of the back stack, so what was above it is put aside here for Back to return to.
    var trail by rememberSerializable { mutableStateOf(emptyList<RecipeTrailStop>()) }
    var showOnly by remember { mutableStateOf<ShowOnly?>(null) }
    // What the message's Undo is about: Back may have taken it off the trail already.
    var lastStop by remember { mutableStateOf<RecipeTrailStop?>(null) }
    val onOrganizerClick: OnOrganizerClick = { group, organizer ->
        val destinations = backStack.filterIsInstance<RecipeDestinations>()
        val cookbookId = library.selection
            ?: destinations.filterIsInstance<RecipeDestinations.Cookbook>().lastOrNull()?.cookbookId
        val stop = RecipeTrailStop(destinations, cookbookId)
        trail = trail + stop
        lastStop = stop
        library.select(null)
        backStack.removeAll { it !is RecipeDestinations.List }
        showOnly = ShowOnly(group, organizer, cookbookId)
    }
    val undoShowOnly: () -> Unit = {
        val cookbookId = lastStop?.cookbookId
        if (trail.isNotEmpty() && trail.last() === lastStop) trail = trail.dropLast(1)
        lastStop = null
        if (cookbookId != null) {
            if (libraryWidth) library.select(cookbookId) else openCookbook(cookbookId)
        }
    }
    // Before NavDisplay, so the library's own Back (its pane, then its cookbook) comes first.
    BackHandler(enabled = isAtRoot && trail.isNotEmpty()) {
        val stop = trail.last()
        trail = trail.dropLast(1)
        backStack.addAll(
            stop.backStack.filterNot {
                // The window may have grown since: the library shows cookbooks itself.
                it is RecipeDestinations.List || libraryWidth &&
                    (it is RecipeDestinations.Cookbook || it is RecipeDestinations.Cookbooks || it is RecipeDestinations.CookbookFilters)
            }
        )
    }
    LaunchedEffect(isAtRoot) { onAtRootChanged(isAtRoot) }
    LaunchedEffect(selectedRecipeId) { onOpenRecipeChanged(selectedRecipeId.ifEmpty { null }) }
    val isEditing = backStack.any { it is RecipeDestinations.Edit }
    LaunchedEffect(isEditing) { onEditingChanged(isEditing) }
    LaunchedEffect(request) {
        when (request) {
            is AppNavRequest.OpenRecipe -> {
                trail = emptyList()
                backStack.removeAll { it !is RecipeDestinations.List }
                backStack.add(RecipeDestinations.Detail(request.recipeId, request.justImported))
            }
            is AppNavRequest.StartImport -> {
                backStack.removeAll { it is RecipeDestinations.Import }
                drop = request.drop
                backStack.add(RecipeDestinations.Import(request.drop.way))
            }
            is AppNavRequest.OpenImport -> {
                backStack.removeAll { it is RecipeDestinations.Import }
                backStack.add(RecipeDestinations.Import(ImportWay.Link, jobId = request.jobId))
            }
            else -> return@LaunchedEffect
        }
        onRequestHandled()
    }

    // The results outlive their own entry, which a foldable doesn't use: folding keeps what was retried.
    val tabViewModels = checkNotNull(LocalViewModelStoreOwner.current)
    val importReport = @Composable { reportId: String, reportModifier: Modifier ->
        ImportReportRoute(
            viewModel = koinViewModel(key = "import-report-$reportId", viewModelStoreOwner = tabViewModels) { parametersOf(reportId) },
            onNavigateBack = closeReport,
            onOpenRecipe = openRecipe,
            onOpenPage = { backStack.add(RecipeDestinations.Import(ImportWay.Link, it, openPage = true)) },
            modifier = reportModifier,
        )
    }
    // On a foldable the results take the place of the recipes, with the library still beside them.
    val reportInLibrary = libraryWidth && !isTwoPaneWidth()
    val shownBackStack = if (reportInLibrary) backStack.filterNot { it is RecipeDestinations.ImportReport } else backStack

    val libraryPaneWidth = recipeLibraryPaneWidth()
    SharedTransitionLayout {
        NavDisplay(
            backStack = shownBackStack,
            onBack = { backStack.removeLastOrNull() },
            // BottomSheetSceneStrategy is an overlay strategy and must run before any non-overlay
            // one (ListDetailSceneStrategy here) — see its KDoc.
            sceneStrategies = listOf(BottomSheetSceneStrategy(), rememberImportSceneStrategy(), rememberListDetailSceneStrategy(directive = rememberTwoPaneDirective(extraPaneOpen = commentsOpen))),
            modifier = modifier.fillMaxSize(),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator()
            ),
            entryProvider = entryProvider {
                entry<RecipeDestinations.List>(
                    metadata = ListDetailSceneStrategy.listPane(
                        detailPlaceholder = {
                            LibraryDetailPlaceholder(library, Modifier.fillMaxSize())
                        }
                    ) + ListDetailSceneStrategy.preferredPaneSize(width = libraryPaneWidth)
                ) {
                    if (libraryWidth) {
                        RecipeLibraryRoute(
                            library = library,
                            selectedRecipeId = selectedRecipeId,
                            onRecipeSelected = openRecipe,
                            onSearchClicked = { backStack.add(RecipeDestinations.Search) },
                            deletedCookbook = deletedCookbook,
                            onDeletedCookbookShown = { deletedCookbook = null },
                            imports = imports,
                            importReport = if (reportInLibrary && openReportId != null) {
                                { reportModifier ->
                                    BackHandler(onBack = closeReport)
                                    importReport(openReportId, reportModifier)
                                }
                            } else null,
                            onCloseImportReport = closeReport,
                            onOrganizerClick = onOrganizerClick,
                            showOnly = showOnly,
                            onShowOnlyHandled = { showOnly = null },
                            onUndoShowOnly = undoShowOnly,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else RecipeListRoute(
                        selectedRecipeId = selectedRecipeId,
                        modifier = Modifier.fillMaxSize(),
                        sharedTransitionScope = this@SharedTransitionLayout,
                        onSearchClicked = { backStack.add(RecipeDestinations.Search) },
                        onRecipeSelected = openRecipe,
                        onOpenCookbook = openCookbook,
                        onSeeAllCookbooks = { backStack.add(RecipeDestinations.Cookbooks()) },
                        deletedCookbook = deletedCookbook,
                        onDeletedCookbookShown = { deletedCookbook = null },
                        openFilters = openFiltersOnList,
                        onOpenFiltersHandled = { openFiltersOnList = false },
                        imports = imports,
                        showOnly = showOnly,
                        onShowOnlyHandled = { showOnly = null },
                        onUndoShowOnly = undoShowOnly,
                    )
                }
                // Phone layouts only: wider windows show cookbooks in the library instead.
                entry<RecipeDestinations.Cookbooks> { key ->
                    AllCookbooksRoute(
                        startReordering = key.reorder,
                        onOpenCookbook = openCookbook,
                        onNewCookbook = {
                            backStack.removeAll { it !is RecipeDestinations.List }
                            openFiltersOnList = true
                        },
                        onNavigateBack = { backStack.remove(key) },
                        deleted = deletedCookbook,
                        onDeletedShown = { deletedCookbook = null },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                entry<RecipeDestinations.Cookbook> { key ->
                    CookbookRoute(
                        cookbookId = key.cookbookId,
                        // Removes this entry only: a deleted cookbook is closed both by onDeleted
                        // and by the screen noticing it's gone, and a second plain pop would take
                        // the list with it and leave the back stack empty.
                        onNavigateBack = { backStack.remove(key) },
                        onRecipeSelected = openRecipe,
                        onChangeFilters = { backStack.add(RecipeDestinations.CookbookFilters(it)) },
                        onReorder = {
                            backStack.removeAll { it is RecipeDestinations.Cookbook || it is RecipeDestinations.Cookbooks }
                            backStack.add(RecipeDestinations.Cookbooks(reorder = true))
                        },
                        onDeleted = { deleted ->
                            deletedCookbook = deleted
                            backStack.removeAll { it is RecipeDestinations.Cookbook && it.cookbookId == deleted.id }
                        },
                        onOpenCookbook = openCookbook,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                entry<RecipeDestinations.CookbookFilters> { key ->
                    CookbookFiltersRoute(
                        cookbookId = key.cookbookId,
                        onClose = { backStack.remove(key) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                entry<RecipeDestinations.Search> {
                    RecipeSearchRoute(
                        onRecipeSelected = openRecipe,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                entry<RecipeDestinations.Detail>(
                    metadata = ListDetailSceneStrategy.detailPane()
                ) { key ->
                    RecipeDetailsRoute(
                        recipeId = key.recipeId,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        commentsOpen = commentsOpen,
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
                        onEditRecipe = { backStack.add(RecipeDestinations.Edit(it)) },
                        onOrganizerClick = onOrganizerClick,
                        justImported = key.justImported,
                        justDuplicated = key.justDuplicated,
                        onOpenCopy = { showRecipe(RecipeDestinations.Detail(it, justDuplicated = true)) },
                        onMatchIngredients = { backStack.add(RecipeDestinations.Edit(it, startMatching = true)) },
                        onNavigateToShoppingList = { onNavigate(AppNavRequest.OpenShoppingList(it)) },
                        onOpenMealPlan = { onNavigate(AppNavRequest.OpenMealPlan(it)) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // Full screen at every width: it replaces the recipe rather than sitting beside it.
                entry<RecipeDestinations.Timeline> { key ->
                    TimelineRoute(
                        recipeId = key.recipeId,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onEditEvent = { backStack.add(RecipeDestinations.TimelineEdit(key.recipeId, it)) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // Full screen on a phone; on wider windows it sits beside the rail with its own layouts.
                entry<RecipeDestinations.Edit> { key ->
                    RecipeEditRoute(
                        recipeId = key.recipeId,
                        startMatching = key.startMatching,
                        onClose = { backStack.remove(key) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                entry<RecipeDestinations.Import>(metadata = ImportSceneStrategy.import()) { key ->
                    RecipeImportRoute(
                        args = RecipeImportArgs(key.way, key.url, key.jobId, drop),
                        openPage = key.openPage,
                        onClose = { backStack.remove(key) },
                        onImported = { recipeId ->
                            backStack.remove(key)
                            showRecipe(RecipeDestinations.Detail(recipeId, justImported = true))
                        },
                        onOpenRecipe = { recipeId ->
                            backStack.remove(key)
                            openRecipe(recipeId)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                entry<RecipeDestinations.ImportReport>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
                    importReport(key.reportId, Modifier.fillMaxSize())
                }
                entry<RecipeDestinations.TimelineEdit> { key ->
                    TimelineEditRoute(
                        recipeId = key.recipeId,
                        eventId = key.eventId,
                        onClose = { backStack.removeLastOrNull() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                entry<RecipeDestinations.CookMode>(
                    metadata = BottomSheetSceneStrategy.bottomSheet()
                ) { key ->
                    CookModeRoute(
                        recipeId = key.recipeId,
                        onExit = { backStack.removeLastOrNull() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // The extra pane: beside the detail pane where the window has room (400dp, as in
                // the desktop design), a full-screen replacement elsewhere. Same sheet either way.
                entry<RecipeDestinations.Comments>(
                    metadata = ListDetailSceneStrategy.extraPane() +
                        ListDetailSceneStrategy.preferredPaneSize(width = PaneWidths.Comments)
                ) { key ->
                    RecipeCommentsPanel(
                        recipeId = key.recipeId,
                        onClose = { backStack.removeLastOrNull() },
                        // The activity resizes for the keyboard rather than panning, so the
                        // composer has to lift itself above it.
                        modifier = Modifier.fillMaxSize().imePadding()
                    )
                }
            }
        )
    } // SharedTransitionLayout

}