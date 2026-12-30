import Shared
import SwiftUI

/// The sidebar (LibraryList.kt and RecipeLibraryScreen.kt's side pane): All recipes and the cookbooks,
/// with Filters, a picker or Shortcuts pushed over them. Picks change the list beside it at once,
/// so there's no Show button.
struct LibrarySidebar: View {
    @Bindable var library: LibraryModel
    let cookbooks: CookbooksModel

    var body: some View {
        NavigationStack(path: $library.panes) {
            LibraryList(
                cookbooks: cookbooks.state,
                selection: library.selection,
                libraryCount: library.all.state.libraryCount,
                onSelect: library.select,
                onEvent: cookbooks.send,
                onNewCookbook: library.newCookbook
            )
            .navigationDestination(for: LibraryPane.self) { pane in
                let list = library.list
                let editing = library.editing != nil
                switch pane {
                case .filters:
                    LibraryFiltersPane(library: library)
                case .picker(let group):
                    OrganizerPicker(group: group, state: list.state, onEvent: list.send, recordUse: !editing)
                case .shortcuts:
                    ShortcutsList(state: list.state, onEvent: list.send)
                }
            }
        }
        // Leaving Filters while changing a cookbook's filters ends the change, as Cancel does.
        .onChange(of: library.panes) { _, panes in
            if library.editing != nil && !panes.contains(.filters) { library.stopEditing() }
        }
    }
}

/// Filters in the sidebar: for All recipes, a cookbook (narrowed for this user only), or a
/// cookbook's own filters, with Save cookbook.
private struct LibraryFiltersPane: View {
    let library: LibraryModel

    var body: some View {
        let list = library.list
        let editing = library.editing != nil
        let cookbook = library.cookbook
        let filters = list.state.filters
        FiltersBody(
            state: list.state,
            onEvent: list.send,
            onOpenPicker: { group in
                if group == .Foods && list.state.offline { list.ingredientsOffline() } else { library.panes.append(.picker(group)) }
            },
            onOpenShortcuts: { library.panes.append(.shortcuts) },
            showsShortcuts: !editing,
            recordUse: !editing,
            note: cookbook.map { book in
                editing
                    ? String(localized: "Saving changes \(book.name) for everyone in your household.")
                    : String(localized: "These narrow \(book.name) for you only. The cookbook itself doesn’t change.")
            }
        )
        .navigationTitle(editing ? "Change filters" : "Filters")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if !filters.isEmpty {
                ToolbarItem(placement: .primaryAction) {
                    Button("Clear all") { list.send(RecipeListIntent.OnClearFilters.shared) }
                }
            }
        }
        .safeAreaInset(edge: .bottom) {
            if editing, let cookbook, let book = library.book {
                VStack(spacing: 8) {
                    Text(cookbookCountText(cookbook: cookbook, state: list.state, editing: true))
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    HStack {
                        Button("Cancel") { library.stopEditing() }
                            .outlinedButton()
                        Spacer()
                        Button("Save cookbook") { book.send(CookbookIntent.OnSaveFilters(filters: filters)) }
                            .glassFilledButton()
                            .disabled(filters.isEmpty || filters.sameAs(other: cookbook.filters) || book.state.isSaving)
                    }
                }
                .padding(16)
                .background(OpenSimmerColor.surfaceContainerLow)
            }
        }
    }
}

/// All recipes, then the household's cookbooks and other households'. Reorder drags the
/// household's own into the order everyone in it sees.
private struct LibraryList: View {
    let cookbooks: CookbooksState
    let selection: String?
    let libraryCount: Int32?
    let onSelect: (String?) -> Void
    let onEvent: (CookbooksIntent) -> Void
    let onNewCookbook: () -> Void

    /// List selection needs a value for All recipes too.
    private static let allRecipes = "\u{0}all"

    var body: some View {
        Group {
            if cookbooks.isReordering {
                reorderList
            } else {
                List(selection: Binding(
                    get: { selection ?? Self.allRecipes },
                    set: { onSelect($0 == Self.allRecipes ? nil : $0) }
                )) {
                    let selected = selection == nil
                    LibraryRow(
                        title: String(localized: "All recipes"),
                        meta: CookbookText.shared.recipeCount(count: libraryCount).localized
                    ) {
                        Image(systemName: "book.fill")
                            .font(.system(size: 20))
                            .foregroundStyle(selected ? OpenSimmerColor.onPrimaryContainer : OpenSimmerColor.onSurfaceVariant)
                            .frame(width: 44, height: 44)
                            .background(selected ? OpenSimmerColor.primaryContainer : OpenSimmerColor.surfaceContainerHigh, in: RoundedRectangle(cornerRadius: 10))
                    }
                    .tag(Self.allRecipes)
                    Section(themed: "Your household") {
                        if cookbooks.loaded && cookbooks.mine.isEmpty {
                            Text("None yet. Pick filters, then Save as cookbook to make one.")
                                .font(OpenSimmerFont.bodySmall)
                                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                                .selectionDisabled()
                        }
                        ForEach(cookbooks.mine, id: \.id) { cookbook in
                            CookbookLibraryRow(cookbook: cookbook).tag(cookbook.id)
                        }
                    }
                    if !cookbooks.others.isEmpty {
                        Section(themed: "Other households") {
                            ForEach(cookbooks.others, id: \.id) { cookbook in
                                CookbookLibraryRow(cookbook: cookbook).tag(cookbook.id)
                            }
                        }
                    }
                }
                // The selected row's highlight is drawn in the tint.
                .tint(OpenSimmerColor.secondaryContainer)
            }
        }
        .listStyle(.sidebar)
        .themedListBackground(.sheet)
        .navigationTitle("Recipes")
        .toolbar {
            if cookbooks.isReordering {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", systemImage: "checkmark") { onEvent(CookbooksIntent.OnDoneReorder.shared) }
                }
            } else {
                ToolbarItemGroup(placement: .primaryAction) {
                    if cookbooks.mine.count > 1 {
                        Button("Reorder cookbooks", systemImage: "arrow.up.arrow.down") {
                            onEvent(CookbooksIntent.OnStartReorder.shared)
                        }
                    }
                    Button("New cookbook", systemImage: "plus", action: onNewCookbook)
                }
            }
        }
    }

    private var reorderList: some View {
        List {
            Section {
                ForEach(cookbooks.mine, id: \.id) { cookbook in
                    CookbookLibraryRow(cookbook: cookbook)
                }
                .onMove { from, to in
                    guard let index = from.first else { return }
                    let by = to > index ? to - index - 1 : to - index
                    onEvent(CookbooksIntent.OnMove(id: cookbooks.mine[index].id, by: Int32(by)))
                }
            } header: {
                Text("Your household")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            } footer: {
                Text("Drag them into order. Everyone in your household sees this order.")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
        }
        .environment(\.editMode, .constant(.active))
    }
}

private struct CookbookLibraryRow: View {
    let cookbook: Cookbook

    var body: some View {
        LibraryRow(
            title: cookbook.name,
            meta: CookbookText.shared.meta(cookbook: cookbook, withHousehold: !cookbook.isMine).localized,
            isNew: cookbook.isNew,
            isPublic: cookbook.public
        ) {
            CookbookCover(cookbook: cookbook, gap: 1).frame(width: 44, height: 44)
        }
    }
}

/// Cover, name with an optional New tag, and its count.
private struct LibraryRow<Cover: View>: View {
    let title: String
    let meta: String
    var isNew = false
    var isPublic = false
    @ViewBuilder let cover: () -> Cover

    var body: some View {
        HStack(spacing: 12) {
            cover()
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(title)
                        .font(OpenSimmerFont.bodyLarge)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                        .lineLimit(1)
                    if isNew {
                        Text("New")
                            .font(OpenSimmerFont.labelSmall)
                            .foregroundStyle(OpenSimmerColor.onPrimary)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(OpenSimmerColor.primary, in: RoundedRectangle(cornerRadius: 4))
                    }
                }
                HStack(spacing: 6) {
                    if !meta.isEmpty { Text(meta) }
                    if isPublic {
                        HStack(spacing: 2) {
                            Image(systemName: "globe")
                            Text("Public")
                        }
                        .foregroundStyle(OpenSimmerColor.tertiary)
                    }
                }
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .font(OpenSimmerFont.bodySmall)
                .lineLimit(1)
            }
        }
        .padding(.vertical, 2)
    }
}
