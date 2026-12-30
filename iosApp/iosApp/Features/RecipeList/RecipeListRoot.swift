import SwiftUI
import Shared

/// Bridges `RecipeListViewModel` into SwiftUI, mirroring RecipeListScreen.kt: the query's recipes
/// (through `RecipePages`), filters, sort and shortcuts, and the messages they post.
@MainActor
@Observable
final class RecipeListModel {
    let vm: RecipeListViewModel
    /// Nil when only the filters and counts are wanted (Change filters), so no list is loaded.
    private let pages: RecipePages?
    private(set) var state: RecipeListState
    private(set) var recipes: [RecipeSummary]
    private(set) var status: PageStatus
    var sheet: FilterSheetRoute?
    var snackbar: SnackbarMessage?
    /// "Open" on a saved cookbook's message.
    var openCookbookRequest: String?
    /// Undo on a tapped category or tag's message: the filters are back already, and the layout
    /// returns to where the tap left. Cleared once it has.
    var undoShowOnlyRequest = false
    private var hasShownOnly = false

    /// `cookbookId` scopes the list to one cookbook; `showsRecipes` false loads no recipes.
    init(cookbookId: String? = nil, showsRecipes: Bool = true) {
        vm = cookbookId.map { OpenSimmerViewModels.shared.cookbookRecipeList(cookbookId: $0) }
            ?? OpenSimmerViewModels.shared.recipeList()
        pages = showsRecipes ? RecipePages(viewModel: vm) : nil
        state = vm.stateFlow.value
        recipes = pages?.items.value ?? []
        status = pages?.status.value ?? PageStatus(isRefreshing: false, isAppending: false, endReached: true)
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        let onItems: ([RecipeSummary]) -> Void = { [weak self] in self?.recipes = $0 }
        let onStatus: (PageStatus) -> Void = { [weak self] in self?.status = $0 }
        // Like `observe(state:sideEffects:)`: the extra flows in tasks of their own on the main
        // actor, cancelled with this one.
        let items = Task { [pages] in if let pages { await observeFlow(pages.items, onEach: onItems) } }
        let pageStatus = Task { [pages] in if let pages { await observeFlow(pages.status, onEach: onStatus) } }
        await withTaskCancellationHandler {
            await observe(
                state: vm.stateFlow,
                onState: { [weak self] in self?.state = $0 },
                sideEffects: vm.sideEffectFlow,
                onSideEffect: { [weak self] in self?.handle($0) }
            )
        } onCancel: {
            items.cancel()
            pageStatus.cancel()
        }
        items.cancel()
        pageStatus.cancel()
    }

    func send(_ intent: RecipeListIntent) {
        vm.onEvent(event: intent)
    }

    /// Makes a tapped category or tag the only filter.
    func show(only target: ShowOnly) {
        send(RecipeListIntent.OnShowOnly(
            group: target.group,
            organizer: Organizer(id: target.id, name: target.name),
            leftCookbook: target.leftCookbook
        ))
    }

    /// For a list opened with `target`: not again on coming back to it, when more may be filtered.
    func showOnce(only target: ShowOnly) {
        guard !hasShownOnly else { return }
        hasShownOnly = true
        show(only: target)
    }

    func loadAround(_ index: Int) {
        pages?.loadAround(index: Int32(index))
    }

    /// Pull to refresh asks the server again; under "Surprise me" it deals a new order instead.
    func refresh() async {
        if state.query.sort.key == .Random {
            send(RecipeListIntent.OnRefresh.shared)
            return
        }
        // Cached recipes stay on screen; a failed refresh just says so, like Android's snackbar.
        guard let pages else { return }
        // In a task of its own: SwiftUI cancels the pull-to-refresh task when the list redraws, which
        // the refresh itself causes, and a refresh that's still going would count as failed.
        let succeeded = await Task { (try? await pages.refresh()) ?? false }.value
        if !succeeded { snackbar = SnackbarMessage(text: String(localized: "Couldn't refresh recipes")) }
    }

    func ingredientsOffline() {
        snackbar = SnackbarMessage(text: String(localized: "Ingredient filtering needs your server. Try again when you’re back online."))
    }

    private func handle(_ effect: RecipeListSideEffect) {
        switch effect.sealedType() {
        case .cookbookSaved(let box):
            let saved = box.value
            snackbar = SnackbarMessage(
                text: String(localized: "“\(saved.name)” is in Cookbooks."),
                actionLabel: String(localized: "Open"),
                action: { [weak self] in self?.openCookbookRequest = saved.cookbookId }
            )
        case .cookbookSaveFailed:
            snackbar = SnackbarMessage(text: String(localized: "Couldn’t save the cookbook. Check your connection and try again."))
        case .showingOnly(let box):
            let showing = box.value
            let previous = showing.previous
            snackbar = SnackbarMessage(
                text: FilterText.shared.showingOnly(
                    group: showing.group, name: showing.organizer.name, leftCookbook: showing.leftCookbook
                ).localized,
                actionLabel: String(localized: "Undo"),
                action: { [weak self] in
                    self?.send(RecipeListIntent.OnFiltersChanged(filters: previous, fromSheet: false))
                    self?.undoShowOnlyRequest = true
                }
            )
        case .shuffled:
            snackbar = SnackbarMessage(text: String(localized: "Shuffled. Pull down on the list to shuffle again."))
        case .shortcutPinned:
            AppHaptics.confirm()
            snackbar = SnackbarMessage(text: String(localized: "Pinned. It stays in your row."))
        case .shortcutLearned(let box):
            let learned = box.value
            let name = FilterText.shared.shortcut(shortcut: learned.shortcut).localized
            let key = learned.shortcut.key
            snackbar = SnackbarMessage(
                text: String(localized: "“\(name)” is now a shortcut. You’ve picked it on \(learned.days) different days lately."),
                actionLabel: String(localized: "Undo"),
                action: { [weak self] in self?.send(RecipeListIntent.OnShortcutRemoved(key: key, fromMenu: false)) }
            )
        case .shortcutRemoved(let box):
            let removed = box.value
            snackbar = SnackbarMessage(
                text: String(localized: "Removed from shortcuts."),
                actionLabel: String(localized: "Undo"),
                action: { [weak self] in
                    self?.send(RecipeListIntent.OnShortcutRestored(index: removed.index, shortcut: removed.shortcut))
                }
            )
        }
    }
}

struct RecipeListRoot: View {
    @State private var model = RecipeListModel()
    var selectedRecipeId: String? = nil
    /// The shelf's cookbooks; nil leaves the shelf out.
    var cookbooks: CookbooksModel? = nil
    /// The imports under way, shown above the recipes.
    var imports: ImportHubModel? = nil
    /// Set to open the Filters sheet (New cookbook on All cookbooks); cleared once it's open.
    var openFilters: Binding<Bool> = .constant(false)
    /// Opens the list with only this filter on, and `onUndoShowOnly` leaves it again.
    var showOnly: ShowOnly? = nil
    var onUndoShowOnly: () -> Void = {}
    var onOpenCookbook: (String) -> Void = { _ in }
    var onSeeAllCookbooks: () -> Void = {}
    let onRecipeTapped: (RecipeSummary) -> Void
    /// Nil leaves out the + in the toolbar, on a list that isn't the whole library.
    var onImportTapped: (() -> Void)? = nil

    var body: some View {
        RecipeListView(
            state: model.state,
            recipes: model.recipes,
            status: model.status,
            selectedRecipeId: selectedRecipeId,
            shelf: shelf,
            imports: imports,
            onOpenCookbook: onOpenCookbook,
            onSeeAllCookbooks: onSeeAllCookbooks,
            onEvent: model.send,
            onOpenSheet: { model.sheet = $0 },
            onIngredientsOffline: model.ingredientsOffline,
            onRecipeTapped: onRecipeTapped,
            onRecipeAppeared: model.loadAround,
            onImportTapped: onImportTapped,
            onRefresh: {
                cookbooks?.send(CookbooksIntent.OnRefresh.shared)
                await model.refresh()
            }
        )
        .snackbar($model.snackbar)
        .sheet(item: $model.sheet) { route in
            FilterSheetHost(
                route: route,
                state: model.state,
                onEvent: model.send,
                onIngredientsOffline: model.ingredientsOffline
            )
        }
        .onAppear {
            if let showOnly { model.showOnce(only: showOnly) }
        }
        .task { await model.activate() }
        .onChange(of: model.undoShowOnlyRequest) { _, undo in
            guard undo else { return }
            model.undoShowOnlyRequest = false
            onUndoShowOnly()
        }
        .onChange(of: openFilters.wrappedValue, initial: true) { _, open in
            guard open else { return }
            model.sheet = .filters
            openFilters.wrappedValue = false
        }
        .onChange(of: model.openCookbookRequest) { _, id in
            guard let id else { return }
            model.openCookbookRequest = nil
            onOpenCookbook(id)
        }
    }

    /// The shelf is for browsing: it steps aside while anything is filtered or sorted.
    private var shelf: [Cookbook] {
        guard let state = cookbooks?.state, state.loaded, model.state.query.isDefault else { return [] }
        return state.shelf
    }
}
