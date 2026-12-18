import SwiftUI
import Shared

/// Recipes tab shell, replacing the Compose Navigation3 graph in recipes/presentation/RecipesContent.kt.
/// iPhone: NavigationStack push navigation. iPad: NavigationSplitView list-detail, mirroring the
/// ListDetailSceneStrategy behaviour.
struct RecipesTabView: View {
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    /// A recipe to open, e.g. from the start screen. Cleared through `onRequestHandled` once shown.
    let request: String?
    let onRequestHandled: () -> Void
    /// The recipe open in this tab, or nil; remembered for "Where I left off".
    let onOpenRecipeChanged: (String?) -> Void
    let onOpenShoppingList: (String) -> Void
    let onOpenMealPlan: (Int) -> Void

    var body: some View {
        if horizontalSizeClass == .regular {
            RecipesSplitView(
                request: request,
                onRequestHandled: onRequestHandled,
                onOpenRecipeChanged: onOpenRecipeChanged,
                onOpenShoppingList: onOpenShoppingList,
                onOpenMealPlan: onOpenMealPlan
            )
        } else {
            RecipesStackView(
                request: request,
                onRequestHandled: onRequestHandled,
                onOpenRecipeChanged: onOpenRecipeChanged,
                onOpenShoppingList: onOpenShoppingList,
                onOpenMealPlan: onOpenMealPlan
            )
        }
    }
}

private struct RecipesStackView: View {
    let request: String?
    let onRequestHandled: () -> Void
    let onOpenRecipeChanged: (String?) -> Void
    let onOpenShoppingList: (String) -> Void
    let onOpenMealPlan: (Int) -> Void
    @Environment(TabAccessoryModel.self) private var accessory
    @State private var path: [AppRoute] = []
    @State private var cookingSession: CookingSession?
    @State private var cookbooks = CookbooksModel()
    @State private var openFilters = false

    var body: some View {
        NavigationStack(path: $path) {
            RecipeListRoot(
                cookbooks: cookbooks,
                openFilters: $openFilters,
                onOpenCookbook: { path.append(.cookbook(id: $0)) },
                onSeeAllCookbooks: { path.append(.allCookbooks(reorder: false)) },
                onRecipeTapped: { path.append(.detail(recipeId: $0.id)) },
                onSearchTapped: { path.append(.search) }
            )
            .navigationDestination(for: AppRoute.self) { route in
                switch route {
                case .detail(let recipeId):
                    RecipeDetailsRoot(
                        recipeId: recipeId,
                        onNavigateToComments: { path.append(.comments(recipeId: $0)) },
                        onNavigateToTimeline: { path.append(.timeline(recipeId: $0)) },
                        onNavigateToShoppingList: onOpenShoppingList,
                        onOpenMealPlan: onOpenMealPlan,
                        onDeleted: { if !path.isEmpty { path.removeLast() } }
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
                case .search:
                    RecipeSearchRoot(
                        onRecipeTapped: { path.append(.detail(recipeId: $0)) }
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
        .snackbar($cookbooks.snackbar)
        .task { await cookbooks.activate() }
        .publishesStartCooking(for: cookableRecipeId, to: accessory) { cookingSession = CookingSession(recipeId: $0) }
        .fullScreenCover(item: $cookingSession) { session in
            CookModeRoot(recipeId: session.recipeId, onExit: { cookingSession = nil })
        }
        // Replace whatever is pushed rather than stacking on it, as the Shopping tab does.
        .onChange(of: request, initial: true) { _, recipeId in
            guard let recipeId else { return }
            path = [.detail(recipeId: recipeId)]
            onRequestHandled()
        }
        .onChange(of: openRecipeId, initial: true) { _, id in onOpenRecipeChanged(id) }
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

    /// The recipe list is the stack's root, so a detail screen is on top exactly when the last
    /// pushed route is one — Comments and Search push it out of view.
    private var cookableRecipeId: String? {
        if case .detail(let recipeId) = path.last {
            return recipeId
        }
        return nil
    }
}

private struct RecipesSplitView: View {
    let request: String?
    let onRequestHandled: () -> Void
    let onOpenRecipeChanged: (String?) -> Void
    let onOpenShoppingList: (String) -> Void
    let onOpenMealPlan: (Int) -> Void
    @Environment(TabAccessoryModel.self) private var accessory
    @State private var selectedRecipeId: String?
    @State private var detailPath: [AppRoute] = []
    @State private var cookingSession: CookingSession?

    var body: some View {
        NavigationSplitView {
            RecipeListRoot(
                selectedRecipeId: selectedRecipeId,
                onRecipeTapped: { recipe in
                    detailPath = []
                    selectedRecipeId = recipe.id
                },
                onSearchTapped: {
                    detailPath = []
                    selectedRecipeId = nil
                }
            )
        } detail: {
            if let recipeId = selectedRecipeId {
                NavigationStack(path: $detailPath) {
                    RecipeDetailsRoot(
                        recipeId: recipeId,
                        onNavigateToComments: { detailPath.append(.comments(recipeId: $0)) },
                        onNavigateToTimeline: { detailPath.append(.timeline(recipeId: $0)) },
                        onNavigateToShoppingList: onOpenShoppingList,
                        onOpenMealPlan: onOpenMealPlan,
                        onDeleted: {
                            detailPath = []
                            selectedRecipeId = nil
                        }
                    )
                    .id(recipeId)
                    .navigationDestination(for: AppRoute.self) { route in
                        switch route {
                        case .comments(let commentsRecipeId):
                            RecipeCommentsRoot(recipeId: commentsRecipeId)
                        case .timeline(let timelineRecipeId):
                            TimelineRoot(
                                recipeId: timelineRecipeId,
                                onEdit: { detailPath.append(.timelineEdit(recipeId: timelineRecipeId, eventId: $0)) }
                            )
                        case .timelineEdit(let editRecipeId, let eventId):
                            TimelineEditRoot(recipeId: editRecipeId, eventId: eventId, onFinished: { if !detailPath.isEmpty { detailPath.removeLast() } })
                        case .detail(let detailRecipeId):
                            RecipeDetailsRoot(
                                recipeId: detailRecipeId,
                                onNavigateToComments: { detailPath.append(.comments(recipeId: $0)) },
                                onNavigateToTimeline: { detailPath.append(.timeline(recipeId: $0)) },
                                onNavigateToShoppingList: onOpenShoppingList,
                                onOpenMealPlan: onOpenMealPlan,
                                onDeleted: { if !detailPath.isEmpty { detailPath.removeLast() } }
                            )
                        case .search:
                            RecipeSearchRoot(
                                onRecipeTapped: { detailPath.append(.detail(recipeId: $0)) }
                            )
                        case .cookbook, .allCookbooks:
                            // The iPad library brings cookbooks to this layout.
                            EmptyView()
                        }
                    }
                }
            } else {
                ContentUnavailableView(
                    "Select a recipe to see details",
                    systemImage: "book.closed"
                )
            }
        }
        .publishesStartCooking(for: cookableRecipeId, to: accessory) { cookingSession = CookingSession(recipeId: $0) }
        .fullScreenCover(item: $cookingSession) { session in
            CookModeRoot(recipeId: session.recipeId, onExit: { cookingSession = nil })
        }
        .onChange(of: request, initial: true) { _, recipeId in
            guard let recipeId else { return }
            detailPath = []
            selectedRecipeId = recipeId
            onRequestHandled()
        }
        .onChange(of: selectedRecipeId, initial: true) { _, id in onOpenRecipeChanged(id) }
    }

    /// Here the detail column's root *is* a recipe detail, so an empty `detailPath` still counts —
    /// only Comments and Search push it out of view.
    private var cookableRecipeId: String? {
        switch detailPath.last {
        case .none: return selectedRecipeId
        case .some(.detail(let recipeId)): return recipeId
        default: return nil
        }
    }
}

/// `.fullScreenCover(item:)` needs `Identifiable`, which a bare `String` isn't — this just carries
/// the recipe id along for the cover's lifetime.
private struct CookingSession: Identifiable {
    let recipeId: String
    var id: String { recipeId }
}

private extension View {
    /// Offers the Start Cooking accessory to the tab shell while a recipe's details are on top.
    /// Keyed on the recipe id rather than a flag so moving straight from one recipe to another
    /// still republishes — which matters since the action now actually uses the id.
    func publishesStartCooking(
        for recipeId: String?,
        to accessory: TabAccessoryModel,
        onStart: @escaping (String) -> Void
    ) -> some View {
        onChange(of: recipeId, initial: true) { _, id in
            guard let id else {
                accessory.startCooking = nil
                return
            }
            accessory.startCooking = { onStart(id) }
        }
    }
}
