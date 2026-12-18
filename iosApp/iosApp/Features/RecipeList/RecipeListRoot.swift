import SwiftUI
import Shared

/// Bridges `RecipeListViewModel` into SwiftUI, mirroring RecipeListScreen.kt: the query's recipes
/// (through `RecipePages`), filters, sort and shortcuts, and the messages they post.
@MainActor
@Observable
final class RecipeListModel {
    let vm: RecipeListViewModel
    private let pages: RecipePages
    private(set) var state: RecipeListState
    private(set) var recipes: [RecipeSummary]
    private(set) var status: PageStatus
    var sheet: FilterSheetRoute?
    var snackbar: SnackbarMessage?

    init() {
        vm = SimmerlyViewModels.shared.recipeList()
        pages = RecipePages(viewModel: vm)
        state = vm.stateFlow.value
        recipes = pages.items.value
        status = pages.status.value
    }

    isolated deinit {
        SimmerlyViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        let itemsFlow = pages.items
        let statusFlow = pages.status
        let onItems: ([RecipeSummary]) -> Void = { [weak self] in self?.recipes = $0 }
        let onStatus: (PageStatus) -> Void = { [weak self] in self?.status = $0 }
        // Like `observe(state:sideEffects:)`: the extra flows in tasks of their own on the main
        // actor, cancelled with this one.
        let items = Task { await observeFlow(itemsFlow, onEach: onItems) }
        let pageStatus = Task { await observeFlow(statusFlow, onEach: onStatus) }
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

    func loadAround(_ index: Int) {
        pages.loadAround(index: Int32(index))
    }

    /// Pull to refresh asks the server again; under "Surprise me" it deals a new order instead.
    func refresh() async {
        if state.query.sort.key == .Random {
            send(RecipeListIntent.OnRefresh.shared)
            return
        }
        // Cached recipes stay on screen; a failed refresh just says so, like Android's snackbar.
        let succeeded = (try? await pages.refresh()) ?? false
        if !succeeded { snackbar = SnackbarMessage(text: String(localized: "Couldn't refresh recipes")) }
    }

    func ingredientsOffline() {
        snackbar = SnackbarMessage(text: String(localized: "Ingredient filtering needs your server. Try again when you’re back online."))
    }

    private func handle(_ effect: RecipeListSideEffect) {
        switch effect.sealedType() {
        case .cookbookSaved(let box):
            // Opening it arrives with the cookbook screens.
            snackbar = SnackbarMessage(text: String(localized: "“\(box.value.name)” is in Cookbooks."))
        case .cookbookSaveFailed:
            snackbar = SnackbarMessage(text: String(localized: "Couldn’t save the cookbook. Check your connection and try again."))
        case .shuffled:
            snackbar = SnackbarMessage(text: String(localized: "Shuffled. Pull down on the list to shuffle again."))
        case .shortcutPinned:
            AppHaptics.confirm()
            snackbar = SnackbarMessage(text: String(localized: "Pinned. It stays in your row."))
        case .shortcutLearned(let box):
            let learned = box.value
            let name = FilterText.shared.shortcut(shortcut: learned.shortcut)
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
    let onRecipeTapped: (RecipeSummary) -> Void
    let onSearchTapped: () -> Void

    var body: some View {
        RecipeListView(
            state: model.state,
            recipes: model.recipes,
            status: model.status,
            selectedRecipeId: selectedRecipeId,
            onEvent: model.send,
            onOpenSheet: { model.sheet = $0 },
            onIngredientsOffline: model.ingredientsOffline,
            onRecipeTapped: onRecipeTapped,
            onRecipeAppeared: model.loadAround,
            onSearchTapped: onSearchTapped,
            onRefresh: { await model.refresh() }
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
        .task { await model.activate() }
    }
}
