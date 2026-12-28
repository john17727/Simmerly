package dev.juanrincon.opensimmer.recipes.presentation.library

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import dev.juanrincon.opensimmer.cookbooks.domain.Cookbook
import dev.juanrincon.opensimmer.cookbooks.presentation.CollectCookbookEffects
import dev.juanrincon.opensimmer.cookbooks.presentation.CollectCookbooksEffects
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookMoreMenu
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookSheet
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookSheets
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookViewModel
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbooksViewModel
import dev.juanrincon.opensimmer.cookbooks.presentation.DeletedCookbook
import dev.juanrincon.opensimmer.cookbooks.presentation.DeletedCookbookSnackbar
import dev.juanrincon.opensimmer.cookbooks.presentation.RefreshCookbooksOnResume
import dev.juanrincon.opensimmer.cookbooks.presentation.EmptyCookbook
import dev.juanrincon.opensimmer.cookbooks.presentation.cookbookSummary
import dev.juanrincon.opensimmer.cookbooks.presentation.filterComparison
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookIntent
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbookState
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksIntent
import dev.juanrincon.opensimmer.cookbooks.presentation.orbit.CookbooksState
import dev.juanrincon.opensimmer.cookbooks.presentation.previewCookbook
import dev.juanrincon.opensimmer.cookbooks.presentation.previewRecipePages
import dev.juanrincon.opensimmer.cookbooks.presentation.recipeCount
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.navigation.isTwoPaneWidth
import dev.juanrincon.opensimmer.recipes.domain.model.RecipeSummary
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeFilters
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeQuery
import dev.juanrincon.opensimmer.recipes.domain.query.RecipeSortKey
import dev.juanrincon.opensimmer.recipes.imports.domain.ImportWay
import dev.juanrincon.opensimmer.recipes.imports.presentation.orbit.RecipeImportArgs
import dev.juanrincon.opensimmer.recipes.presentation.imports.DESKTOP_IMPORT
import dev.juanrincon.opensimmer.recipes.presentation.imports.ImportJobCards
import dev.juanrincon.opensimmer.recipes.presentation.imports.ImportMenuButton
import dev.juanrincon.opensimmer.recipes.presentation.imports.RecipeImports
import dev.juanrincon.opensimmer.recipes.presentation.imports.copiedLink
import dev.juanrincon.opensimmer.recipes.presentation.imports.haveCards
import dev.juanrincon.opensimmer.recipes.presentation.list.CollectListEffects
import dev.juanrincon.opensimmer.recipes.presentation.list.ShowOnly
import dev.juanrincon.opensimmer.recipes.presentation.list.ShowOnlyEffect
import dev.juanrincon.opensimmer.recipes.presentation.shared.OnOrganizerClick
import dev.juanrincon.opensimmer.recipes.presentation.list.ImportedSnackbar
import dev.juanrincon.opensimmer.recipes.presentation.list.RecipeList
import dev.juanrincon.opensimmer.recipes.presentation.list.RecipeListViewModel
import dev.juanrincon.opensimmer.recipes.presentation.list.SelectableList
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FilterText
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.FiltersPane
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.ListCount
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.NoMatches
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.OfflineFiltersBanner
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.OrganizerPickerBody
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.SaveCookbookDialog
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.ShortcutsPane
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.WideFilterBar
import dev.juanrincon.opensimmer.recipes.presentation.list.filters.WideFiltersButton
import dev.juanrincon.opensimmer.recipes.presentation.list.isRefreshingExistingItems
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListIntent
import dev.juanrincon.opensimmer.recipes.presentation.list.orbit.RecipeListState
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.common_cancel
import opensimmer.shared.generated.resources.common_clear_all
import opensimmer.shared.generated.resources.filters_of_recipes
import opensimmer.shared.generated.resources.library_count_after_saving
import opensimmer.shared.generated.resources.library_count_after_saving_now
import opensimmer.shared.generated.resources.library_all_recipes
import opensimmer.shared.generated.resources.library_change_filters
import opensimmer.shared.generated.resources.library_clear_filters
import opensimmer.shared.generated.resources.library_counting
import opensimmer.shared.generated.resources.library_editing_filters
import opensimmer.shared.generated.resources.library_filters
import opensimmer.shared.generated.resources.library_from
import opensimmer.shared.generated.resources.library_ingredient_filtering_needs_your_server_try
import opensimmer.shared.generated.resources.library_more_for
import opensimmer.shared.generated.resources.library_of_in_this_cookbook
import opensimmer.shared.generated.resources.library_save_cookbook
import opensimmer.shared.generated.resources.library_saving_changes_for_everyone_in_your
import opensimmer.shared.generated.resources.library_search_recipes
import opensimmer.shared.generated.resources.library_theres_no_link_in_what_you
import opensimmer.shared.generated.resources.library_these_narrow_for_you_only_the

/** The library's dialogs. The desktop detail pane's cover can open them too. */
internal enum class LibraryDialog { Save, Edit, Delete }

/**
 * Holds what the library shows: a list for all recipes and one per cookbook visited. On desktop it
 * also publishes the open cookbook's cover through [library], for the detail pane.
 */
@Composable
fun RecipeLibraryRoute(
    library: RecipeLibraryState,
    selectedRecipeId: String,
    onRecipeSelected: (String) -> Unit,
    onSearchClicked: () -> Unit,
    modifier: Modifier = Modifier,
    /** A cookbook deleted on the phone layout before the window grew: offer its Undo here. */
    deletedCookbook: DeletedCookbook? = null,
    onDeletedCookbookShown: () -> Unit = {},
    imports: RecipeImports? = null,
    /** The results of a list of links, in place of the recipes (foldable). */
    importReport: (@Composable (Modifier) -> Unit)? = null,
    onCloseImportReport: () -> Unit = {},
    /** A category or tag tapped on the open recipe's card (desktop). */
    onOrganizerClick: OnOrganizerClick = { _, _ -> },
    /** A category or tag tapped on a recipe, to filter All recipes by alone. */
    showOnly: ShowOnly? = null,
    onShowOnlyHandled: () -> Unit = {},
    onUndoShowOnly: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    allViewModel: RecipeListViewModel = koinViewModel(),
    cookbooksViewModel: CookbooksViewModel = koinViewModel(),
) {
    val desktop = isTwoPaneWidth()
    val selection = library.selection
    val editing = library.editing
    val cookbooks by cookbooksViewModel.stateFlow.collectAsState()
    val allState by allViewModel.stateFlow.collectAsState()

    // Every cookbook visited gets its own view models, kept for the rest of the tab's life like the
    // phone's per-screen ones. Keys keep them apart: Koin would otherwise hand back the first one.
    val bookViewModel: CookbookViewModel? = selection?.let { id ->
        koinViewModel(key = "library-cookbook-$id") { parametersOf(id) }
    }
    val bookState = bookViewModel?.stateFlow?.collectAsState()?.value
    val cookbook = bookState?.cookbook
    // The recipes beside the library: everything, the open cookbook's, or (while changing a
    // cookbook's filters) what the new filters would hold on their own.
    val listViewModel: RecipeListViewModel = when {
        editing != null -> koinViewModel(key = "library-edit-$editing")
        selection != null -> koinViewModel(key = "library-list-$selection") { parametersOf(selection) }
        else -> allViewModel
    }
    val listState by listViewModel.stateFlow.collectAsState()
    val recipes = listViewModel.recipes.collectAsLazyPagingItems()

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<LibraryDialog?>(null) }
    var deleted by remember { mutableStateOf<DeletedCookbook?>(null) }

    // Change filters starts from the cookbook's own filters, once per edit.
    LaunchedEffect(editing, cookbook?.filters) {
        val filters = cookbook?.filters ?: return@LaunchedEffect
        if (editing != null && !library.editSeeded) {
            listViewModel.onEvent(RecipeListIntent.OnFiltersChanged(filters))
            library.editSeeded = true
        }
    }
    LaunchedEffect(selection, editing, bookState?.loaded, cookbook) {
        if (selection == null || bookState?.loaded != true) return@LaunchedEffect
        when {
            // Deleted here or on another device: back to All recipes.
            cookbook == null -> library.select(null)
            editing != null && (cookbook.isAdvanced || !cookbook.isMine) -> library.stopEditing()
        }
    }

    CollectListEffects(listViewModel, snackbar, onOpenCookbook = library::select, onUndoShowOnly = onUndoShowOnly)
    ShowOnlyEffect(showOnly, allViewModel, cookbooks.shelf, onShowOnlyHandled)
    CollectCookbooksEffects(cookbooksViewModel, snackbar)
    RefreshCookbooksOnResume(cookbooksViewModel)
    if (bookViewModel != null) {
        // Deleted is handled where the delete is confirmed, so the Undo can't be lost if the
        // cookbook disappears (and these effects stop) before the message arrives.
        CollectCookbookEffects(
            viewModel = bookViewModel,
            snackbar = snackbar,
            onDeleted = {},
            onOpenCookbook = library::select,
            onFiltersSaved = library::stopEditing,
        )
    }
    imports?.let { ImportedSnackbar(it, snackbar) }
    DeletedCookbookSnackbar(deleted, snackbar, cookbooksViewModel::onEvent) { deleted = null }
    DeletedCookbookSnackbar(deletedCookbook, snackbar, cookbooksViewModel::onEvent, onDeletedCookbookShown)

    val onBookEvent: (CookbookIntent) -> Unit = { intent ->
        if (intent == CookbookIntent.OnDelete) {
            cookbook?.let { deleted = DeletedCookbook(it.id, it.name) }
            library.select(null)
        }
        bookViewModel?.onEvent(intent)
    }
    val changeFilters: (Cookbook) -> Unit = { book ->
        if (book.isAdvanced) bookViewModel?.onEvent(CookbookIntent.OnEditInMealie) else library.startEditing(book.id)
    }
    val ingredientsOffline: () -> Unit = {
        scope.launch {
            snackbar.showSnackbar(getString(Res.string.library_ingredient_filtering_needs_your_server_try))
        }
    }

    // Desktop: the detail pane shows the cookbook's cover, or Now vs After while changing filters.
    val narrowed = !listState.filters.isEmpty
    val cover = if (desktop && cookbook != null && editing == null) {
        LibraryCover(cookbook, cookbookSummary(cookbook, listState), listState.libraryCount ?: cookbook.total, listState.offline)
    } else null
    val preview = if (desktop && cookbook != null && editing != null) {
        LibraryPreview(
            name = cookbook.name,
            before = cookbookSummary(cookbook, listState),
            beforeCount = cookbook.total,
            after = FilterText.summary(listState.filters, listState).asString(),
            afterCount = if (narrowed) listState.resultCount else listState.libraryCount,
        )
    } else null
    SideEffect {
        library.cover = cover
        library.preview = preview
        library.onCoverAction = { action ->
            when (action) {
                CoverAction.ChangeFilters -> cookbook?.let(changeFilters)
                CoverAction.EditDetails -> dialog = LibraryDialog.Edit
                CoverAction.EditInMealie -> bookViewModel?.onEvent(CookbookIntent.OnEditInMealie)
                CoverAction.CopyLink -> bookViewModel?.onEvent(CookbookIntent.OnCopyPublicLink)
                CoverAction.Copy -> bookViewModel?.onEvent(CookbookIntent.OnCopy)
            }
        }
    }
    DisposableEffect(library) {
        onDispose {
            library.cover = null
            library.preview = null
        }
    }

    // Back steps out of the pane, then the cookbook. While a recipe is open, back closes it first.
    BackHandler(
        enabled = selectedRecipeId.isEmpty() &&
            (cookbooks.isReordering || library.pane != LibraryPane.Library || selection != null),
    ) {
        if (cookbooks.isReordering) cookbooksViewModel.onEvent(CookbooksIntent.OnDoneReorder) else library.back()
    }

    val clipboard = LocalClipboard.current
    val pasteLink: () -> Unit = {
        scope.launch {
            val link = clipboard.copiedLink()
            if (link != null) imports?.onOpen(RecipeImportArgs(ImportWay.Link, link))
            else snackbar.showSnackbar(getString(Res.string.library_theres_no_link_in_what_you))
        }
    }

    RecipeLibraryScreen(
        library = library,
        cookbooks = cookbooks,
        libraryCount = allState.libraryCount,
        bookState = bookState,
        listState = listState,
        recipes = recipes,
        selectedRecipeId = selectedRecipeId,
        onCookbooksEvent = cookbooksViewModel::onEvent,
        onBookEvent = onBookEvent,
        onListEvent = listViewModel::onEvent,
        onRecipeSelected = onRecipeSelected,
        onSearchClicked = onSearchClicked,
        onChangeFilters = changeFilters,
        onIngredientsOffline = ingredientsOffline,
        onPasteLink = pasteLink,
        dialog = dialog,
        onDialogChange = { dialog = it },
        snackbarHostState = snackbar,
        modifier = modifier,
        imports = imports,
        importReport = importReport,
        onCloseImportReport = onCloseImportReport,
        onOrganizerClick = onOrganizerClick,
        sharedTransitionScope = sharedTransitionScope,
    )
}

/**
 * Recipes on foldables and desktop: the library (All recipes and the cookbooks) beside the recipes.
 * The library's pane turns into Filters, a picker or Shortcuts in place, and the recipes beside it
 * change as filters are picked, so nothing needs a Show button.
 *
 * On a foldable this is the whole screen and a recipe opens over it. On desktop it's the list pane
 * of the list-detail scene; with no recipe open, the detail pane shows the cookbook's cover.
 */
@Composable
internal fun RecipeLibraryScreen(
    library: RecipeLibraryState,
    cookbooks: CookbooksState,
    /** How many recipes there are in all, whatever [listState] shows. */
    libraryCount: Int?,
    /** The open cookbook, or null for All recipes. */
    bookState: CookbookState?,
    /** The recipes beside the library: everything, the cookbook's, or what its new filters would hold. */
    listState: RecipeListState,
    recipes: LazyPagingItems<RecipeSummary>,
    selectedRecipeId: String,
    onCookbooksEvent: (CookbooksIntent) -> Unit,
    onBookEvent: (CookbookIntent) -> Unit,
    onListEvent: (RecipeListIntent) -> Unit,
    onRecipeSelected: (String) -> Unit,
    onSearchClicked: () -> Unit,
    onChangeFilters: (Cookbook) -> Unit,
    onIngredientsOffline: () -> Unit,
    onPasteLink: () -> Unit,
    dialog: LibraryDialog?,
    onDialogChange: (LibraryDialog?) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    imports: RecipeImports? = null,
    /** The results of a list of links, in place of the recipes (foldable). */
    importReport: (@Composable (Modifier) -> Unit)? = null,
    onCloseImportReport: () -> Unit = {},
    onOrganizerClick: OnOrganizerClick = { _, _ -> },
    sharedTransitionScope: SharedTransitionScope? = null,
) {
    val desktop = isTwoPaneWidth()
    val selection = library.selection
    val editing = library.editing
    val cookbook = bookState?.cookbook
    val narrowed = !listState.filters.isEmpty

    // Ctrl K (⌘K on a Mac) goes to search, from anywhere in the library.
    val focus = remember { FocusRequester() }
    LaunchedEffect(desktop) {
        // Throws if the library isn't attached yet; then Ctrl K works once something is focused.
        if (desktop) try {
            focus.requestFocus()
        } catch (_: IllegalStateException) {
        }
    }

    val paneColor = if (desktop) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainer
    Box(
        modifier = modifier
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.K && (event.isCtrlPressed || event.isMetaPressed)) {
                    onSearchClicked()
                    true
                } else false
            }
            // Ctrl V imports the copied link. Not a preview: a text field with the focus pastes it instead.
            .onKeyEvent { event ->
                val pastes = DESKTOP_IMPORT && imports != null && event.type == KeyEventType.KeyDown &&
                    event.key == Key.V && (event.isCtrlPressed || event.isMetaPressed)
                if (pastes) onPasteLink()
                pastes
            },
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .then(if (desktop) Modifier else Modifier.padding(start = 8.dp, end = 16.dp, top = 16.dp)),
        ) {
            val paneModifier = if (desktop) {
                Modifier.width(272.dp).fillMaxHeight().background(paneColor)
            } else {
                Modifier.width(288.dp).fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(paneColor)
            }
            Box(paneModifier) {
                when (val pane = library.pane) {
                    LibraryPane.Library -> LibraryList(
                        cookbooks = cookbooks,
                        selection = selection,
                        libraryCount = libraryCount,
                        onSelect = {
                            onCloseImportReport()
                            library.select(it)
                        },
                        onEvent = onCookbooksEvent,
                        onNewCookbook = {
                            onCloseImportReport()
                            library.select(null)
                            library.pane = LibraryPane.Filters
                        },
                    )
                    LibraryPane.Filters -> FiltersPane(
                        title = if (editing != null) stringResource(Res.string.library_change_filters) else stringResource(Res.string.library_filters),
                        state = listState,
                        onEvent = onListEvent,
                        onClose = { library.back() },
                        closeIsBack = false,
                        onOpenPicker = { library.pane = LibraryPane.Picker(it) },
                        onOpenShortcuts = { library.pane = LibraryPane.Shortcuts(fromFilters = true) },
                        onIngredientsOffline = onIngredientsOffline,
                        note = when {
                            cookbook == null -> null
                            editing != null -> stringResource(Res.string.library_saving_changes_for_everyone_in_your, cookbook.name)
                            else -> stringResource(Res.string.library_these_narrow_for_you_only_the, cookbook.name)
                        },
                        footer = if (editing != null) {
                            {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                                    TextButton(onClick = library::stopEditing) { Text(stringResource(Res.string.common_cancel)) }
                                    Button(
                                        onClick = { onBookEvent(CookbookIntent.OnSaveFilters(listState.filters)) },
                                        enabled = library.editSeeded && narrowed && listState.filters != cookbook?.filters &&
                                            bookState?.isSaving != true,
                                    ) { Text(stringResource(Res.string.library_save_cookbook)) }
                                }
                            }
                        } else null,
                        recordUse = editing == null,
                        modifier = Modifier.fillMaxSize(),
                    )
                    is LibraryPane.Picker -> OrganizerPickerBody(
                        group = pane.group,
                        back = true,
                        state = listState,
                        onEvent = onListEvent,
                        onBack = { library.back() },
                        containerColor = paneColor,
                        recordUse = editing == null,
                        modifier = Modifier.fillMaxSize().padding(top = 4.dp),
                    )
                    is LibraryPane.Shortcuts -> ShortcutsPane(
                        state = listState,
                        back = pane.fromFilters,
                        onEvent = onListEvent,
                        onBack = { library.back() },
                        containerColor = paneColor,
                        modifier = Modifier.fillMaxSize().padding(top = 4.dp),
                    )
                }
            }
            if (desktop) VerticalDivider() else Spacer(Modifier.width(16.dp))
            if (importReport != null) importReport(Modifier.weight(1f).fillMaxHeight())
            else Column(Modifier.weight(1f).fillMaxHeight()) {
                LibraryHeader(
                    title = cookbook?.name ?: stringResource(Res.string.library_all_recipes),
                    cookbook = cookbook,
                    editing = editing != null,
                    summary = when {
                        cookbook == null -> null
                        editing != null -> FilterText.summary(listState.filters, listState).asString()
                        else -> cookbookSummary(cookbook, listState)
                    },
                    desktop = desktop,
                    onSearch = onSearchClicked,
                    filtersButton = {
                        WideFiltersButton(
                            count = listState.filters.activeCount,
                            open = library.pane == LibraryPane.Filters,
                            size = if (desktop) 44.dp else 48.dp,
                            onToggle = {
                                library.pane = if (library.pane == LibraryPane.Filters && editing == null) LibraryPane.Library else LibraryPane.Filters
                            },
                        )
                    },
                    importButton = if (imports != null && cookbook == null) {
                        { ImportMenuButton(imports) }
                    } else null,
                    more = if (cookbook != null && editing == null) {
                        {
                            Box {
                                var open by remember { mutableStateOf(false) }
                                IconButton(onClick = { open = true }) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(Res.string.library_more_for, cookbook.name))
                                }
                                CookbookMoreMenu(
                                    expanded = open,
                                    cookbook = cookbook,
                                    offline = listState.offline,
                                    onEdit = { onDialogChange(LibraryDialog.Edit) },
                                    onChangeFilters = { onChangeFilters(cookbook) },
                                    onReorder = {
                                        library.pane = LibraryPane.Library
                                        onCookbooksEvent(CookbooksIntent.OnStartReorder)
                                    },
                                    onCopyLink = { onBookEvent(CookbookIntent.OnCopyPublicLink) },
                                    onCopy = { onBookEvent(CookbookIntent.OnCopy) },
                                    onDelete = { onDialogChange(LibraryDialog.Delete) },
                                    onDismiss = { open = false },
                                )
                            }
                        }
                    } else null,
                )
                if (listState.offline) OfflineFiltersBanner()
                WideFilterBar(
                    state = listState,
                    desktop = desktop,
                    count = listCount(listState, cookbook, editing = editing != null, allRecipes = selection == null, desktop = desktop),
                    showActive = editing == null,
                    onEvent = onListEvent,
                    onEditShortcuts = { library.pane = LibraryPane.Shortcuts(fromFilters = false) },
                    clearLabel = stringResource(if (selection == null) Res.string.common_clear_all else Res.string.library_clear_filters),
                    onSave = if (selection == null) {
                        { onDialogChange(LibraryDialog.Save) }
                    } else null,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                )
                if (imports != null && imports.state.jobs.haveCards) {
                    ImportJobCards(imports, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
                }
                key(selection, editing) {
                    LibraryRecipes(
                        recipes = recipes,
                        state = listState,
                        cookbook = cookbook.takeIf { editing == null },
                        desktop = desktop,
                        selectedRecipeId = selectedRecipeId,
                        onEvent = onListEvent,
                        onRecipeSelected = onRecipeSelected,
                        onRefreshed = { onCookbooksEvent(CookbooksIntent.OnRefresh) },
                        onChangeFilters = { cookbook?.let(onChangeFilters) },
                        onOrganizerClick = onOrganizerClick,
                        sharedTransitionScope = sharedTransitionScope,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }

    when (dialog) {
        null -> Unit
        LibraryDialog.Save -> SaveCookbookDialog(
            state = listState,
            onSave = {
                onListEvent(RecipeListIntent.OnSaveAsCookbook(it))
                onDialogChange(null)
            },
            onDismiss = { onDialogChange(null) },
        )
        LibraryDialog.Edit, LibraryDialog.Delete -> if (cookbook != null) {
            CookbookSheets(
                sheet = if (dialog == LibraryDialog.Edit) CookbookSheet.Edit else CookbookSheet.Delete,
                cookbook = cookbook,
                state = bookState,
                listState = listState,
                onEvent = onBookEvent,
                onChangeFilters = { onChangeFilters(cookbook) },
                onReorder = {},
                onOpenSheet = {},
                onDismiss = { onDialogChange(null) },
                asDialogs = true,
            )
        } else {
            LaunchedEffect(Unit) { onDialogChange(null) }
        }
    }
}

/** The title (and a cookbook's household, description and filter), search, Filters, and the ⋮ menu. */
@Composable
private fun LibraryHeader(
    title: String,
    cookbook: Cookbook?,
    editing: Boolean,
    summary: String?,
    desktop: Boolean,
    onSearch: () -> Unit,
    filtersButton: @Composable () -> Unit,
    importButton: (@Composable () -> Unit)?,
    more: (@Composable () -> Unit)?,
) = BoxWithConstraints {
    // Beside the title there's only room for search and Filters on a fully open foldable.
    val searchBelow = desktop || maxWidth < if (importButton != null) 616.dp else 480.dp
    Column { HeaderRows(title, cookbook, editing, summary, desktop, searchBelow, onSearch, filtersButton, importButton, more) }
}

@Composable
private fun HeaderRows(
    title: String,
    cookbook: Cookbook?,
    editing: Boolean,
    summary: String?,
    desktop: Boolean,
    searchBelow: Boolean,
    onSearch: () -> Unit,
    filtersButton: @Composable () -> Unit,
    importButton: (@Composable () -> Unit)?,
    more: (@Composable () -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            if (cookbook != null && !cookbook.isMine) {
                Tag(stringResource(Res.string.library_from, cookbook.householdName), Icons.Rounded.Home, colors.tertiaryContainer, colors.onTertiaryContainer)
            }
            if (editing) Tag(stringResource(Res.string.library_editing_filters), Icons.Rounded.Edit, colors.primaryContainer, colors.onPrimaryContainer)
            Text(
                title,
                style = if (desktop) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (cookbook != null && cookbook.description.isNotBlank()) {
                Text(cookbook.description, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            summary?.let {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.FilterAlt, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        if (!searchBelow) {
            SearchPill(onSearch, showShortcut = false, modifier = Modifier.width(232.dp).padding(start = 12.dp))
            Box(Modifier.padding(start = 8.dp)) { filtersButton() }
        }
        importButton?.let { Box(Modifier.padding(horizontal = 8.dp)) { it() } }
        more?.invoke()
    }
    if (searchBelow) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            SearchPill(onSearch, showShortcut = desktop, modifier = Modifier.weight(1f))
            filtersButton()
        }
    }
}

@Composable
private fun Tag(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, container: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(container)
            .padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = content)
    }
}

/** Opens search. On desktop it shows its keyboard shortcut. */
@Composable
private fun SearchPill(onClick: () -> Unit, showShortcut: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = CircleShape, color = colors.surfaceContainerHigh, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.heightIn(min = if (showShortcut) 44.dp else 48.dp).padding(horizontal = 16.dp),
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Text(stringResource(Res.string.library_search_recipes), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
            if (showShortcut) {
                Text(
                    "Ctrl K",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(colors.surfaceContainerHighest)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }
    }
}

/**
 * How many recipes there are, and while changing a cookbook's filters how many there would be.
 * Null when there's nothing to say yet, or on a foldable showing every recipe.
 */
@Composable
private fun listCount(
    state: RecipeListState,
    cookbook: Cookbook?,
    editing: Boolean,
    allRecipes: Boolean,
    desktop: Boolean,
): ListCount? {
    val narrowed = !state.filters.isEmpty
    val count = if (narrowed) state.resultCount else state.libraryCount ?: cookbook?.total
    if (!narrowed && !editing) return when {
        allRecipes && !desktop -> null
        else -> count?.let { recipeCount(it) }?.let { ListCount(it, lead = it) }
    }
    if (count == null) return ListCount(stringResource(Res.string.library_counting), lead = "")
    val lead = count.toString()
    if (editing) {
        val now = cookbook?.total
        val text = when {
            // The desktop detail pane names the cookbook and compares it with now.
            !desktop -> filterComparison(count, cookbook?.name.orEmpty(), now)
            now == null || now == count -> stringResource(Res.string.library_count_after_saving, recipeCount(count))
            else -> stringResource(Res.string.library_count_after_saving_now, recipeCount(count), now.toString())
        }
        return ListCount(text, lead)
    }
    val base = state.libraryCount ?: cookbook?.total
    val text = when {
        base == null -> recipeCount(count)
        allRecipes -> stringResource(Res.string.filters_of_recipes, lead, base.toString())
        else -> stringResource(Res.string.library_of_in_this_cookbook, lead, recipeCount(base))
    }
    return ListCount(text, lead)
}

/** A list with the open recipe expanded on desktop, a grid on a foldable; or why it's empty. */
@Composable
private fun LibraryRecipes(
    recipes: LazyPagingItems<RecipeSummary>,
    state: RecipeListState,
    cookbook: Cookbook?,
    desktop: Boolean,
    selectedRecipeId: String,
    onEvent: (RecipeListIntent) -> Unit,
    onRecipeSelected: (String) -> Unit,
    onRefreshed: () -> Unit,
    onChangeFilters: () -> Unit,
    onOrganizerClick: OnOrganizerClick,
    sharedTransitionScope: SharedTransitionScope?,
    modifier: Modifier = Modifier,
) {
    val narrowed = !state.filters.isEmpty
    val settled = recipes.itemCount == 0 && recipes.loadState.refresh !is LoadState.Loading
    val base = cookbook?.let { state.libraryCount ?: it.total }
    when {
        cookbook != null && !narrowed && base == 0 && settled -> Box(modifier.verticalScroll(rememberScrollState())) {
            EmptyCookbook(
                base = 0,
                narrowed = false,
                canChangeFilters = cookbook.isMine && !cookbook.isAdvanced && !state.offline,
                onChangeFilters = onChangeFilters,
                onClear = {},
            )
        }
        desktop && narrowed && state.resultCount == 0 && settled -> Box(modifier.verticalScroll(rememberScrollState())) {
            NoMatches(state, onEvent)
        }
        desktop -> SelectableList(
            lazyPagingItems = recipes,
            onFavoriteToggled = { id, favorite -> onEvent(RecipeListIntent.OnFavoriteToggled(id, favorite)) },
            onRatingChanged = { id, rating -> onEvent(RecipeListIntent.OnRatingChanged(id, rating)) },
            selected = selectedRecipeId,
            onRecipeSelected = onRecipeSelected,
            onOrganizerClick = onOrganizerClick,
            state = rememberLazyListState(),
            onRefreshed = onRefreshed,
            // The library shows its own messages.
            snackbarHostState = remember { SnackbarHostState() },
            underStatusBar = false,
            modifier = modifier,
        )
        else -> PullToRefreshBox(
            isRefreshing = recipes.isRefreshingExistingItems,
            onRefresh = {
                if (state.query.sort.key == RecipeSortKey.Random) onEvent(RecipeListIntent.OnRefresh) else recipes.refresh()
                onRefreshed()
            },
            modifier = modifier,
        ) {
            RecipeList(
                lazyPagingItems = recipes,
                state = state,
                shelf = null,
                onEvent = onEvent,
                onRecipeSelected = onRecipeSelected,
                lazyGridState = rememberLazyGridState(),
                sharedTransitionScope = sharedTransitionScope,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Preview(widthDp = 900, heightDp = 800)
@Composable
private fun RecipeLibraryPreview() = LibraryPreview(RecipeLibraryState())

@Preview(widthDp = 900, heightDp = 800)
@Composable
private fun RecipeLibraryCookbookPreview() = LibraryPreview(RecipeLibraryState(selection = "1"))

@Preview(widthDp = 900, heightDp = 800)
@Composable
private fun RecipeLibraryChangeFiltersPreview() =
    LibraryPreview(RecipeLibraryState(selection = "1", pane = LibraryPane.Filters, editing = "1"))

@Composable
private fun LibraryPreview(library: RecipeLibraryState) = OpenSimmerTheme {
    val cookbooks = listOf(previewCookbook(), previewCookbook(id = "2", name = "Sunday baking"))
    RecipeLibraryScreen(
        library = library,
        cookbooks = CookbooksState(mine = cookbooks, loaded = true),
        libraryCount = 42,
        bookState = cookbooks.firstOrNull { it.id == library.selection }?.let { CookbookState(cookbook = it, loaded = true) },
        listState = RecipeListState(
            query = RecipeQuery(filters = RecipeFilters(favoritesOnly = library.editing != null)),
            resultCount = 2,
            libraryCount = 42.takeIf { library.selection == null },
        ),
        recipes = previewRecipePages("Miso Salmon", "Shakshuka"),
        selectedRecipeId = "",
        onCookbooksEvent = {}, onBookEvent = {}, onListEvent = {}, onRecipeSelected = {}, onSearchClicked = {},
        onChangeFilters = {}, onIngredientsOffline = {}, onPasteLink = {},
        dialog = null, onDialogChange = {},
        snackbarHostState = remember { SnackbarHostState() },
    )
}
