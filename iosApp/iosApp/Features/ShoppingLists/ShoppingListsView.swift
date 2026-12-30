import SwiftUI
import Shared

/// Mirrors shoppinglists/presentation/list/ShoppingListsScreen.kt: the large "Shopping lists"
/// title (which collapses into the bar on scroll natively), Mine / Household chips and list cards.
/// Search and "New list" live in the tab view's bottom accessory (`ShoppingListsAccessory`).
struct ShoppingListsView: View {
    let state: ShoppingListsState
    /// The list open beside this one, on iPad.
    var selectedListId: String?
    let onEvent: (ShoppingListsIntent) -> Void
    /// Pull-to-refresh; SwiftUI keeps its spinner up until this returns.
    let onRefresh: () async -> Void

    /// The name being typed into the create or rename alert.
    @State private var nameDraft = ""

    var body: some View {
        content
            .navigationTitle("Shopping lists")
            .alert(dialogTitle, isPresented: nameDialogPresented) {
                TextField("List name", text: $nameDraft)
                    .textInputAutocapitalization(.sentences)
                Button(dialogConfirmLabel) { confirmNameDialog() }
                    .disabled(nameDraft.trimmingCharacters(in: .whitespaces).isEmpty)
                Button("Cancel", role: .cancel) { onEvent(ShoppingListsIntent.OnDialogDismissed.shared) }
            }
            // Seeds the name field each time a create or rename dialog opens.
            .onChange(of: nameDialogSeed) { _, seed in nameDraft = seed ?? "" }
            .alert(deleteTitle, isPresented: deleteDialogPresented) {
                Button("Delete", role: .destructive) { onEvent(ShoppingListsIntent.OnDeleteConfirmed.shared) }
                Button("Cancel", role: .cancel) { onEvent(ShoppingListsIntent.OnDialogDismissed.shared) }
            } message: {
                Text("The list and all of its items will be removed for everyone in your household.")
            }
    }

    @ViewBuilder
    private var content: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                filterChips
                if state.allLists == nil, let error = state.error {
                    ContentUnavailableView {
                        EmptyStateLabel(Text(error.localized), systemImage: "cart")
                    } actions: {
                        Button("Try again") { onEvent(ShoppingListsIntent.OnRefresh.shared) }
                    }
                    .padding(.top, 48)
                } else if state.allLists == nil {
                    VStack(spacing: 8) {
                        ForEach(0..<3, id: \.self) { _ in ShoppingListCardSkeleton() }
                    }
                } else if state.lists.isEmpty {
                    ContentUnavailableView {
                        EmptyStateLabel(Text(emptyTitle), systemImage: "cart")
                    } description: {
                        emptyDescription?.foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                        .padding(.top, 48)
                } else {
                    LazyVStack(spacing: 8) {
                        ForEach(state.lists, id: \.id) { list in
                            ShoppingListCard(
                                list: list,
                                selected: list.id == selectedListId,
                                onTap: { onEvent(ShoppingListsIntent.OnListClicked(listId: list.id)) },
                                onRename: { onEvent(ShoppingListsIntent.OnRenameClicked(listId: list.id)) },
                                onDelete: { onEvent(ShoppingListsIntent.OnDeleteClicked(listId: list.id)) }
                            )
                        }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 16)
        }
        .background(OpenSimmerColor.surface.ignoresSafeArea())
        .refreshable { await onRefresh() }
    }

    private var filterChips: some View {
        HStack(spacing: 8) {
            ForEach([ListFilter.Mine, ListFilter.Household], id: \.self) { filter in
                FilterChipButton(
                    title: filter == .Mine ? String(localized: "Mine") : String(localized: "Household"),
                    isSelected: state.filter == filter,
                    action: {
                        if state.filter != filter { AppHaptics.tick() }
                        onEvent(ShoppingListsIntent.OnFilterSelected(filter: filter))
                    }
                )
            }
        }
        .padding(.top, 4)
    }

    // MARK: - Empty state

    private var emptyTitle: String {
        if !state.query.trimmingCharacters(in: .whitespaces).isEmpty {
            return String(localized: "No lists match “\(state.query.trimmingCharacters(in: .whitespaces))”")
        }
        return state.filter == .Mine
            ? String(localized: "You have no shopping lists yet")
            : String(localized: "Your household has no shopping lists yet")
    }

    private var emptyDescription: Text? {
        state.query.isEmpty ? Text("Start one with New list, then add items by hand.") : nil
    }

    // MARK: - Dialogs

    private var dialogTitle: String {
        switch state.dialog.sealedType() {
        case .rename: return String(localized: "Rename list")
        default: return String(localized: "New list")
        }
    }

    private var dialogConfirmLabel: String {
        switch state.dialog.sealedType() {
        case .rename: return String(localized: "Save")
        default: return String(localized: "Create")
        }
    }

    /// The name field's starting text while a create or rename dialog is open, `nil` otherwise.
    private var nameDialogSeed: String? {
        switch state.dialog.sealedType() {
        case .create: return ""
        case .rename(let renameBox): let rename = renameBox.value; return rename.currentName
        default: return nil
        }
    }

    private var nameDialogPresented: Binding<Bool> {
        Binding(
            get: {
                switch state.dialog.sealedType() {
                case .create, .rename: return true
                default: return false
                }
            },
            set: { isPresented in
                if !isPresented { onEvent(ShoppingListsIntent.OnDialogDismissed.shared) }
            }
        )
    }

    private var deleteDialogPresented: Binding<Bool> {
        Binding(
            get: {
                if case .confirmDelete = state.dialog.sealedType() { return true }
                return false
            },
            set: { isPresented in
                if !isPresented { onEvent(ShoppingListsIntent.OnDialogDismissed.shared) }
            }
        )
    }

    private var deleteTitle: String {
        if case .confirmDelete(let dialogBox) = state.dialog.sealedType() {
            let dialog = dialogBox.value
            return String(localized: "Delete “\(dialog.name.localized)”?")
        }
        return ""
    }

    private func confirmNameDialog() {
        let name = nameDraft
        switch state.dialog.sealedType() {
        case .rename: onEvent(ShoppingListsIntent.OnRenameConfirmed(name: name))
        default: onEvent(ShoppingListsIntent.OnCreateConfirmed(name: name))
        }
    }
}

/// A Material-style filter chip: tonal coral with a check when selected, outlined otherwise.
struct FilterChipButton: View {
    let title: String
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if isSelected {
                    Image(systemName: "checkmark").font(.system(size: 13, weight: .semibold))
                }
                Text(title).font(OpenSimmerFont.labelLarge)
            }
            .padding(.leading, isSelected ? 8 : 16)
            .padding(.trailing, 16)
            .frame(minHeight: 32)
            .foregroundStyle(isSelected ? OpenSimmerColor.onPrimaryContainer : OpenSimmerColor.onSurfaceVariant)
            .background(
                isSelected ? OpenSimmerColor.primaryContainer : OpenSimmerColor.surface,
                in: RoundedRectangle(cornerRadius: 8)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 8)
                    .strokeBorder(isSelected ? Color.clear : OpenSimmerColor.outline, lineWidth: 1)
            )
            .contentShape(Rectangle())
            .frame(minHeight: 44)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

// MARK: - Previews

@MainActor private let previewLists: [ShoppingListCardUi] = {
    func text(_ value: String) -> UiText { UiText.Dynamic(text: value) }
    let recipe = RecipeThumbUi(recipeId: "r1", name: text("Beef and broccoli"), imageUrl: "")
    return [
        ShoppingListCardUi(
            id: "1", name: text("Tonight's dinner"), ownerId: "u", itemCount: 11, checkedCount: 1,
            progress: 1 / 11, footer: ListCardFooterUi.OneRecipe(recipe: recipe, itemCount: 11, quantity: 1)
        ),
        ShoppingListCardUi(
            id: "2", name: text("Week of Oct 26"), ownerId: "u", itemCount: 34, checkedCount: 0,
            progress: 0,
            footer: ListCardFooterUi.SeveralRecipes(
                recipes: [recipe, recipe, recipe], recipeCount: 4,
                recipeNames: ["Beef and broccoli", "Shakshuka", "Pad see ew", "Miso salmon"].map(text)
            )
        ),
        ShoppingListCardUi(
            id: "3", name: text("Costco run"), ownerId: "u", itemCount: 9, checkedCount: 6, progress: 6 / 9,
            footer: ListCardFooterUi.AddedByHand(
                itemNames: ["Paper towels", "olive oil", "coffee beans"].map(text), itemCount: 9
            )
        ),
        ShoppingListCardUi(
            id: "4", name: text("Sunday brunch"), ownerId: "u", itemCount: 15, checkedCount: 3, progress: 0.2,
            footer: ListCardFooterUi.RecipesAndExtras(
                recipes: [recipe, recipe], recipeCount: 2,
                recipeNames: ["Shakshuka", "Lemon ricotta pancakes"].map(text),
                fromRecipesCount: 10, byHandCount: 5
            )
        ),
    ]
}()

private func previewState(lists: [ShoppingListCardUi]?) -> ShoppingListsState {
    ShoppingListsState(
        allLists: lists,
        currentUserId: "u",
        filter: .Mine,
        isSearching: false,
        query: "",
        isLoading: false,
        error: nil,
        dialog: ListDialog.None.shared,
        lists: lists ?? []
    )
}

#Preview("Lists") {
    NavigationStack {
        ShoppingListsView(state: previewState(lists: previewLists), onEvent: { _ in }, onRefresh: {})
    }
}

#Preview("Empty") {
    NavigationStack {
        ShoppingListsView(state: previewState(lists: []), onEvent: { _ in }, onRefresh: {})
    }
}

#Preview("Loading") {
    NavigationStack {
        ShoppingListsView(state: previewState(lists: nil), onEvent: { _ in }, onRefresh: {})
    }
}
