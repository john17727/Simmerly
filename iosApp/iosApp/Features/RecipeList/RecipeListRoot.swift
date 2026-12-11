import SwiftUI
import Shared

@MainActor
@Observable
final class RecipeListModel {
    let vm: RecipeListViewModel
    private(set) var recipes: [RecipeSummary] = []
    private(set) var isLoadingMore = false
    private(set) var endReached = false
    var snackbar: SnackbarMessage?

    init() {
        vm = SimmerlyViewModels.shared.recipeList()
        recipes = vm.pagedRecipes.value
        isLoadingMore = vm.isLoadingMore.value.boolValue
        endReached = vm.endReached.value.boolValue
    }

    isolated deinit {
        SimmerlyViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        let recipesFlow = vm.pagedRecipes
        let loadingFlow = vm.isLoadingMore
        let endFlow = vm.endReached
        let onRecipes: ([RecipeSummary]) -> Void = { [weak self] in self?.recipes = $0 }
        let onLoading: (KotlinBoolean) -> Void = { [weak self] in self?.isLoadingMore = $0.boolValue }
        let onEnd: (KotlinBoolean) -> Void = { [weak self] in self?.endReached = $0.boolValue }
        // Like `observe(state:sideEffects:)`: the extra flows in tasks of their own on the main
        // actor, cancelled with this one.
        let loading = Task { await observeFlow(loadingFlow, onEach: onLoading) }
        let end = Task { await observeFlow(endFlow, onEach: onEnd) }
        await withTaskCancellationHandler {
            await observeFlow(recipesFlow, onEach: onRecipes)
        } onCancel: {
            loading.cancel()
            end.cancel()
        }
        loading.cancel()
        end.cancel()
    }

    func loadNextPage() {
        vm.onEvent(event: RecipeListIntentOnLoadMore.shared)
    }

    func toggleFavorite(_ recipe: RecipeSummary, favorite: Bool) {
        vm.onEvent(event: RecipeListIntentOnFavoriteToggled(recipeId: recipe.id, favorite: favorite))
    }

    func refresh() async {
        // Cached recipes stay on screen; a failed refresh just says so, like Android's snackbar.
        let succeeded = (try? await vm.refreshAndAwait())?.boolValue ?? false
        if !succeeded { snackbar = SnackbarMessage(text: String(localized: "Couldn't refresh recipes")) }
    }
}

struct RecipeListRoot: View {
    @State private var model = RecipeListModel()
    var selectedRecipeId: String? = nil
    let onRecipeTapped: (RecipeSummary) -> Void
    let onSearchTapped: () -> Void

    var body: some View {
        RecipeListView(
            recipes: model.recipes,
            isLoadingMore: model.isLoadingMore,
            endReached: model.endReached,
            selectedRecipeId: selectedRecipeId,
            onRecipeTapped: onRecipeTapped,
            onFavoriteToggled: { model.toggleFavorite($0, favorite: $1) },
            onSearchTapped: onSearchTapped,
            onLoadMore: { model.loadNextPage() },
            onRefresh: { await model.refresh() }
        )
        .snackbar($model.snackbar)
        .task { await model.activate() }
    }
}
