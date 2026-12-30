import SwiftUI
import Shared

@MainActor
@Observable
final class SearchModel {
    private let vm: SearchViewModel
    private(set) var state: SearchState

    init() {
        vm = OpenSimmerViewModels.shared.search()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.stateFlow) { [weak self] newState in self?.state = newState }
    }

    func send(_ intent: SearchIntent) {
        vm.onEvent(event: intent)
    }
}

/// The Search tab, behind the round button beside the tab bar. Results open on this tab's own stack,
/// so Back returns to them.
struct SearchTabView: View {
    let isActive: Bool
    let onOpenShoppingList: (String) -> Void
    let onOpenMealPlan: (Int) -> Void
    /// A category or tag tapped on a recipe here: the Recipes tab lists what has it, over the recipe.
    let onShowRecipes: (RecipeRequest) -> Void

    @State private var model = SearchModel()
    @State private var text = ""
    @State private var path: [AppRoute] = []

    var body: some View {
        NavigationStack(path: $path) {
            SearchView(
                state: model.state,
                onEvent: model.send,
                onUseQuery: { text = $0 },
                onOpenRecipe: { path.append(.detail(recipeId: $0)) },
                onOpenList: { path.append(.shoppingList(id: $0, itemId: $1)) },
                onOpenDay: onOpenMealPlan
            )
            .searchable(text: $text, prompt: "Recipes, lists, items, meals")
            .onSubmit(of: .search) { model.send(SearchIntent.Submitted.shared) }
            .navigationDestination(for: AppRoute.self, destination: destination)
        }
        .task { await model.activate() }
        .onChange(of: text) { _, text in model.send(SearchIntent.QueryChanged(query: text)) }
        .onChange(of: isActive, initial: true) { _, active in
            if active {
                model.send(SearchIntent.Opened.shared)
            } else {
                text = ""
                path = []
                model.send(SearchIntent.Closed.shared)
            }
        }
    }

    @ViewBuilder
    private func destination(_ route: AppRoute) -> some View {
        switch route {
        case .detail(let recipeId):
            RecipeDetailsRoot(
                recipeId: recipeId,
                onNavigateToComments: { path.append(.comments(recipeId: $0)) },
                onNavigateToTimeline: { path.append(.timeline(recipeId: $0)) },
                onNavigateToShoppingList: onOpenShoppingList,
                onOpenMealPlan: onOpenMealPlan,
                onDeleted: pop,
                onOpenCopy: { path.append(.detail(recipeId: $0)) },
                onOrganizerTapped: { group, organizer in
                    onShowRecipes(RecipeRequest(
                        recipeId: recipeId,
                        showOnly: ShowOnly(group: group, id: organizer.id, name: organizer.name, leftCookbook: nil)
                    ))
                }
            )
        case .comments(let recipeId):
            RecipeCommentsRoot(recipeId: recipeId)
        case .timeline(let recipeId):
            TimelineRoot(
                recipeId: recipeId,
                onEdit: { path.append(.timelineEdit(recipeId: recipeId, eventId: $0)) }
            )
        case .timelineEdit(let recipeId, let eventId):
            TimelineEditRoot(recipeId: recipeId, eventId: eventId, onFinished: pop)
        case .shoppingList(let id, let itemId):
            ShoppingListDetailRoot(listId: id, highlightedItemId: itemId, onNavigateBack: pop)
        case .cookbook, .allCookbooks, .importReport, .showOnly:
            EmptyView()
        }
    }

    private func pop() {
        if !path.isEmpty { path.removeLast() }
    }
}
