package dev.juanrincon.simmerly.recipes.presentation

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
import androidx.compose.runtime.setValue
import dev.juanrincon.simmerly.cookbooks.presentation.AllCookbooksScreen
import dev.juanrincon.simmerly.cookbooks.presentation.CookbookFiltersScreen
import dev.juanrincon.simmerly.cookbooks.presentation.CookbookScreen
import dev.juanrincon.simmerly.cookbooks.presentation.DeletedCookbook
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.juanrincon.simmerly.core.presentation.BackHandler
import dev.juanrincon.simmerly.core.presentation.navigation.AppNavRequest
import dev.juanrincon.simmerly.core.presentation.navigation.BottomSheetSceneStrategy
import dev.juanrincon.simmerly.core.presentation.navigation.PaneWidths
import dev.juanrincon.simmerly.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.simmerly.recipes.imports.domain.ImportDrop
import dev.juanrincon.simmerly.recipes.imports.domain.way
import dev.juanrincon.simmerly.recipes.presentation.imports.ImportSceneStrategy
import dev.juanrincon.simmerly.recipes.presentation.imports.rememberImportSceneStrategy
import dev.juanrincon.simmerly.recipes.presentation.library.rememberRecipeLibraryState
import dev.juanrincon.simmerly.recipes.presentation.library.RecipeLibrary
import dev.juanrincon.simmerly.recipes.presentation.library.LibraryDetailPlaceholder
import dev.juanrincon.simmerly.core.presentation.navigation.recipeLibraryPaneWidth
import dev.juanrincon.simmerly.core.presentation.navigation.isRecipeLibraryWidth
import dev.juanrincon.simmerly.core.presentation.navigation.rememberTwoPaneDirective
import dev.juanrincon.simmerly.recipes.imports.domain.ImportPhase
import dev.juanrincon.simmerly.recipes.imports.domain.ImportWay
import dev.juanrincon.simmerly.recipes.imports.presentation.ImportHubViewModel
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.ImportHubIntent
import dev.juanrincon.simmerly.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.simmerly.recipes.presentation.comments.RecipeCommentsPanel
import dev.juanrincon.simmerly.recipes.presentation.cookmode.CookModeScreen
import dev.juanrincon.simmerly.recipes.presentation.details.RecipeDetailsScreen
import dev.juanrincon.simmerly.recipes.presentation.list.RecipeListScreen
import dev.juanrincon.simmerly.recipes.presentation.navigation.RecipeDestinations
import org.koin.compose.viewmodel.koinViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.juanrincon.simmerly.recipes.presentation.search.RecipeSearchScreen
import dev.juanrincon.simmerly.timeline.presentation.TimelineEditScreen
import dev.juanrincon.simmerly.recipes.presentation.edit.RecipeEditScreen
import dev.juanrincon.simmerly.recipes.presentation.imports.ImportReportScreen
import dev.juanrincon.simmerly.recipes.presentation.imports.RecipeImportScreen
import dev.juanrincon.simmerly.recipes.presentation.imports.RecipeImports
import dev.juanrincon.simmerly.timeline.presentation.TimelineScreen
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
    LaunchedEffect(isAtRoot) { onAtRootChanged(isAtRoot) }
    LaunchedEffect(selectedRecipeId) { onOpenRecipeChanged(selectedRecipeId.ifEmpty { null }) }
    val isEditing = backStack.any { it is RecipeDestinations.Edit }
    LaunchedEffect(isEditing) { onEditingChanged(isEditing) }
    LaunchedEffect(request) {
        when (request) {
            is AppNavRequest.OpenRecipe -> {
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
        ImportReportScreen(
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
                        RecipeLibrary(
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
                            sharedTransitionScope = this@SharedTransitionLayout,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else RecipeListScreen(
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
                    )
                }
                // Phone layouts only: wider windows show cookbooks in the library instead.
                entry<RecipeDestinations.Cookbooks> { key ->
                    AllCookbooksScreen(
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
                    CookbookScreen(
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
                    CookbookFiltersScreen(
                        cookbookId = key.cookbookId,
                        onClose = { backStack.remove(key) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                entry<RecipeDestinations.Search> {
                    RecipeSearchScreen(
                        onRecipeSelected = openRecipe,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                entry<RecipeDestinations.Detail>(
                    metadata = ListDetailSceneStrategy.detailPane()
                ) { key ->
                    RecipeDetailsScreen(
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
                    TimelineScreen(
                        recipeId = key.recipeId,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onEditEvent = { backStack.add(RecipeDestinations.TimelineEdit(key.recipeId, it)) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // Full screen on a phone; on wider windows it sits beside the rail with its own layouts.
                entry<RecipeDestinations.Edit> { key ->
                    RecipeEditScreen(
                        recipeId = key.recipeId,
                        startMatching = key.startMatching,
                        onClose = { backStack.remove(key) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                entry<RecipeDestinations.Import>(metadata = ImportSceneStrategy.import()) { key ->
                    RecipeImportScreen(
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