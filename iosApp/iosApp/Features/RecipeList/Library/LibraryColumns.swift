import Shared
import SwiftUI

/// The middle column (RecipeLibraryScreen.kt's list side): the open cookbook's header, the filter rail,
/// the count, and the recipes with the open one marked.
struct LibraryRecipesColumn: View {
    let library: LibraryModel
    let selectedRecipeId: String?
    let imports: ImportHubModel
    let onSetUpAi: () -> Void
    let onRecipeTapped: (RecipeSummary) -> Void
    let onSearch: () -> Void
    let onReorder: () -> Void
    /// Pulled to refresh: the sidebar's cookbooks refresh along with the recipes.
    let onRefreshed: () -> Void

    private let columns = [GridItem(.adaptive(minimum: 300), spacing: 8, alignment: .top)]

    var body: some View {
        let list = library.list
        let state = list.state
        let cookbook = library.cookbook
        let editing = library.editing != nil
        let narrowed = !state.filters.isEmpty
        let settled = list.recipes.isEmpty && !list.status.isRefreshing
        let sortByMade = state.query.sort.key == .LastMade
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                if let cookbook {
                    CookbookHeader(
                        cookbook: cookbook,
                        summary: editing
                            ? FilterText.shared.summary(filters: state.filters, names: state).localized
                            : state.cookbookSummary(cookbook: cookbook).localized,
                        editing: editing
                    )
                }
            }
            .padding(.horizontal, 16)

            if ImportJobCards.hasCards(imports.state.jobs) {
                ImportJobCards(hub: imports)
                    .padding(.horizontal, 16)
                    .padding(.top, 8)
            }

            LazyVGrid(columns: columns, spacing: 8) {
                if let cookbook, !editing, !narrowed, settled, (state.libraryCount ?? cookbook.total) == 0 {
                    EmptyCookbook(
                        base: 0,
                        narrowed: false,
                        canChangeFilters: cookbook.isMine && !cookbook.isAdvanced && !state.offline,
                        onChangeFilters: library.startEditing,
                        onClear: {}
                    )
                    .gridCellColumns(columns.count)
                } else if narrowed && state.resultCount == 0 && settled {
                    NoMatchesView(state: state, onEvent: list.send).gridCellColumns(columns.count)
                } else if list.recipes.isEmpty && list.status.isRefreshing {
                    ForEach(0..<6, id: \.self) { _ in RecipeCardSkeleton() }
                } else {
                    ForEach(Array(list.recipes.enumerated()), id: \.element.id) { index, recipe in
                        RecipeCard(
                            recipe: recipe,
                            selected: recipe.id == selectedRecipeId,
                            madeLabel: sortByMade ? recipe.madeLabel().localized : nil,
                            onFavoriteToggled: { list.send(RecipeListIntent.OnFavoriteToggled(recipeId: recipe.id, favorite: $0)) },
                            onTap: { onRecipeTapped(recipe) }
                        )
                        .onAppear { list.loadAround(index) }
                    }
                }
            }
            .padding(16)

            if list.status.isAppending && !list.recipes.isEmpty {
                RecipeCardSkeleton().padding(.horizontal, 16).padding(.bottom, 16)
            }
        }
        .background(OpenSimmerColor.surface.ignoresSafeArea())
        .refreshable {
            onRefreshed()
            await list.refresh()
        }
        .safeAreaBar(edge: .top) {
            VStack(alignment: .leading, spacing: 4) {
                if state.offline { OfflineFiltersBanner() }
                FilterRail(
                    state: state,
                    onEvent: list.send,
                    onOpenSheet: { route in
                        switch route {
                        case .filters: library.toggleFilters()
                        case .picker(let group): library.open(.picker(group))
                        case .shortcuts: library.open(.shortcuts)
                        case .save: library.isSavingCookbook = true
                        }
                    },
                    onIngredientsOffline: list.ingredientsOffline,
                    wide: true
                )
                countLine(cookbook: cookbook, state: state, editing: editing, onClear: { list.send(RecipeListIntent.OnClearFilters.shared) })
            }
            .padding(.bottom, 4)
        }
        .navigationTitle(cookbook?.name ?? String(localized: "All recipes"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if cookbook == nil {
                ToolbarItem(placement: .primaryAction) { ImportMenuButton(hub: imports, onSetUpAi: onSetUpAi) }
            }
            ToolbarItem(placement: .primaryAction) {
                Button("Search recipes", systemImage: "magnifyingglass", action: onSearch)
                    .keyboardShortcut("k", modifiers: .command)
            }
            if let cookbook, !editing, let book = library.book {
                ToolbarItem(placement: .primaryAction) {
                    CookbookMenu(
                        cookbook: cookbook,
                        offline: state.offline,
                        onEdit: { book.isEditing = true },
                        onChangeFilters: library.startEditing,
                        onReorder: onReorder,
                        onCopyLink: { book.send(CookbookIntent.OnCopyPublicLink.shared) },
                        onCopy: { book.send(CookbookIntent.OnCopy.shared) },
                        onDelete: { book.isConfirmingDelete = true }
                    )
                }
            }
        }
        .sheet(isPresented: Binding(get: { library.isSavingCookbook }, set: { library.isSavingCookbook = $0 })) {
            SaveCookbookSheet(state: state) { name in
                list.send(RecipeListIntent.OnSaveAsCookbook(name: name))
            }
        }
    }

    /// All recipes narrowed: "N of M" with Save and Clear all. A cookbook: its count, with Clear.
    @ViewBuilder
    private func countLine(cookbook: Cookbook?, state: RecipeListState, editing: Bool, onClear: @escaping () -> Void) -> some View {
        let narrowed = !state.filters.isEmpty
        if let cookbook {
            HStack {
                Text(cookbookCountText(cookbook: cookbook, state: state, editing: editing))
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Spacer()
                if narrowed && !editing {
                    Button("Clear", action: onClear)
                        .font(OpenSimmerFont.labelLarge)
                        .foregroundStyle(OpenSimmerColor.primary)
                }
            }
            .frame(minHeight: 36)
            .padding(.horizontal, 16)
        } else if narrowed {
            ResultLine(
                resultCount: state.resultCount.map { Int($0) },
                libraryCount: state.libraryCount.map { Int($0) },
                onSave: { library.isSavingCookbook = true },
                onClearAll: onClear
            )
        }
    }
}

/// The detail column while no recipe is open (LibraryDetailPlaceholder.kt): Now vs After while a
/// cookbook's filters change, the open cookbook's cover with its main actions, or a prompt.
struct LibraryPlaceholder: View {
    let library: LibraryModel

    var body: some View {
        content.background(OpenSimmerColor.surface.ignoresSafeArea())
    }

    @ViewBuilder
    private var content: some View {
        let state = library.list.state
        if let cookbook = library.cookbook, let book = library.book {
            ScrollView {
                Group {
                    if library.editing != nil {
                        PreviewPane(
                            name: cookbook.name,
                            before: state.cookbookSummary(cookbook: cookbook).localized,
                            beforeCount: cookbook.total.map { Int($0) },
                            after: FilterText.shared.summary(filters: state.filters, names: state).localized,
                            afterCount: (state.filters.isEmpty ? state.libraryCount : state.resultCount).map { Int($0) }
                        )
                    } else {
                        CoverPane(
                            cookbook: cookbook,
                            summary: state.cookbookSummary(cookbook: cookbook).localized,
                            count: (state.libraryCount ?? cookbook.total).map { Int($0) },
                            offline: state.offline,
                            onChangeFilters: library.startEditing,
                            onEditDetails: { book.isEditing = true },
                            onEditInMealie: { book.send(CookbookIntent.OnEditInMealie.shared) },
                            onCopyLink: { book.send(CookbookIntent.OnCopyPublicLink.shared) },
                            onCopy: { book.send(CookbookIntent.OnCopy.shared) }
                        )
                    }
                }
                .frame(maxWidth: 560, alignment: .leading)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 40)
                .padding(.vertical, 48)
            }
        } else {
            ContentUnavailableView {
                EmptyStateLabel("Pick a recipe from your shelf", systemImage: "book.fill")
            } description: {
                Text("Open one from the list to see it here.").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }
}

private struct CoverPane: View {
    let cookbook: Cookbook
    let summary: String
    let count: Int?
    let offline: Bool
    let onChangeFilters: () -> Void
    let onEditDetails: () -> Void
    let onEditInMealie: () -> Void
    let onCopyLink: () -> Void
    let onCopy: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            CookbookCover(cookbook: cookbook).frame(width: 200, height: 200)
            VStack(alignment: .leading, spacing: 8) {
                Text(meta.uppercased())
                    .font(OpenSimmerFont.labelMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Text(cookbook.name)
                    .font(OpenSimmerFont.displaySmall)
                    .accessibilityAddTraits(.isHeader)
                if !cookbook.descriptionText.isEmpty {
                    Text(cookbook.descriptionText)
                        .font(OpenSimmerFont.bodyLarge)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                Label(summary, systemImage: "line.3.horizontal.decrease")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            if let note {
                Text(note)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(cookbook.isMine ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onTertiaryContainer)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 10)
                    .background(
                        cookbook.isMine ? OpenSimmerColor.surfaceContainer : OpenSimmerColor.tertiaryContainer,
                        in: RoundedRectangle(cornerRadius: 12)
                    )
            }
            FlowLayout(spacing: 8) {
                if cookbook.isMine {
                    if cookbook.isAdvanced {
                        primary("Edit filters in Mealie", "arrow.up.forward.square", onEditInMealie)
                    } else {
                        primary("Change filters", "slider.horizontal.3", onChangeFilters)
                    }
                    secondary("Edit details", "pencil", onEditDetails).disabled(offline)
                } else {
                    primary("Make a copy", "doc.on.doc", onCopy)
                }
                // The link is the server's address plus the cookbook's, so it works offline too.
                if cookbook.public { secondary("Copy public link", "link", onCopyLink) }
            }
            Text("Open a recipe from the list to see it here.")
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
    }

    private var meta: String {
        [
            String(localized: "Cookbook"),
            CookbookText.shared.recipeCount(count: count.map { Int32($0) }).localized,
            cookbook.isMine ? "" : cookbook.householdName,
            cookbook.public ? String(localized: "Public") : "",
        ].filter { !$0.isEmpty }.joined(separator: " · ")
    }

    private var note: String? {
        if !cookbook.isMine { return CookbookText.shared.otherHouseholdNote(cookbook: cookbook).localized }
        if offline { return String(localized: "You’re offline. Changing a cookbook needs your server.") }
        if cookbook.isAdvanced {
            return String(localized: "Built in Mealie with an “or” between different kinds of filter. OpenSimmer can show it but can’t change it yet.")
        }
        return nil
    }

    private func primary(_ title: LocalizedStringKey, _ image: String, _ action: @escaping () -> Void) -> some View {
        Button(title, systemImage: image, action: action)
            .tonalButton()
            .disabled(offline)
    }

    private func secondary(_ title: LocalizedStringKey, _ image: String, _ action: @escaping () -> Void) -> some View {
        Button(title, systemImage: image, action: action).outlinedButton()
    }
}

private struct PreviewPane: View {
    let name: String
    let before: String
    let beforeCount: Int?
    let after: String
    let afterCount: Int?

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            VStack(alignment: .leading, spacing: 6) {
                Text("PREVIEW")
                    .font(OpenSimmerFont.labelMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                Text("What changes in \(name)")
                    .font(OpenSimmerFont.headlineLarge)
                    .accessibilityAddTraits(.isHeader)
                Text("The list beside this shows the recipes it would hold. Nothing changes for your household until you save.")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            HStack(alignment: .top, spacing: 12) {
                card("NOW", before, beforeCount, OpenSimmerColor.surfaceContainerLow, OpenSimmerColor.onSurfaceVariant)
                card("AFTER SAVING", after, afterCount, OpenSimmerColor.primaryContainer.opacity(0.45), OpenSimmerColor.onPrimaryContainer)
            }
            if let delta {
                Text(delta)
                    .font(OpenSimmerFont.bodyMedium)
                    .accessibilityAddTraits(.updatesFrequently)
            }
        }
    }

    private func card(_ label: LocalizedStringKey, _ summary: String, _ count: Int?, _ background: Color, _ labelColor: Color) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(label).font(OpenSimmerFont.labelMedium).foregroundStyle(labelColor)
            Text(summary).font(OpenSimmerFont.bodyMedium)
            Text(count.map { CookbookText.shared.recipeCount(count: Int32($0)).localized } ?? String(localized: "Counting…"))
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(background, in: RoundedRectangle(cornerRadius: 16))
    }

    /// "3 more recipes than now", "2 fewer…", or "The same number of recipes as now."
    private var delta: String? {
        guard let beforeCount, let afterCount else { return nil }
        let diff = afterCount - beforeCount
        if diff > 0 { return diff == 1 ? String(localized: "1 more recipe than now.") : String(localized: "\(diff) more recipes than now.") }
        if diff < 0 { return diff == -1 ? String(localized: "1 fewer recipe than now.") : String(localized: "\(-diff) fewer recipes than now.") }
        return String(localized: "The same number of recipes as now.")
    }
}
