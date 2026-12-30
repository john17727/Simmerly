import SwiftUI
import Shared

/// Mirrors shoppinglists/presentation/detail/ShoppingListDetailScreen.kt: the list name as a large
/// title, the progress summary, linked recipes, collapsible aisle or recipe sections and the
/// checked card. `ShoppingListDetailRoot` pins the add-item field above it.
struct ShoppingListDetailView: View {
    let state: ShoppingListDetailState
    /// Whether the add-item field is being typed into.
    let addFieldFocused: Bool
    @Binding var snackbar: SnackbarMessage?
    let onEvent: (ShoppingListDetailIntent) -> Void
    /// Pull-to-refresh; SwiftUI keeps its spinner up until this returns.
    let onRefresh: () async -> Void
    @State private var scrollPosition = ScrollPosition(edge: .top)
    @State private var isScrolledDown = false
    @State private var renameDraft = ""


    var body: some View {
        content
            .navigationTitle(state.name?.localized ?? "")
            // Pushed screens otherwise settle inline while the loading spinner shows, so the
            // title wouldn't start large and collapse on scroll like the lists screen.
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Menu {
                        Button("Rename", systemImage: "pencil") { onEvent(ShoppingListDetailIntent.OnRenameClicked.shared) }
                        // With "Move checked items to the bottom" off there's no checked card to hold this.
                        if !state.checkedToBottom && state.checkedCount > 0 {
                            Button("Delete checked items", systemImage: "checklist.checked") {
                                onEvent(ShoppingListDetailIntent.OnDeleteCheckedClicked.shared)
                            }
                        }
                        Button("Delete list", systemImage: "trash", role: .destructive) {
                            onEvent(ShoppingListDetailIntent.OnDeleteListClicked.shared)
                        }
                    } label: {
                        Image(systemName: "ellipsis")
                            .rotationEffect(.degrees(90))
                    }
                    .accessibilityLabel("List options")
                }
            }
            .alert("Rename list", isPresented: renamePresented) {
                TextField("List name", text: $renameDraft)
                    .textInputAutocapitalization(.sentences)
                Button("Save") { onEvent(ShoppingListDetailIntent.OnRenameConfirmed(name: renameDraft)) }
                    .disabled(renameDraft.trimmingCharacters(in: .whitespaces).isEmpty)
                Button("Cancel", role: .cancel) { onEvent(ShoppingListDetailIntent.OnDialogDismissed.shared) }
            }
            .onChange(of: renameSeed) { _, seed in renameDraft = seed ?? "" }
            .alert(
                "Delete “\(state.name?.localized ?? "")”?",
                isPresented: deletePresented
            ) {
                Button("Delete", role: .destructive) { onEvent(ShoppingListDetailIntent.OnDeleteListConfirmed.shared) }
                Button("Cancel", role: .cancel) { onEvent(ShoppingListDetailIntent.OnDialogDismissed.shared) }
            } message: {
                Text("The list and all of its items will be removed for everyone in your household.")
            }
    }

    private var content: some View {
        loaded.background(OpenSimmerColor.surface.ignoresSafeArea())
    }

    @ViewBuilder
    private var loaded: some View {
        if state.isLoading {
            ProgressView()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if state.name == nil, let error = state.error {
            ContentUnavailableView {
                EmptyStateLabel(Text(error.localized), systemImage: "cart")
            } actions: {
                Button("Try again") { onEvent(ShoppingListDetailIntent.OnRefresh.shared) }
            }
        } else {
            list
        }
    }

    private var list: some View {
        ScrollViewReader { proxy in
            scrollingList
                .onChange(of: state.highlightedItemId, initial: true) { _, id in
                    if let id { show(id, using: proxy) }
                }
        }
    }

    /// The stack is lazy, so the item's section has to come up before the item can be scrolled to.
    private func show(_ itemId: String, using proxy: ScrollViewProxy) {
        let section = state.sections.first { $0.items.contains { $0.id == itemId } }?.key ?? CheckedCard.scrollId
        Task {
            try? await Task.sleep(for: .milliseconds(100))
            proxy.scrollTo(section, anchor: .top)
            try? await Task.sleep(for: .milliseconds(100))
            withAnimation { proxy.scrollTo(ItemRow.scrollId(itemId), anchor: .center) }
        }
    }

    private var scrollingList: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                summary
                if !state.linkedRecipes.isEmpty {
                    LinkedRecipesCard(recipes: state.linkedRecipes, onEvent: onEvent)
                        .padding(.horizontal, 16)
                }
                if state.sections.isEmpty && state.checkedItems.isEmpty {
                    Text("Nothing on this list yet. Add your first item above.")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity)
                        .padding(.horizontal, 32)
                        .padding(.vertical, 48)
                } else {
                    groupingPicker
                    if !state.sections.isEmpty {
                        SectionsControl(
                            sectionCount: state.sections.count,
                            grouping: state.grouping,
                            anyExpanded: state.anySectionExpanded,
                            showCheckAll: state.remainingCount > 0,
                            onEvent: onEvent
                        )
                    }
                    ForEach(state.sections, id: \.key) { section in
                        ItemSection(
                            section: section,
                            collapsed: state.collapsedSections.contains(section.key),
                            highlightedItemId: state.highlightedItemId,
                            onEvent: onEvent
                        )
                        .padding(.horizontal, 16)
                        .padding(.bottom, 8)
                    }
                    if !state.checkedItems.isEmpty {
                        CheckedCard(
                            items: state.checkedItems, expanded: state.checkedExpanded,
                            highlightedItemId: state.highlightedItemId, onEvent: onEvent
                        )
                            .id(CheckedCard.scrollId)
                            .padding(.horizontal, 16)
                            .padding(.top, 8)
                    }
                }
            }
            .padding(.bottom, 24)
        }
        .scrollPosition($scrollPosition)
        // Long lists only: the button appears once the summary has scrolled out of view.
        .onScrollGeometryChange(for: Bool.self) { geometry in
            geometry.contentOffset.y + geometry.contentInsets.top > 80
        } action: { _, scrolledDown in
            isScrolledDown = scrolledDown
        }
        .refreshable { await onRefresh() }
        .overlay(alignment: .bottomTrailing) {
            // Hidden while the add-item field is open, so it doesn't crowd the keyboard.
            if isScrolledDown && !addFieldFocused {
                ScrollToTopButton { withAnimation { scrollPosition.scrollTo(edge: .top) } }
                    .padding(.trailing, 16)
                    // Sits above the snackbar while one is showing, as in the design.
                    .padding(.bottom, snackbar == nil ? 16 : 76)
                    .transition(.scale.combined(with: .opacity))
            }
        }
        .animation(.snappy, value: isScrolledDown)
        .animation(.snappy, value: snackbar)
        .snackbar($snackbar)

    }

    private var summary: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(progressSummary)
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            ListProgressBar(progress: Double(state.progress))
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 16)
    }

    private var progressSummary: String {
        let remaining = Int(state.remainingCount)
        let checked = Int(state.checkedCount)
        if remaining == 0 && checked == 0 { return String(localized: "No items yet") }
        if remaining == 0 { return String(localized: "All \(checked) checked") }
        return String(localized: "\(remaining) to get · \(checked) checked")
    }

    private var groupingPicker: some View {
        Picker(
            "Group items by",
            selection: Binding(
                get: { state.grouping },
                set: { onEvent(ShoppingListDetailIntent.OnGroupingSelected(grouping: $0)) }
            ).tickOnChange()
        ) {
            Text("By aisle").tag(ItemGrouping.ByAisle)
            Text("By recipe").tag(ItemGrouping.ByRecipe)
        }
        .pickerStyle(.segmented)
        .padding(.horizontal, 16)
        .padding(.top, 16)
        .padding(.bottom, 4)
    }

    // MARK: - Dialogs

    private var renameSeed: String? {
        if case .rename(let rename) = state.dialog.sealedType() { return rename.value.currentName }
        return nil
    }

    private var renamePresented: Binding<Bool> {
        Binding(
            get: { renameSeed != nil },
            set: { if !$0 { onEvent(ShoppingListDetailIntent.OnDialogDismissed.shared) } }
        )
    }

    private var deletePresented: Binding<Bool> {
        Binding(
            get: {
                if case .confirmDelete = state.dialog.sealedType() { return true }
                return false
            },
            set: { if !$0 { onEvent(ShoppingListDetailIntent.OnDialogDismissed.shared) } }
        )
    }
}

// MARK: - Linked recipes

private struct LinkedRecipesCard: View {
    let recipes: [LinkedRecipeUi]
    let onEvent: (ShoppingListDetailIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("Linked recipes")
                .font(OpenSimmerFont.titleSmall)
                .foregroundStyle(OpenSimmerColor.onSurface.opacity(0.8))
                .padding(.bottom, 4)
            ForEach(Array(recipes.enumerated()), id: \.element.recipeId) { index, recipe in
                if index > 0 {
                    Rectangle().fill(OpenSimmerColor.outlineVariant).frame(height: 1)
                }
                HStack(spacing: 12) {
                    RecipeThumbnail(imageUrl: recipe.imageUrl, size: 40)
                        .accessibilityLabel("Recipe photo, \(recipe.name.localized)")
                    VStack(alignment: .leading, spacing: 0) {
                        Text(recipe.name.localized)
                            .font(OpenSimmerFont.titleSmall)
                            .foregroundStyle(OpenSimmerColor.onSurface)
                            .lineLimit(1)
                        Text(summary(recipe))
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    QuantityStepper(
                        quantity: Int(recipe.quantity),
                        recipeName: recipe.name.localized,
                        onDecrease: {
                            onEvent(ShoppingListDetailIntent.OnRecipeQuantityChanged(recipeId: recipe.recipeId, delta: -1))
                        },
                        onIncrease: {
                            onEvent(ShoppingListDetailIntent.OnRecipeQuantityChanged(recipeId: recipe.recipeId, delta: 1))
                        }
                    )
                }
                .padding(.vertical, 8)
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 12)
        .padding(.bottom, 8)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
    }

    private func summary(_ recipe: LinkedRecipeUi) -> String {
        let items = recipe.itemCount == 1 ? String(localized: "1 item") : String(localized: "\(Int(recipe.itemCount)) items")
        if recipe.quantity == 2 { return String(localized: "\(items) · doubled") }
        return recipe.quantity > 2 ? "\(items) · ×\(recipe.quantity)" : items
    }
}

private struct QuantityStepper: View {
    let quantity: Int
    let recipeName: String
    let onDecrease: () -> Void
    let onIncrease: () -> Void

    var body: some View {
        HStack(spacing: 0) {
            Button(action: onDecrease) {
                Image(systemName: "minus").frame(width: 44, height: 44)
            }
            .accessibilityLabel(quantity <= 1 ? "Remove \(recipeName) from this list" : "Fewer servings of \(recipeName)")
            Text("\(quantity)")
                .font(OpenSimmerFont.titleSmall)
                .frame(minWidth: 20)
                .accessibilityLabel("Quantity \(quantity)")
            Button(action: onIncrease) {
                Image(systemName: "plus").frame(width: 44, height: 44)
            }
            .accessibilityLabel("More servings of \(recipeName)")
        }
        .buttonStyle(.plain)
        .foregroundStyle(OpenSimmerColor.onSurface)
        .background(OpenSimmerColor.surface, in: Capsule())
        .overlay(Capsule().strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
    }
}

// MARK: - Sections

private struct SectionsControl: View {
    let sectionCount: Int
    let grouping: ItemGrouping
    let anyExpanded: Bool
    /// False once everything is checked; only happens when checked items stay in their sections.
    let showCheckAll: Bool
    let onEvent: (ShoppingListDetailIntent) -> Void

    var body: some View {
        HStack(spacing: 4) {
            Text(countLabel)
                .font(OpenSimmerFont.labelMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(maxWidth: .infinity, alignment: .leading)
            // Only shown while there are unchecked items, so it never needs a disabled state.
            if showCheckAll {
                Button {
                    onEvent(ShoppingListDetailIntent.OnCheckAllClicked.shared)
                } label: {
                    Label("Check all", systemImage: "checkmark.circle")
                }
            }
            Button {
                onEvent(ShoppingListDetailIntent.OnToggleAllSectionsClicked.shared)
            } label: {
                Label(
                    anyExpanded ? "Collapse all" : "Expand all",
                    systemImage: anyExpanded ? "arrow.down.right.and.arrow.up.left" : "arrow.up.left.and.arrow.down.right"
                )
            }
        }
        .buttonStyle(.plain)
        .font(OpenSimmerFont.labelLarge)
        .foregroundStyle(OpenSimmerColor.onSurface.opacity(0.8))
        .labelStyle(CompactLabelStyle())
        .padding(.leading, 16)
        .padding(.trailing, 8)
        .padding(.top, 8)
        .padding(.bottom, 8)
    }

    private var countLabel: String {
        switch grouping {
        case .ByAisle: return sectionCount == 1 ? String(localized: "1 aisle") : String(localized: "\(sectionCount) aisles")
        case .ByRecipe: return sectionCount == 1 ? String(localized: "1 section") : String(localized: "\(sectionCount) sections")
        }
    }
}

private struct CompactLabelStyle: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 6) {
            configuration.icon
            configuration.title
        }
        .padding(.horizontal, 8)
        .frame(minHeight: 44)
        .contentShape(Rectangle())
    }
}

/// One aisle or recipe as a bordered card: a tinted header row that toggles it, then its items.
private struct ItemSection: View {
    let section: ItemSectionUi
    let collapsed: Bool
    let highlightedItemId: String?
    let onEvent: (ShoppingListDetailIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            // The whole header row toggles the section, so the target is far larger than the icon.
            Button {
                onEvent(ShoppingListDetailIntent.OnSectionToggled(sectionKey: section.key))
            } label: {
                HStack(spacing: 8) {
                    Text(title)
                        .font(OpenSimmerFont.titleSmall)
                        .foregroundStyle(OpenSimmerColor.onSurface.opacity(0.8))
                    Text("\(section.items.filter { !$0.checked }.count)")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    Spacer()
                    Image(systemName: collapsed ? "chevron.down" : "chevron.up")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                .padding(.leading, 16)
                .padding(.trailing, 12)
                .frame(minHeight: 48)
                .background(OpenSimmerColor.surfaceContainerLow)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityValue(collapsed ? "Collapsed" : "Expanded")
            if !collapsed {
                ForEach(section.items, id: \.id) { item in
                    Rectangle().fill(OpenSimmerColor.outlineVariant).frame(height: 1)
                    ItemRow(
                        item: item,
                        onToggle: { onEvent(ShoppingListDetailIntent.OnItemCheckedChanged(itemId: item.id, checked: true)) },
                        onEdit: { onEvent(ShoppingListDetailIntent.OnEditItemClicked(itemId: item.id)) }
                    )
                    .id(ItemRow.scrollId(item.id))
                    .itemHighlight(item.id == highlightedItemId)
                }
            }
        }
        .background(OpenSimmerColor.surface)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
    }

    private var title: String {
        switch section.kind {
        case .Aisle, .Recipe: return section.title.localized
        case .NoAisle: return String(localized: "No aisle")
        case .AddedByHand: return String(localized: "Added by hand")
        }
    }
}

private struct ItemRow: View {
    /// Prefixed, so it can't clash with a section's key.
    static func scrollId(_ itemId: String) -> String { "item-\(itemId)" }

    let item: ShoppingItemUi
    let onToggle: () -> Void
    let onEdit: () -> Void

    var body: some View {
        HStack(alignment: .top, spacing: 4) {
            Button(action: onToggle) {
                HStack(alignment: .top, spacing: 16) {
                    OpenSimmerCheckbox(checked: item.checked, checkedColor: OpenSimmerColor.secondary)
                        .padding(.top, 1)
                    VStack(alignment: .leading, spacing: 2) {
                        // Checked items sit here only when "Move checked items to the bottom" is off.
                        itemText(item)
                            .font(OpenSimmerFont.bodyLarge)
                            .strikethrough(item.checked)
                            .foregroundStyle(item.checked ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onSurface)
                        if let note = item.note {
                            Text(note.localized)
                                .font(OpenSimmerFont.bodySmall)
                                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        }
                        if let attribution = item.attribution {
                            Attribution(text: attribution.localized)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .padding(.vertical, 12)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityValue(item.checked ? "Checked" : "Unchecked")
            Button(action: onEdit) {
                Image(systemName: "pencil")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Edit \(item.name.localized)")
        }
        .padding(.leading, 16)
        .padding(.trailing, 4)
    }
}

private extension View {
    /// Marks the row a search led to, fading out once the view model lets go of it.
    func itemHighlight(_ on: Bool) -> some View {
        background(on ? OpenSimmerColor.primaryContainer : Color.clear)
            .animation(.easeInOut(duration: 0.4), value: on)
    }
}

/// "qty **food**" for food items, plain text for note-only ones.
private func itemText(_ item: ShoppingItemUi) -> Text {
    let quantity = item.quantityText.localized
    let name = Text(item.name.localized).fontWeight(item.nameIsFood ? .semibold : .regular)
    return quantity.isEmpty ? name : Text("\(quantity) \(name)")
}

private struct Attribution: View {
    let text: String
    var muted = false

    var body: some View {
        Label(text, systemImage: "fork.knife")
            .font(OpenSimmerFont.labelMedium)
            .foregroundStyle(muted ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onTertiaryContainer)
            .labelStyle(AttributionLabelStyle())
    }
}

private struct AttributionLabelStyle: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 4) {
            configuration.icon.imageScale(.small)
            configuration.title
        }
    }
}

// MARK: - Checked items

private struct CheckedCard: View {
    static let scrollId = "checked-items"

    let items: [ShoppingItemUi]
    let expanded: Bool
    let highlightedItemId: String?
    let onEvent: (ShoppingListDetailIntent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 4) {
                Text("\(items.count) checked")
                    .font(OpenSimmerFont.titleSmall)
                    .foregroundStyle(OpenSimmerColor.onSurface.opacity(0.8))
                    .frame(maxWidth: .infinity, alignment: .leading)
                Button("Uncheck all") { onEvent(ShoppingListDetailIntent.OnUncheckAllClicked.shared) }
                    .font(OpenSimmerFont.titleSmall)
                    .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
                    .padding(.horizontal, 8)
                    .frame(minHeight: 44)
                Button {
                    onEvent(ShoppingListDetailIntent.OnDeleteCheckedClicked.shared)
                } label: {
                    Image(systemName: "trash").frame(width: 44, height: 44)
                }
                .accessibilityLabel("Delete checked items")
                Button {
                    onEvent(ShoppingListDetailIntent.OnCheckedExpandedToggled.shared)
                } label: {
                    Image(systemName: expanded ? "chevron.up" : "chevron.down").frame(width: 44, height: 44)
                }
                .accessibilityLabel(expanded ? "Hide checked items" : "Show checked items")
            }
            .buttonStyle(.plain)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            .padding(.leading, 16)
            .padding(.trailing, 4)
            .padding(.vertical, 2)
            if expanded {
                Rectangle().fill(OpenSimmerColor.outlineVariant).frame(height: 1)
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(Array(items.enumerated()), id: \.element.id) { index, item in
                        if index > 0 {
                            Rectangle().fill(OpenSimmerColor.outlineVariant).frame(height: 1)
                        }
                        Button {
                            onEvent(ShoppingListDetailIntent.OnItemCheckedChanged(itemId: item.id, checked: false))
                        } label: {
                            HStack(alignment: .top, spacing: 16) {
                                OpenSimmerCheckbox(checked: true, checkedColor: OpenSimmerColor.secondary).padding(.top, 1)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(
                                        [item.quantityText.localized, item.name.localized]
                                            .filter { !$0.isEmpty }
                                            .joined(separator: " ")
                                    )
                                    .font(OpenSimmerFont.bodyLarge)
                                    .strikethrough()
                                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                                    if let attribution = item.attribution {
                                        Attribution(text: attribution.localized, muted: true)
                                    }
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                            }
                            .padding(.vertical, 12)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityValue("Checked")
                        .id(ItemRow.scrollId(item.id))
                        .itemHighlight(item.id == highlightedItemId)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 8)
            }
        }
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
    }
}

/// The small outlined button that jumps back to the top of a long list.
private struct ScrollToTopButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: "arrow.up")
                .font(.system(size: 18, weight: .medium))
                .foregroundStyle(OpenSimmerColor.onSurface.opacity(0.8))
                .frame(width: 48, height: 48)
                .background {
                    RoundedRectangle(cornerRadius: 16)
                        .fill(OpenSimmerColor.surface)
                        .shadow(color: .black.opacity(0.12), radius: 6, y: 4)
                }
                .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Scroll to top")
    }
}

// MARK: - Previews

private func text(_ value: String) -> UiText { UiText.Dynamic(text: value) }

private func previewItem(
    _ id: String, _ quantity: String, _ name: String,
    note: String? = nil, from: String? = nil, checked: Bool = false
) -> ShoppingItemUi {
    ShoppingItemUi(
        id: id, quantityText: text(quantity), name: text(name), nameIsFood: true,
        note: note.map(text), attribution: from.map(text), checked: checked
    )
}

private func previewState(collapsed: Set<String> = [], empty: Bool = false) -> ShoppingListDetailState {
    ShoppingListDetailState(
        isLoading: false,
        isRefreshing: false,
        error: nil,
        name: text("Sunday brunch"),
        remainingCount: empty ? 0 : 12,
        checkedCount: empty ? 0 : 3,
        progress: empty ? 0 : 0.2,
        linkedRecipes: empty ? [] : [
            LinkedRecipeUi(recipeId: "r1", name: text("Shakshuka"), imageUrl: "", quantity: 1, itemCount: 6),
            LinkedRecipeUi(recipeId: "r2", name: text("Lemon ricotta pancakes"), imageUrl: "", quantity: 2, itemCount: 5),
        ],
        grouping: .ByAisle,
        sections: empty ? [] : [
            ItemSectionUi(key: "produce", kind: .Aisle, title: text("Produce"), items: [
                previewItem("1", "1", "yellow onion", note: "diced", from: "Shakshuka"),
                previewItem("2", "4", "lemons", note: "zested and juiced", from: "Lemon ricotta pancakes ×2"),
                previewItem("3", "1 pint", "strawberries"),
            ]),
            ItemSectionUi(key: "none", kind: .NoAisle, title: text(""), items: [
                previewItem("4", "2 tsp", "baking powder"),
            ]),
        ],
        collapsedSections: collapsed,
        checkedToBottom: true,
        checkedItems: empty ? [] : [previewItem("5", "1 tsp", "ground cumin", from: "Shakshuka", checked: true)],
        checkedExpanded: true,
        addText: "",
        isAdding: false,
        addSuggestions: [],
        addHighlightedId: nil,
        addSuggestionQuery: "",
        editor: nil,
        units: [],
        foodSuggestions: [],
        dialog: DetailDialog.None.shared,
        highlightedItemId: nil
    )
}

#Preview("List") {
    NavigationStack {
        ShoppingListDetailView(
            state: previewState(), addFieldFocused: false, snackbar: .constant(nil), onEvent: { _ in },
            onRefresh: {}
        )
    }
}

#Preview("Collapsed") {
    NavigationStack {
        ShoppingListDetailView(
            state: previewState(collapsed: ["produce"]), addFieldFocused: false, snackbar: .constant(nil),
            onEvent: { _ in },
            onRefresh: {}
        )
    }
}

#Preview("Empty") {
    NavigationStack {
        ShoppingListDetailView(
            state: previewState(empty: true), addFieldFocused: false, snackbar: .constant(nil), onEvent: { _ in },
            onRefresh: {}
        )
    }
}
