import SwiftUI
import Shared

/// Recipes, shopping lists, their items and the meal plan in one search. Before typing: the last
/// searches, and the recipes last opened. Mirrors search/presentation/SearchScreen.kt.
struct SearchView: View {
    let state: SearchState
    let onEvent: (SearchIntent) -> Void
    /// Searches for one of the recent searches again.
    let onUseQuery: (String) -> Void
    let onOpenRecipe: (String) -> Void
    /// A list, and the item in it to mark.
    let onOpenList: (_ listId: String, _ itemId: String?) -> Void
    /// A day of the meal plan (epoch day).
    let onOpenDay: (Int) -> Void

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                if state.isOffline && !state.isBlank { offlineNote }
                if state.isBlank {
                    recentSearches
                    recentlyViewed
                } else if state.foundNothing {
                    nothingFound
                } else {
                    results
                }
            }
            .padding(.bottom, 24)
        }
        .scrollDismissesKeyboard(.immediately)
        .background(OpenSimmerColor.surface.ignoresSafeArea())
        .safeAreaBar(edge: .top, spacing: 0) {
            if !state.isBlank { scopes }
        }
        .navigationTitle("Search")
        .navigationBarTitleDisplayMode(.inline)
    }

    private var scopes: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach([SearchScope.All, .Recipes, .Lists, .Items, .MealPlan], id: \.self) { scope in
                    FilterChipButton(title: scope.title, isSelected: state.scope == scope) {
                        if state.scope != scope { AppHaptics.tick() }
                        onEvent(SearchIntent.ScopeSelected(scope: scope))
                    }
                }
            }
            .padding(.horizontal, 16)
        }
        .padding(.bottom, 4)
    }

    private var offlineNote: some View {
        Label("Can’t reach your server. Searching what’s saved on this phone.", systemImage: "icloud.slash")
            .font(OpenSimmerFont.bodyMedium)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 12))
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
    }

    // MARK: - Before typing

    @ViewBuilder
    private var recentSearches: some View {
        if !state.recentQueries.isEmpty {
            header("Recent searches")
            ForEach(state.recentQueries, id: \.self) { query in
                Button { onUseQuery(query) } label: {
                    HStack(spacing: 16) {
                        Image(systemName: "clock.arrow.circlepath")
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        Text(query)
                            .font(OpenSimmerFont.bodyLarge)
                            .foregroundStyle(OpenSimmerColor.onSurface)
                            .lineLimit(1)
                        Spacer(minLength: 0)
                    }
                    .padding(.horizontal, 16)
                    .frame(minHeight: 48)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        }
    }

    @ViewBuilder
    private var recentlyViewed: some View {
        if !state.recentRecipes.isEmpty {
            header("Recently viewed")
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: 12) {
                    ForEach(state.recentRecipes, id: \.id) { recipe in
                        Button { onOpenRecipe(recipe.id) } label: {
                            VStack(alignment: .leading, spacing: 8) {
                                RecipeThumbnail(imageUrl: recipe.image, size: 132, cornerRadius: 12)
                                Text(recipe.name)
                                    .font(OpenSimmerFont.titleSmall)
                                    .foregroundStyle(OpenSimmerColor.onSurface)
                                    .lineLimit(2)
                                    .multilineTextAlignment(.leading)
                            }
                            .frame(width: 132, alignment: .leading)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 16)
            }
            .padding(.top, 4)
        }
    }

    // MARK: - Results

    @ViewBuilder
    private var results: some View {
        if !state.shownRecipes.isEmpty {
            header("Recipes", scope: .Recipes, more: state.recipes.count > state.shownRecipes.count)
            ForEach(state.shownRecipes, id: \.id) { recipe in
                row(name: recipe.name, line: recipe.totalTime ?? "") {
                    RecipeThumbnail(imageUrl: recipe.image, size: 48)
                } action: {
                    onOpenRecipe(recipe.id)
                }
            }
        }
        if !state.shownLists.isEmpty {
            header("Lists", scope: .Lists, more: state.lists.count > state.shownLists.count)
            ForEach(state.shownLists, id: \.id) { list in
                row(name: list.name, line: listLine(list)) {
                    icon("cart")
                } action: {
                    onOpenList(list.id, nil)
                }
            }
        }
        if !state.shownItems.isEmpty {
            header("List items", scope: .Items, more: state.items.count > state.shownItems.count)
            ForEach(state.shownItems, id: \.id) { item in
                row(
                    name: item.quantity.isEmpty ? item.name : "\(item.quantity) \(item.name)",
                    line: item.checked ? String(localized: "\(item.listName) · checked") : item.listName
                ) {
                    icon(item.checked ? "checkmark.square" : "square")
                } action: {
                    onOpenList(item.listId, item.id)
                }
            }
        }
        if !state.shownPlans.isEmpty {
            header("Meal plan", scope: .MealPlan, more: state.plans.count > state.shownPlans.count)
            ForEach(state.shownPlans, id: \.id) { plan in
                row(name: plan.title, line: planLine(plan)) {
                    icon("calendar")
                } action: {
                    onOpenDay(PlanDay.epochDay(plan.date))
                }
            }
        }
        if state.isSearching {
            ProgressView()
                .frame(maxWidth: .infinity)
                .padding(16)
        }
    }

    private var nothingFound: some View {
        VStack(spacing: 8) {
            Text("Nothing found for “\(state.query.trimmingCharacters(in: .whitespaces))”")
                .font(OpenSimmerFont.headlineSmall)
                .foregroundStyle(OpenSimmerColor.onSurface)
            Text(state.scope == .All ? "Check the spelling, or try fewer words." : "Try All, or fewer words.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 32)
        .padding(.vertical, 48)
    }

    private func header(_ title: LocalizedStringKey, scope: SearchScope? = nil, more: Bool = false) -> some View {
        HStack {
            Text(title)
                .font(OpenSimmerFont.titleSmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .accessibilityAddTraits(.isHeader)
            Spacer()
            if more, let scope {
                Button("See all") { onEvent(SearchIntent.ScopeSelected(scope: scope)) }
                    .font(OpenSimmerFont.labelLarge)
                    .accessibilityLabel(Text("See all \(Text(title))"))
            }
        }
        .padding(.horizontal, 16)
        .frame(minHeight: 44)
        .padding(.top, 8)
    }

    private func row(
        name: String, line: String,
        @ViewBuilder leading: () -> some View,
        action: @escaping () -> Void
    ) -> some View {
        Button {
            onEvent(SearchIntent.Submitted.shared)
            action()
        } label: {
            HStack(spacing: 14) {
                leading().accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    matched(name)
                        .font(OpenSimmerFont.bodyLarge)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                        .lineLimit(1)
                    if !line.isEmpty {
                        Text(line)
                            .font(OpenSimmerFont.bodyMedium)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            .lineLimit(1)
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 16)
            .frame(minHeight: 64)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    /// The name with what was typed in bold.
    private func matched(_ name: String) -> Text {
        let term = state.query.trimmingCharacters(in: .whitespaces)
        guard !term.isEmpty, let range = name.range(of: term, options: .caseInsensitive) else { return Text(name) }
        let before = String(name[..<range.lowerBound])
        let match = String(name[range])
        let after = String(name[range.upperBound...])
        return Text("\(before)\(Text(match).bold())\(after)")
    }

    private func icon(_ systemImage: String) -> some View {
        Image(systemName: systemImage)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            .frame(width: 48, height: 48)
            .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 8))
    }

    private func listLine(_ list: ListResult) -> String {
        let items = list.itemCount == 1 ? String(localized: "1 item") : String(localized: "\(Int(list.itemCount)) items")
        return list.checkedCount == 0 ? items : String(localized: "\(items) · \(Int(list.checkedCount)) checked")
    }

    /// "Today · Dinner", "Thursday, Dec 31 · Dinner" or "Dec 28 – Jan 3 · Dinner".
    private func planLine(_ plan: PlanResult) -> String {
        let day = PlanDay.epochDay(plan.date)
        let when = plan.isWholeWeek
            ? PlanDay.weekRange(day, day + 6)
            : day == PlanDay.localToday() ? String(localized: "Today") : PlanDay.dayTitle(day)
        return "\(when) · \(plan.type.label)"
    }
}

private extension SearchScope {
    var title: String {
        switch self {
        case .All: String(localized: "All")
        case .Recipes: String(localized: "Recipes")
        case .Lists: String(localized: "Lists")
        case .Items: String(localized: "List items")
        case .MealPlan: String(localized: "Meal plan")
        }
    }
}
