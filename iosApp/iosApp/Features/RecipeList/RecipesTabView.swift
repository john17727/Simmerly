import SwiftUI
import Shared

/// Recipes tab shell, replacing the Compose Navigation3 graph in recipes/presentation/RecipesContent.kt.
/// iPhone: NavigationStack push navigation. iPad: a three-column NavigationSplitView with the
/// recipe library in the sidebar, as RecipeLibraryScreen.kt lays out on desktop.
struct RecipesTabView: View {
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    /// A recipe to open, e.g. from the start screen. Cleared through `onRequestHandled` once shown.
    let request: RecipeRequest?
    let onRequestHandled: () -> Void
    /// Where the share extension asked to go. Cleared through `onImportRequestHandled`.
    let importRequest: SharedImportRoute?
    let onImportRequestHandled: () -> Void
    /// The recipe open in this tab, or nil; remembered for "Where I left off".
    let onOpenRecipeChanged: (String?) -> Void
    let onOpenShoppingList: (String) -> Void
    let onOpenMealPlan: (Int) -> Void
    /// "Set up AI" from the import menu.
    let onSetUpAi: () -> Void
    @Environment(\.scenePhase) private var scenePhase
    /// Shared by both layouts, so a deleted cookbook's Undo survives the window changing size.
    @State private var cookbooks = CookbooksModel()
    @State private var imports = ImportHubModel()

    var body: some View {
        Group {
            if horizontalSizeClass == .regular {
                RecipesSplitView(
                    cookbooks: cookbooks,
                    imports: imports,
                    onSetUpAi: onSetUpAi,
                    request: request,
                    onRequestHandled: onRequestHandled,
                    onOpenRecipeChanged: onOpenRecipeChanged,
                    onOpenShoppingList: onOpenShoppingList,
                    onOpenMealPlan: onOpenMealPlan
                )
            } else {
                RecipesStackView(
                    cookbooks: cookbooks,
                    imports: imports,
                    onSetUpAi: onSetUpAi,
                    request: request,
                    onRequestHandled: onRequestHandled,
                    onOpenRecipeChanged: onOpenRecipeChanged,
                    onOpenShoppingList: onOpenShoppingList,
                    onOpenMealPlan: onOpenMealPlan
                )
            }
        }
        .snackbar($cookbooks.snackbar)
        .snackbar($imports.snackbar)
        .task { await cookbooks.activate() }
        .task { await imports.activate() }
        .sheet(item: $imports.open) { RecipeImportRoot(request: $0, hub: imports) }
        .onChange(of: importRequest, initial: true) { _, route in
            guard let route else { return }
            onImportRequestHandled()
            imports.follow(route)
        }
        .onChange(of: scenePhase, initial: true) { _, phase in
            if phase == .active {
                imports.resumed()
                cookbooks.send(CookbooksIntent.OnResumed.shared)
            }
            if phase == .background { imports.backgrounded() }
        }
    }
}

private struct RecipesStackView: View {
    let cookbooks: CookbooksModel
    let imports: ImportHubModel
    let onSetUpAi: () -> Void
    let request: RecipeRequest?
    let onRequestHandled: () -> Void
    let onOpenRecipeChanged: (String?) -> Void
    let onOpenShoppingList: (String) -> Void
    let onOpenMealPlan: (Int) -> Void
    @State private var path: [AppRoute] = []
    @State private var openFilters = false

    var body: some View {
        NavigationStack(path: $path) {
            RecipeListRoot(
                cookbooks: cookbooks,
                imports: imports,
                openFilters: $openFilters,
                onOpenCookbook: { path.append(.cookbook(id: $0)) },
                onSeeAllCookbooks: { path.append(.allCookbooks(reorder: false)) },
                onRecipeTapped: { path.append(.detail(recipeId: $0.id)) },
                onImportTapped: { imports.isChoosingWay = true }
            )
            .navigationDestination(for: AppRoute.self) { route in
                switch route {
                case .detail(let recipeId):
                    RecipeDetailsRoot(
                        recipeId: recipeId,
                        justImported: imports.quickLookRecipeId == recipeId,
                        onQuickLookDismissed: imports.dismissQuickLook,
                        onNavigateToComments: { path.append(.comments(recipeId: $0)) },
                        onNavigateToTimeline: { path.append(.timeline(recipeId: $0)) },
                        onNavigateToShoppingList: onOpenShoppingList,
                        onOpenMealPlan: onOpenMealPlan,
                        onDeleted: { if !path.isEmpty { path.removeLast() } },
                        onOpenCopy: { path.append(.detail(recipeId: $0)) },
                        onOrganizerTapped: showOnly
                    )
                case .comments(let recipeId):
                    RecipeCommentsRoot(recipeId: recipeId)
                case .timeline(let recipeId):
                    TimelineRoot(
                        recipeId: recipeId,
                        onEdit: { path.append(.timelineEdit(recipeId: recipeId, eventId: $0)) }
                    )
                case .timelineEdit(let recipeId, let eventId):
                    TimelineEditRoot(recipeId: recipeId, eventId: eventId, onFinished: { if !path.isEmpty { path.removeLast() } })
                case .importReport(let id):
                    ImportReportRoot(
                        reportId: id,
                        onOpenRecipe: { path.append(.detail(recipeId: $0)) },
                        onOpenPage: { imports.open = ImportRequest(way: .Link, url: $0, openPage: true) }
                    )
                case .cookbook(let id):
                    CookbookRoot(
                        cookbookId: id,
                        onRecipeTapped: { path.append(.detail(recipeId: $0)) },
                        onClose: { pop(.cookbook(id: id)) },
                        onDeleted: { deletedId, name in
                            pop(.cookbook(id: id))
                            cookbooks.showDeleted(id: deletedId, name: name)
                        },
                        onReorder: { path.append(.allCookbooks(reorder: true)) },
                        onOpenCookbook: { path.append(.cookbook(id: $0)) }
                    )
                case .showOnly(let target):
                    RecipeListRoot(
                        imports: imports,
                        showOnly: target,
                        onUndoShowOnly: undoShowOnly,
                        onOpenCookbook: { path.append(.cookbook(id: $0)) },
                        onRecipeTapped: { path.append(.detail(recipeId: $0.id)) }
                    )
                case .shoppingList:
                    // Only the Search tab pushes one.
                    EmptyView()
                case .allCookbooks(let reorder):
                    AllCookbooksView(
                        state: cookbooks.state,
                        onEvent: cookbooks.send,
                        startReordering: reorder,
                        onOpen: { path.append(.cookbook(id: $0)) },
                        onNewCookbook: {
                            // Back to Recipes with Filters open; Save there makes the cookbook.
                            path = []
                            openFilters = true
                        }
                    )
                }
            }
        }
        .sheet(
            isPresented: Binding(get: { imports.isChoosingWay }, set: { imports.isChoosingWay = $0 }),
            onDismiss: imports.menuClosed
        ) {
            ImportMenu(hub: imports, onSetUpAi: onSetUpAi)
                .presentationDragIndicator(.visible)
        }
        // Replace whatever is pushed rather than stacking on it, as the Shopping tab does.
        .onChange(of: request, initial: true) { _, request in
            guard let request else { return }
            path = [.detail(recipeId: request.recipeId)] + (request.showOnly.map { [.showOnly($0)] } ?? [])
            onRequestHandled()
        }
        .onChange(of: openRecipeId, initial: true) { _, id in
            onOpenRecipeChanged(id)
            imports.recipeShown(id)
        }
        .modifier(ImportDestinations(
            imports: imports,
            openReportId: path.openReportId,
            // On top of what's open, unlike a request: Back returns to where the import was started.
            onOpenRecipe: { path.append(.detail(recipeId: $0)) },
            onOpenReport: { path.append(.importReport(id: $0)) }
        ))
    }

    private func showOnly(_ group: OrganizerGroup, _ organizer: Organizer) {
        let left = path.last(where: \.isList)?.cookbookId
        path.append(.showOnly(ShowOnly(
            group: group, id: organizer.id, name: organizer.name,
            leftCookbook: cookbooks.state.shelf.first { $0.id == left }?.name
        )))
    }

    /// Back past the recipe to the list or cookbook it was opened from, which kept its own filters.
    private func undoShowOnly() {
        guard case .showOnly = path.last else { return }
        let below = path.dropLast()
        path = below.lastIndex(where: \.isList).map { Array(below[...$0]) } ?? []
    }

    /// Leaves `route` if it's on top. A deleted cookbook asks twice (the delete, then finding it
    /// gone), and only the first may pop.
    private func pop(_ route: AppRoute) {
        if path.last == route { path.removeLast() }
    }

    /// The recipe the user drilled into: the first detail on the stack, under any comments or
    /// timeline opened from it. Nil at the list.
    private var openRecipeId: String? {
        for route in path {
            if case .detail(let recipeId) = route { return recipeId }
        }
        return nil
    }
}

/// iPad (RecipeLibraryScreen.kt's desktop layout): the library in the sidebar, the recipes it picks in
/// the middle, and the open recipe or the open cookbook's cover on the right.
private struct RecipesSplitView: View {
    let cookbooks: CookbooksModel
    let imports: ImportHubModel
    let onSetUpAi: () -> Void
    let request: RecipeRequest?
    let onRequestHandled: () -> Void
    let onOpenRecipeChanged: (String?) -> Void
    let onOpenShoppingList: (String) -> Void
    let onOpenMealPlan: (Int) -> Void
    @Environment(\.openURL) private var openURL
    @State private var library = LibraryModel()
    @State private var selectedRecipeId: String?
    @State private var detailPath: [AppRoute] = []
    /// The cookbook a tapped category or tag left, which Undo reopens.
    @State private var leftCookbookId: String?
    /// The next change of selection comes from a tapped category or tag, or its Undo, and the
    /// recipe stays open beside the list.
    @State private var keepsRecipe = false

    var body: some View {
        NavigationSplitView(columnVisibility: $library.columns) {
            LibrarySidebar(library: library, cookbooks: cookbooks)
                .navigationSplitViewColumnWidth(min: 280, ideal: 300, max: 340)
        } content: {
            LibraryRecipesColumn(
                library: library,
                selectedRecipeId: selectedRecipeId,
                imports: imports,
                onSetUpAi: onSetUpAi,
                onRecipeTapped: { open($0.id) },
                onReorder: {
                    library.panes = []
                    library.columns = .all
                    cookbooks.send(CookbooksIntent.OnStartReorder.shared)
                },
                onRefreshed: { cookbooks.send(CookbooksIntent.OnRefresh.shared) }
            )
            .navigationSplitViewColumnWidth(min: 320, ideal: 380, max: 480)
        } detail: {
            NavigationStack(path: $detailPath) {
                Group {
                    if let recipeId = selectedRecipeId {
                        details(recipeId, onDeleted: {
                            detailPath = []
                            selectedRecipeId = nil
                        })
                        .id(recipeId)
                    } else {
                        LibraryPlaceholder(library: library)
                    }
                }
                .navigationDestination(for: AppRoute.self) { route in
                    switch route {
                    case .comments(let recipeId):
                        RecipeCommentsRoot(recipeId: recipeId)
                    case .timeline(let recipeId):
                        TimelineRoot(
                            recipeId: recipeId,
                            onEdit: { detailPath.append(.timelineEdit(recipeId: recipeId, eventId: $0)) }
                        )
                    case .timelineEdit(let recipeId, let eventId):
                        TimelineEditRoot(recipeId: recipeId, eventId: eventId, onFinished: { if !detailPath.isEmpty { detailPath.removeLast() } })
                    case .detail(let recipeId):
                        details(recipeId, onDeleted: { if !detailPath.isEmpty { detailPath.removeLast() } })
                    case .importReport(let id):
                        ImportReportRoot(
                            reportId: id,
                            onOpenRecipe: { detailPath.append(.detail(recipeId: $0)) },
                            onOpenPage: { imports.open = ImportRequest(way: .Link, url: $0, openPage: true) }
                        )
                    case .cookbook, .allCookbooks, .showOnly, .shoppingList:
                        // Cookbooks live in the sidebar, and the list beside it shows what a category or
                        // tag has. Shopping lists open from the Search tab.
                        EmptyView()
                    }
                }
            }
        }
        .modifier(CookbookDialogs(model: library.book, listState: library.list.state))
        .snackbar(Binding(get: { library.all.snackbar }, set: { library.all.snackbar = $0 }))
        .snackbar(Binding(get: { library.list === library.all ? nil : library.list.snackbar }, set: { library.list.snackbar = $0 }))
        .snackbar(Binding(get: { library.book?.snackbar }, set: { library.book?.snackbar = $0 }))
        .task { await library.all.activate() }
        // The cookbook or edit preview beside the library; All recipes runs above.
        .task(id: ObjectIdentifier(library.list)) {
            let list = library.list
            if list !== library.all { await list.activate() }
        }
        .task(id: library.selection) { await library.book?.activate() }
        .onChange(of: library.selection) { _, _ in
            if keepsRecipe {
                keepsRecipe = false
                return
            }
            // Picking a cookbook shows its cover rather than the last recipe.
            detailPath = []
            selectedRecipeId = nil
        }
        .onChange(of: library.all.undoShowOnlyRequest) { _, undo in
            guard undo else { return }
            library.all.undoShowOnlyRequest = false
            if let leftCookbookId { selectKeepingRecipe(leftCookbookId) }
            leftCookbookId = nil
        }
        .onChange(of: library.all.openCookbookRequest) { _, id in openCookbook(id, clearing: library.all) }
        .onChange(of: library.list.openCookbookRequest) { _, id in openCookbook(id, clearing: library.list) }
        .onChange(of: library.book?.openCookbookRequest) { _, id in
            guard let id else { return }
            library.book?.openCookbookRequest = nil
            library.select(id)
        }
        .onChange(of: library.book?.urlToOpen) { _, url in
            guard let url else { return }
            library.book?.urlToOpen = nil
            openURL(url)
        }
        // Edit details' Change filters, and Filters saved.
        .onChange(of: library.book?.isChangingFilters) { _, changing in
            if changing == true && library.editing == nil { library.startEditing() }
            if changing == false && library.editing != nil { library.stopEditing() }
        }
        .onChange(of: library.book?.deleted?.id) { _, id in
            guard let id, let name = library.book?.deleted?.name else { return }
            library.forget(id)
            cookbooks.showDeleted(id: id, name: name)
        }
        // Deleted on another device: back to All recipes.
        .onChange(of: library.book?.isGoneElsewhere) { _, gone in
            if gone == true, let id = library.selection { library.forget(id) }
        }
        .onChange(of: request, initial: true) { _, request in
            guard let request else { return }
            open(request.recipeId)
            if let target = request.showOnly {
                showOnly(target.group, Organizer(id: target.id, name: target.name))
            }
            onRequestHandled()
        }
        .onChange(of: selectedRecipeId, initial: true) { _, id in
            onOpenRecipeChanged(id)
            imports.recipeShown(id)
        }
        .modifier(ImportDestinations(
            imports: imports,
            openReportId: detailPath.openReportId,
            onOpenRecipe: open,
            onOpenReport: { detailPath = [.importReport(id: $0)] }
        ))
    }

    private func open(_ recipeId: String) {
        detailPath = []
        selectedRecipeId = recipeId
    }

    private func showOnly(_ group: OrganizerGroup, _ organizer: Organizer) {
        leftCookbookId = library.selection
        let name = cookbooks.state.shelf.first { $0.id == leftCookbookId }?.name
        selectKeepingRecipe(nil)
        library.columns = .all
        library.all.show(only: ShowOnly(group: group, id: organizer.id, name: organizer.name, leftCookbook: name))
    }

    private func selectKeepingRecipe(_ cookbookId: String?) {
        keepsRecipe = library.selection != cookbookId
        library.select(cookbookId)
    }

    private func openCookbook(_ id: String?, clearing list: RecipeListModel) {
        guard let id else { return }
        list.openCookbookRequest = nil
        library.select(id)
    }

    private func details(_ recipeId: String, onDeleted: @escaping () -> Void) -> some View {
        RecipeDetailsRoot(
            recipeId: recipeId,
            justImported: imports.quickLookRecipeId == recipeId,
            onQuickLookDismissed: imports.dismissQuickLook,
            onNavigateToComments: { detailPath.append(.comments(recipeId: $0)) },
            onNavigateToTimeline: { detailPath.append(.timeline(recipeId: $0)) },
            onNavigateToShoppingList: onOpenShoppingList,
            onOpenMealPlan: onOpenMealPlan,
            onDeleted: onDeleted,
            onOpenCopy: open,
            onOrganizerTapped: showOnly
        )
    }
}

/// Takes the layout where an import leads, and marks a list's results as seen on leaving them.
private struct ImportDestinations: ViewModifier {
    let imports: ImportHubModel
    let openReportId: String?
    let onOpenRecipe: (String) -> Void
    let onOpenReport: (String) -> Void

    func body(content: Content) -> some View {
        content
            .onChange(of: imports.recipeToOpen, initial: true) { _, id in
                guard let id else { return }
                imports.recipeToOpen = nil
                onOpenRecipe(id)
            }
            .onChange(of: imports.reportToOpen, initial: true) { _, id in
                guard let id else { return }
                imports.reportToOpen = nil
                onOpenReport(id)
            }
            .onChange(of: openReportId) { seen, _ in
                if let seen { imports.reportSeen(seen) }
            }
    }
}

private extension AppRoute {
    /// Shows recipes with filters of its own, so a category or tag's Undo can return to it.
    var isList: Bool {
        switch self {
        case .cookbook, .showOnly: true
        default: false
        }
    }

    var cookbookId: String? {
        if case .cookbook(let id) = self { return id }
        return nil
    }
}

private extension [AppRoute] {
    var openReportId: String? {
        for route in self {
            if case .importReport(let id) = route { return id }
        }
        return nil
    }
}
