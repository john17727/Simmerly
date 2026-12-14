import Shared
import SwiftUI

struct RecipeListView: View {
    let recipes: [RecipeSummary]
    let isLoadingMore: Bool
    let endReached: Bool
    var selectedRecipeId: String? = nil
    let onRecipeTapped: (RecipeSummary) -> Void
    let onFavoriteToggled: (RecipeSummary, Bool) -> Void
    let onSearchTapped: () -> Void
    let onLoadMore: () -> Void
    let onRefresh: () async -> Void

    private let columns = [GridItem(.adaptive(minimum: 320), spacing: 8, alignment: .top)]

    /// Nothing cached yet and the first page hasn't come back — Android shows six skeletons here.
    private var isFirstLoad: Bool { recipes.isEmpty && !endReached }

    var body: some View {
        ScrollView {
            LazyVGrid(columns: columns, spacing: 8) {
                if isFirstLoad {
                    ForEach(0..<6, id: \.self) { _ in RecipeCardSkeleton() }
                } else {
                    ForEach(recipes, id: \.id) { recipe in
                        RecipeCard(
                            recipe: recipe,
                            selected: recipe.id == selectedRecipeId,
                            onFavoriteToggled: { onFavoriteToggled(recipe, $0) },
                            onTap: { onRecipeTapped(recipe) }
                        )
                        .onAppear {
                            if recipe.id == recipes.last?.id { onLoadMore() }
                        }
                    }
                }
            }
            .padding(16)

            if isLoadingMore && !recipes.isEmpty {
                RecipeCardSkeleton()
                    .padding(.horizontal, 16)
                    .padding(.bottom, 16)
            }
        }
        .task { if recipes.isEmpty { onLoadMore() } }
        .refreshable { await onRefresh() }
        .navigationTitle("Recipes")
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button(action: onSearchTapped) {
                    Image(systemName: "magnifyingglass")
                }
            }
        }
    }
}

// MARK: - Previews

@MainActor private let recipes = [
    RecipeSummary(
        id: "1",
        name: "Recipe 1",
        image: "",
        tags: [],
        categories: [],
        rating: 4.5,
        totalTime: "1 hr 20 min",
        prepTime: "20 min",
        performTime: "1 hr",
        description: "Recip1 is delicious",
        isFavorite: false
    ),
    RecipeSummary(
        id: "2",
        name: "Recipe 2",
        image: "",
        tags: [],
        categories: [],
        rating: 5.0,
        totalTime: "1 hr 20 min",
        prepTime: "20 min",
        performTime: "1 hr",
        description: "Recip1 is delicious",
        isFavorite: false
    ),
]

#Preview {
    NavigationStack {
        RecipeListView(
            recipes: recipes,
            isLoadingMore: false,
            endReached: false,
            onRecipeTapped: { _ in },
            onFavoriteToggled: { _, _ in },
            onSearchTapped: {},
            onLoadMore: {},
            onRefresh: {}
        )
    }
}
