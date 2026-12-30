import Shared
import SwiftUI

/// The recipe list (RecipeListCompact.kt): the filter rail pinned under the title, then the
/// query's recipes, skeletons on the first load, or suggestions when nothing matches.
struct RecipeListView: View {
    let state: RecipeListState
    let recipes: [RecipeSummary]
    let status: PageStatus
    var selectedRecipeId: String? = nil
    var shelf: [Cookbook] = []
    var imports: ImportHubModel? = nil
    var onOpenCookbook: (String) -> Void = { _ in }
    var onSeeAllCookbooks: () -> Void = {}
    let onEvent: (RecipeListIntent) -> Void
    let onOpenSheet: (FilterSheetRoute) -> Void
    let onIngredientsOffline: () -> Void
    let onRecipeTapped: (RecipeSummary) -> Void
    let onRecipeAppeared: (Int) -> Void
    var onImportTapped: (() -> Void)? = nil
    let onRefresh: () async -> Void

    private let columns = [GridItem(.adaptive(minimum: 320), spacing: 8, alignment: .top)]

    /// Skeletons are for the first load only; a refresh over existing recipes keeps them.
    private var isFirstLoad: Bool { recipes.isEmpty && status.isRefreshing }

    private var noMatches: Bool {
        !state.filters.isEmpty && state.resultCount == 0 && recipes.isEmpty && !status.isRefreshing
    }

    var body: some View {
        let sortByMade = state.query.sort.key == .LastMade
        ScrollView {
            if let imports, ImportJobCards.hasCards(imports.state.jobs) {
                ImportJobCards(hub: imports)
                    .padding(.horizontal, 16)
                    .padding(.top, 16)
            }
            if !shelf.isEmpty {
                CookbookShelf(cookbooks: shelf, onOpen: { onOpenCookbook($0.id) }, onSeeAll: onSeeAllCookbooks)
                    .padding(.top, 8)
            }
            LazyVGrid(columns: columns, spacing: 8) {
                if noMatches {
                    NoMatchesView(state: state, onEvent: onEvent)
                        .gridCellColumns(columns.count)
                } else if isFirstLoad {
                    ForEach(0..<6, id: \.self) { _ in RecipeCardSkeleton() }
                } else {
                    ForEach(Array(recipes.enumerated()), id: \.element.id) { index, recipe in
                        RecipeCard(
                            recipe: recipe,
                            selected: recipe.id == selectedRecipeId,
                            madeLabel: sortByMade ? recipe.madeLabel().localized : nil,
                            onFavoriteToggled: { onEvent(RecipeListIntent.OnFavoriteToggled(recipeId: recipe.id, favorite: $0)) },
                            onTap: { onRecipeTapped(recipe) }
                        )
                        .onAppear { onRecipeAppeared(index) }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, shelf.isEmpty ? 16 : 0)
            .padding(.bottom, 16)

            if status.isAppending && !recipes.isEmpty {
                RecipeCardSkeleton()
                    .padding(.horizontal, 16)
                    .padding(.bottom, 16)
            }
        }
        .background(OpenSimmerColor.surface.ignoresSafeArea())
        .refreshable { await onRefresh() }
        .safeAreaBar(edge: .top) {
            FilterHeader(
                state: state,
                onEvent: onEvent,
                onOpenSheet: onOpenSheet,
                onIngredientsOffline: onIngredientsOffline
            )
        }
        .navigationTitle("Recipes")
        .toolbar {
            if let onImportTapped {
                ToolbarItem(placement: .primaryAction) {
                    Button("Import recipe", systemImage: "plus", action: onImportTapped)
                }
            }
        }
    }
}
