import Shared
import SwiftUI

/// Width at which the details switch to the wide (iPad) layout: hero beside the summary, two-column
/// ingredients and notes, four nutrition tiles and the actions in the navigation bar. Matches
/// Android's "medium" breakpoint (isMediumWidthOrWider).
private let wideLayoutMinWidth: CGFloat = 600
/// Cards stop growing here and centre, as in Android's expanded layout (EXPANDED_CONTENT_MAX_WIDTH).
private let wideContentMaxWidth: CGFloat = 1040

struct RecipeDetailsView: View {
    let state: RecipeDetailsState
    let onAddServing: () -> Void
    let onRemoveServing: () -> Void
    let onEdit: () -> Void
    let onShowSettings: () -> Void
    let onAddToList: () -> Void
    let onAddToMealPlan: () -> Void
    let onDelete: () -> Void
    let onMarkMade: () -> Void
    let onShare: () -> Void
    let onDuplicate: () -> Void
    let onPrint: () -> Void
    let onNavigateToComments: () -> Void
    let onNavigateToTimeline: () -> Void
    let onToggleFavorite: () -> Void
    /// A whole number of stars, or nil to clear the user's rating.
    let onSetRating: (Double?) -> Void
    /// A category or tag was tapped, to see every recipe that has it.
    let onOrganizerTapped: (OrganizerGroup, Organizer) -> Void
    /// Pull-to-refresh; SwiftUI keeps its spinner up until this returns.
    let onRefresh: () async -> Void
    /// Nil hides the button.
    var onStartCooking: (() -> Void)?
    /// The card on a recipe that was just imported.
    var quickLook: QuickLook?

    @Environment(\.openURL) private var openURL
    @Environment(\.dismiss) private var dismiss
    @State private var showRateSheet = false
    @State private var showTagsSheet = false
    /// Tapped in the sheet, and opened once that has closed.
    @State private var pendingOrganizer: (group: OrganizerGroup, organizer: Organizer)?
    @State private var availableWidth: CGFloat = 0

    /// Section tops, keyed by tab, measured against `scrollSpace`.
    @State private var sectionOffsets: [RecipeTab: CGFloat] = [:]
    /// Bottom edge of the tab bar in `scrollSpace` — the line a section has to cross to count
    /// as the active one. Once the bar pins, this stops moving.
    @State private var tabBarBottom: CGFloat = 0
    @State private var isAtBottom = false
    @State private var contentOffsetY: CGFloat = 0
    @State private var scrollPosition = ScrollPosition()
    /// `ScrollPosition.scrollTo(y:)` takes a content coordinate, while `contentOffset` is
    /// measured from the top inset, so converting between them needs this.
    @State private var contentInsetTop: CGFloat = 0
    /// Holds the selection while a tap-driven scroll animates, so the tab doesn't
    /// flicker through the sections it passes over. Mirrors `programmaticScrollTargetIndex`.
    @State private var pendingTab: RecipeTab?

    // The name is nonisolated so the Sendable geometry closures can build the space too.
    private nonisolated static let scrollSpaceName = "recipeDetailsScroll"
    private let scrollSpace = NamedCoordinateSpace.named(scrollSpaceName)

    private var isWide: Bool { availableWidth >= wideLayoutMinWidth }
    private var recipe: RecipeDetailUi { state.recipe }
    private var isUnavailable: Bool { state.loading || recipe.id.isEmpty }

    var body: some View {
        Group {
            if state.loading {
                RecipeDetailsSkeleton()
            } else if state.error != nil && recipe.id.isEmpty {
                ContentUnavailableView {
                    EmptyStateLabel("Couldn't load recipe", systemImage: "exclamationmark.triangle")
                } description: {
                    Text(String(localized: "something_went_wrong"))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                } actions: {
                    Button("Go back") { dismiss() }
                        .outlinedButton()
                }
            } else {
                content
            }
        }
        .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { availableWidth = $0 }
        .navigationTitle(recipe.title.localized)
        .toolbar {
            ToolbarItemGroup(placement: .primaryAction) {
                Button(action: onToggleFavorite) {
                    Image(systemName: recipe.favorite ? "heart.fill" : "heart")
                        .foregroundStyle(recipe.favorite ? OpenSimmerColor.secondary : Color.primary)
                }
                .disabled(isUnavailable)
                .accessibilityLabel(recipe.favorite ? "Remove from favorites" : "Add to favorites")

                // Dimmed rather than disabled when the recipe is locked, so a tap can say why.
                Button(action: onEdit) {
                    Image(systemName: "pencil").opacity(state.editLocked ? 0.38 : 1)
                }
                .disabled(isUnavailable)
                .accessibilityLabel("Edit recipe")

                if isWide {
                    Button(action: onAddToList) { Image(systemName: "cart.badge.plus") }
                        .disabled(isUnavailable)
                        .accessibilityLabel("Add to shopping list")
                    if !recipe.settings.disableComments {
                        Button(action: onNavigateToComments) { Image(systemName: "bubble.left.and.bubble.right") }
                            .accessibilityLabel("Comments")
                    }
                    Button(action: onNavigateToTimeline) { Image(systemName: "clock.arrow.circlepath") }
                        .accessibilityLabel("Timeline")
                }

                Menu {
                    if !isWide {
                        Button("Add to shopping list", systemImage: "cart.badge.plus", action: onAddToList)
                            .disabled(isUnavailable)
                    }
                    Button("Add to meal plan", systemImage: "calendar.badge.plus", action: onAddToMealPlan)
                        .disabled(isUnavailable)
                    Button("Mark as made today", systemImage: "calendar.badge.checkmark", action: onMarkMade)
                        .disabled(isUnavailable || state.isMarkingMade)
                    Button("Share", systemImage: "square.and.arrow.up", action: onShare)
                        .disabled(isUnavailable)
                    Button("Duplicate", systemImage: "plus.square.on.square", action: onDuplicate)
                        .disabled(isUnavailable)
                    Button("Print", systemImage: "printer", action: onPrint)
                        .disabled(isUnavailable)
                    Button("Recipe Settings", systemImage: "gearshape", action: onShowSettings)
                    if !isWide {
                        if !recipe.settings.disableComments {
                            Button("Comments", systemImage: "bubble.left.and.bubble.right", action: onNavigateToComments)
                        }
                        Button("Timeline", systemImage: "clock.arrow.circlepath", action: onNavigateToTimeline)
                    }
                    if let link = recipe.link, let url = URL(string: link) {
                        Divider().overlay(OpenSimmerColor.outlineVariant)
                        Button("Open original recipe", systemImage: "arrow.up.right.square") { openURL(url) }
                    }
                    Divider().overlay(OpenSimmerColor.outlineVariant)
                    Button("Delete recipe", systemImage: "trash", role: .destructive, action: onDelete)
                        .disabled(isUnavailable || state.isDeleting)
                } label: {
                    Image(systemName: "ellipsis.circle")
                }
            }
        }
        .sheet(isPresented: $showRateSheet) {
            RateRecipeSheet(
                recipeTitle: recipe.title.localized,
                currentRating: recipe.rating,
                onSave: onSetRating
            )
        }
        .sheet(isPresented: $showTagsSheet, onDismiss: openPendingOrganizer) {
            CategoriesAndTagsSheet(categories: recipe.categories, tags: recipe.tags) { group, organizer in
                pendingOrganizer = (group, organizer)
                showTagsSheet = false
            }
        }
    }

    private func openPendingOrganizer() {
        guard let pending = pendingOrganizer else { return }
        pendingOrganizer = nil
        onOrganizerTapped(pending.group, pending.organizer)
    }

    private var content: some View {
        ScrollViewReader { proxy in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 16, pinnedViews: [.sectionHeaders]) {
                    if state.isRefreshing {
                        ProgressView()
                            .progressViewStyle(.linear)
                            .tint(OpenSimmerColor.primary)
                            .padding(.horizontal, 16)
                    }

                    overview
                        .recipeSection(.Overview, in: scrollSpace)

                    Section {
                        // Deliberately an eager VStack: only the pinned header needs the
                        // enclosing stack to be lazy, and with a handful of cards laziness
                        // buys nothing while leaving unrealised sections unmeasured — which
                        // is exactly what `select(_:using:)` needs to scroll to them.
                        VStack(alignment: .leading, spacing: 16) {
                            IngredientsSection(
                                recipe: recipe,
                                columns: isWide ? 2 : 1,
                                onAddServing: onAddServing,
                                onRemoveServing: onRemoveServing,
                                onAddToList: onAddToList
                            )
                            .recipeSection(.Ingredients, in: scrollSpace)

                            InstructionsSection(
                                instructions: recipe.instructions,
                                ingredients: recipe.ingredients,
                                imagesOnSide: isWide
                            )
                            .recipeSection(.Instructions, in: scrollSpace)

                            if !recipe.notes.isEmpty {
                                NotesSection(notes: recipe.notes, columns: isWide ? 2 : 1)
                                    .recipeSection(.Notes, in: scrollSpace)
                            }

                            if recipe.settings.showNutrition {
                                NutritionSection(nutrition: recipe.nutrition, tileColumns: isWide ? 4 : 2)
                                    .recipeSection(.Nutrition, in: scrollSpace)
                            }
                        }
                        .frame(maxWidth: isWide ? wideContentMaxWidth : .infinity)
                        .frame(maxWidth: .infinity)
                    } header: {
                        tabBar(proxy)
                    }
                }
                .padding(.vertical, 8)
            }
            .coordinateSpace(scrollSpace)
            .onPreferenceChange(SectionOffsetPreferenceKey.self) { offsets in
                sectionOffsets = offsets
            }
            .onScrollGeometryChange(for: Bool.self) { geometry in
                // `containerSize` is the visible content region, i.e. it already excludes the
                // content insets, so the bottom of that region sits `contentInsets.top` below
                // the raw offset. The content has bottomed out once it reaches the content end.
                geometry.contentOffset.y + geometry.contentInsets.top
                    + geometry.containerSize.height >= geometry.contentSize.height - 2
            } action: { _, atBottom in
                isAtBottom = atBottom
            }
            .onScrollGeometryChange(for: CGFloat.self) { $0.contentOffset.y } action: { _, offset in
                contentOffsetY = offset
            }
            .onScrollGeometryChange(for: CGFloat.self) { $0.contentInsets.top } action: { _, inset in
                contentInsetTop = inset
            }
            .scrollPosition($scrollPosition)
            .refreshable { await onRefresh() }
        }
        .background(OpenSimmerColor.background)
    }

    @ViewBuilder
    private func tabBar(_ proxy: ScrollViewProxy) -> some View {
        if !state.mobileTabList.isEmpty {
            RecipeSectionTabBar(
                tabs: state.mobileTabList,
                selection: selectedTab,
                onSelect: { select($0, using: proxy) }
            )
            // Measured in the scroll's own space so the "scrolled past" threshold below tracks
            // the bar wherever it sits, rather than assuming where the coordinate space starts.
            // Only the threshold reads this — it must not feed back into any layout.
            .onGeometryChange(for: CGFloat.self) { $0.frame(in: .named(Self.scrollSpaceName)).maxY } action: { bottom in
                tabBarBottom = bottom
            }
        }
    }

    @ViewBuilder
    private var overview: some View {
        if isWide {
            wideOverview
        } else {
            compactOverview
        }
    }

    /// Phone: hero (with the category/tag chips over it), then rating pill + times, then the
    /// description clamped to four lines.
    private var compactOverview: some View {
        VStack(alignment: .leading, spacing: 16) {
            heroImage
                .containerRelativeFrame(.vertical) { height, _ in max(220, height * 0.45) }
                .overlay(alignment: .bottomLeading) {
                    HeroCategoryTagChips(categories: recipe.categories, tags: recipe.tags) {
                        showTagsSheet = true
                    }
                    .padding(8)
                }
                .padding(.horizontal, 16)

            if let quickLook { QuickLookCard(quickLook: quickLook).padding(.horizontal, 16) }

            VStack(alignment: .leading, spacing: 8) {
                FlowLayout(spacing: 12) {
                    RatingPill(rating: recipe.rating) { showRateSheet = true }
                    RecipeTimesInline(totalTime: recipe.totalTime, prepTime: recipe.prepTime, cookTime: recipe.performTime)
                        .frame(minHeight: 44)
                }
                startCookingButton
                    .padding(.vertical, 8)
                if let description = recipe.descriptionText?.localized, !description.isEmpty {
                    ExpandableText(text: description)
                }
            }
            .padding(.horizontal, 24)
        }
        .padding(.bottom, 8)
    }

    /// In the page rather than in a bar: it scrolls away with the photo and the times it belongs to.
    @ViewBuilder
    private var startCookingButton: some View {
        if let onStartCooking {
            Button(action: onStartCooking) {
                Label("Start cooking", systemImage: "play.fill")
                    .frame(maxWidth: .infinity)
            }
            .filledButton()
            .controlSize(.large)
        }
    }

    /// iPad: hero on the left, the summary (inline rating, full description, times block,
    /// categories and tags) on the right, as in Android's HeroBesideSummary.
    private var wideOverview: some View {
        HStack(alignment: .top, spacing: 24) {
            heroImage
                .frame(minHeight: 240)
                .frame(maxHeight: .infinity)
            VStack(alignment: .leading, spacing: 12) {
                if let quickLook { QuickLookCard(quickLook: quickLook) }
                RatingInput(rating: recipe.rating) { onSetRating($0) }
                if let description = recipe.descriptionText?.localized, !description.isEmpty {
                    Text(description)
                        .font(OpenSimmerFont.bodyLarge)
                }
                RecipeTimesBlock(totalTime: recipe.totalTime, prepTime: recipe.prepTime, cookTime: recipe.performTime)
                startCookingButton
                CategoriesAndTagsRows(categories: recipe.categories, tags: recipe.tags, onOrganizerTapped: onOrganizerTapped)
            }
            .padding(.top, 4)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .frame(maxWidth: wideContentMaxWidth)
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
    }

    /// The tab whose section currently sits under the tab bar, mirroring the `derivedStateOf`
    /// block in RecipeDetailsCompact.kt: the last section scrolled past the bar wins, the last
    /// tab wins once the content bottoms out, and Overview is the fallback.
    private var selectedTab: RecipeTab {
        let tabs = state.mobileTabList
        guard let firstTab = tabs.first else { return .Overview }
        if let pendingTab, tabs.contains(pendingTab) { return pendingTab }
        if isAtBottom, let lastTab = tabs.last { return lastTab }

        let active = tabs.dropFirst().last { tab in
            guard let top = sectionOffsets[tab] else { return false }
            return top <= tabBarBottom + 1
        }
        return active ?? firstTab
    }

    /// `scrollTo(_:anchor:)` aligns a section with the top of the scroll view, which leaves it
    /// tucked under the pinned bar — and it takes no offset. So scroll to a computed position
    /// instead, landing the section's top on the bar's pinned bottom edge.
    ///
    /// Two things to keep straight: the target is the bar's *pinned* bottom, which is where
    /// `scrollSpace` starts and so is just the bar's height — not wherever the bar sits right
    /// now, since before the first scroll it is still inline far down the page. And
    /// `scrollTo(y:)` wants a content coordinate, hence adding the top inset back on.
    private func select(_ tab: RecipeTab, using proxy: ScrollViewProxy) {
        pendingTab = tab
        withAnimation(.easeInOut(duration: 0.35)) {
            if tab == state.mobileTabList.first {
                scrollPosition.scrollTo(edge: .top)
            } else if let top = sectionOffsets[tab] {
                let offset = contentOffsetY + top - RecipeSectionTabBar.height
                scrollPosition.scrollTo(y: offset + contentInsetTop)
            } else {
                proxy.scrollTo(tab, anchor: .top)
            }
        }
        Task {
            try? await Task.sleep(for: .milliseconds(450))
            if pendingTab == tab { pendingTab = nil }
        }
    }

    private var heroImage: some View {
        GeometryReader { geometry in
            RemoteImage(url: recipe.image, targetSize: geometry.size) {
                Rectangle().fill(OpenSimmerColor.surfaceContainer)
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

/// Port of the description's "Read more" behaviour: four lines, with a button only when the text
/// actually overflows.
private struct ExpandableText: View {
    let text: String
    @State private var expanded = false
    @State private var fullHeight: CGFloat = 0
    @State private var shownHeight: CGFloat = 0

    var body: some View {
        VStack(alignment: .trailing, spacing: 4) {
            Text(text)
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .lineLimit(expanded ? nil : 4)
                .frame(maxWidth: .infinity, alignment: .leading)
                .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { shownHeight = $0 }
                .background(alignment: .top) {
                    // Same text, unclamped and invisible, to learn whether four lines cut it off.
                    Text(text)
                        .font(OpenSimmerFont.bodyMedium)
                        .fixedSize(horizontal: false, vertical: true)
                        .hidden()
                        .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { fullHeight = $0 }
                }
            if expanded || fullHeight > shownHeight + 1 {
                Button(expanded ? "Show less" : "Read more") {
                    withAnimation(.snappy) { expanded.toggle() }
                }
                .font(OpenSimmerFont.labelLarge.weight(.semibold))
                .foregroundStyle(OpenSimmerColor.secondary)
                .frame(minHeight: 40)
            }
        }
    }
}

/// Placeholder shown while the first load is in flight: a shimmering hero, summary and cards,
/// as on Android.
private struct RecipeDetailsSkeleton: View {
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                ShimmerFill()
                    .frame(height: 280)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    .padding(.horizontal, 16)
                VStack(alignment: .leading, spacing: 12) {
                    HStack(spacing: 12) {
                        bar(width: 64, height: 16)
                        bar(width: 80, height: 16)
                        bar(width: 72, height: 16)
                    }
                    bar(height: 14)
                    bar(height: 14)
                    bar(width: 260, height: 14)
                }
                .padding(.horizontal, 24)
                ShimmerFill()
                    .frame(height: 400)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    .padding(.horizontal, 16)
                ShimmerFill()
                    .frame(height: 600)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    .padding(.horizontal, 16)
            }
            .padding(.vertical, 8)
        }
        .scrollDisabled(true)
        .accessibilityLabel("Loading recipe")
    }

    private func bar(width: CGFloat? = nil, height: CGFloat) -> some View {
        ShimmerFill()
            .frame(width: width, height: height)
            .frame(maxWidth: width == nil ? .infinity : nil)
            .clipShape(RoundedRectangle(cornerRadius: 8))
    }
}

// MARK: - Previews
// Mirrors the preview data in recipes/presentation/details/RecipeDetailsCompact.kt.

@MainActor private let previewRecipe = RecipeDetailUi(
    id: "1",
    title: UiText.Dynamic(text: "Spaghetti Carbonara"),
    image: "",
    descriptionText: UiText.Dynamic(
        text:
            "A classic Roman pasta dish made with eggs, Pecorino Romano, guanciale, and black pepper. "
            + "Rich, creamy, and deeply satisfying without a drop of cream."
    ),
    rating: 4.8,
    totalTime: "30 min",
    prepTime: "10 min",
    performTime: "20 min",
    servings: 2.0,
    favorite: false,
    link: nil,
    tags: [Tag(id: "1", groupId: "", name: "Pasta")],
    categories: [],
    ingredients: [
        IngredientUi(
            referenceId: "ingredient-1",
            quantity: nil,
            display: "200g spaghetti",
            food: nil,
            unit: nil,
            note: nil,
            baseQuantity: nil,
            scaled: false,
            title: nil,
            substitutionText: nil,
            linkedRecipe: nil
        ),
        IngredientUi(
            referenceId: "ingredient-2",
            quantity: nil,
            display: "100g guanciale",
            food: nil,
            unit: nil,
            note: nil,
            baseQuantity: nil,
            scaled: false,
            title: nil,
            substitutionText: nil,
            linkedRecipe: nil
        ),
        IngredientUi(
            referenceId: "ingredient-3",
            quantity: nil,
            display: "2 large eggs",
            food: nil,
            unit: nil,
            note: nil,
            baseQuantity: nil,
            scaled: false,
            title: nil,
            substitutionText: nil,
            linkedRecipe: nil
        ),
        IngredientUi(
            referenceId: "ingredient-4",
            quantity: nil,
            display: "50g Pecorino Romano",
            food: nil,
            unit: nil,
            note: nil,
            baseQuantity: nil,
            scaled: false,
            title: nil,
            substitutionText: nil,
            linkedRecipe: nil
        ),
    ],
    instructions: [
        InstructionUi(
            id: "1",
            title: "Cook the pasta",
            summary: UiText.Dynamic(text: "Boil spaghetti in salted water until al dente."),
            text:
                "Bring a large pot of salted water to a boil. Cook spaghetti according to package "
                + "instructions until al dente. Reserve 1 cup of pasta water before draining.",
            images: [],
            hasOwnSummary: false,
            ingredientIds: ["ingredient-1"],
            timerSeconds: nil
        ),
        InstructionUi(
            id: "2",
            title: "Prepare the sauce",
            summary: UiText.Dynamic(text: "Whisk eggs and cheese, then combine with pasta."),
            text:
                "Whisk together eggs and Pecorino Romano in a bowl. Remove pasta from heat, add "
                + "guanciale, then stir in egg mixture, adding pasta water gradually to achieve a "
                + "creamy consistency.",
            images: [],
            hasOwnSummary: false,
            ingredientIds: ["ingredient-2", "ingredient-3", "ingredient-4"],
            timerSeconds: nil
        ),
    ],
    tools: [],
    nutrition: NutritionUi(
        calories: "620 kcal",
        carbohydrateContent: "72g",
        cholesterolContent: "210mg",
        fatContent: "24g",
        fiberContent: "3g",
        proteinContent: "28g",
        saturatedFatContent: "9g",
        sodiumContent: "580mg",
        sugarContent: "2g",
        transFatContent: "0g",
        unsaturatedFatContent: "13g"
    ),
    notes: [],
    settings: Settings(
        public: true,
        showNutrition: false,
        showAssets: false,
        landscapeView: false,
        disableComments: false,
        locked: false
    ),
    baseServings: 2.0
    )

@MainActor private let previewState = RecipeDetailsState(
    loading: false,
    isRefreshing: false,
    isPullRefreshing: false,
    recipe: previewRecipe,
    error: nil,
    mobileTabs: [.Overview, .Ingredients, .Instructions],
    showSettings: false,
    baseServings: 2.0,
    addToList: nil,
    showDeleteConfirm: false,
    isDeleting: false,
    editLocked: false,
    isMarkingMade: false,
    duplicate: nil
)

#Preview {
    NavigationStack {
        RecipeDetailsView(
            state: previewState,
            onAddServing: {},
            onRemoveServing: {},
            onEdit: {},
            onShowSettings: {},
            onAddToList: {},
            onAddToMealPlan: {},
            onDelete: {},
            onMarkMade: {},
            onShare: {},
            onDuplicate: {},
            onPrint: {},
            onNavigateToComments: {},
            onNavigateToTimeline: {},
            onToggleFavorite: {},
            onSetRating: { _ in },
            onOrganizerTapped: { _, _ in },
            onRefresh: {}
        )
    }
}

#Preview("Loading") {
    NavigationStack {
        RecipeDetailsView(
            state: RecipeDetailsState(
                loading: true,
                isRefreshing: false,
                isPullRefreshing: false,
                recipe: RecipeDetailUi.Companion.shared.emptyRecipe,
                error: nil,
                mobileTabs: [],
                showSettings: false,
                baseServings: 0.0,
                addToList: nil,
                showDeleteConfirm: false,
                isDeleting: false,
                editLocked: false,
                isMarkingMade: false,
                duplicate: nil
            ),
            onAddServing: {},
            onRemoveServing: {},
            onEdit: {},
            onShowSettings: {},
            onAddToList: {},
            onAddToMealPlan: {},
            onDelete: {},
            onMarkMade: {},
            onShare: {},
            onDuplicate: {},
            onPrint: {},
            onNavigateToComments: {},
            onNavigateToTimeline: {},
            onToggleFavorite: {},
            onSetRating: { _ in },
            onOrganizerTapped: { _, _ in },
            onRefresh: {}
        )
    }
}
