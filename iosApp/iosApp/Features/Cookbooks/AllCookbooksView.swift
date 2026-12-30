import Shared
import SwiftUI

/// All cookbooks (AllCookbooksScreen.kt): the user's household's in their order, New cookbook,
/// then other households'. Reorder drags rows into a new order for everyone in the household.
struct AllCookbooksView: View {
    let state: CookbooksState
    let onEvent: (CookbooksIntent) -> Void
    var startReordering = false
    let onOpen: (String) -> Void
    let onNewCookbook: () -> Void

    var body: some View {
        ThemedList(surface: .screen) {
            Section {
                if state.mine.isEmpty && state.loaded {
                    Text("None yet. Pick filters on Recipes, then tap Save to make one.")
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                ForEach(state.mine, id: \.id) { cookbook in
                    Button { onOpen(cookbook.id) } label: { CookbookRow(cookbook: cookbook) }
                        .disabled(state.isReordering)
                }
                .onMove { from, to in
                    guard let index = from.first else { return }
                    let cookbook = state.mine[index]
                    // `to` counts the row's old place; OnMove wants how many places it moves.
                    let by = to > index ? to - index - 1 : to - index
                    onEvent(CookbooksIntent.OnMove(id: cookbook.id, by: Int32(by)))
                }
                if !state.isReordering {
                    Button("New cookbook", systemImage: "plus", action: onNewCookbook)
                        .foregroundStyle(OpenSimmerColor.primary)
                }
            } header: {
                Text("Your household")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            } footer: {
                Text(state.isReordering
                    ? "Drag them into order. The shelf on Recipes follows this order for everyone in your household."
                    : "Saved filters that fill themselves. New recipes that match show up on their own.")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            if !state.isReordering && !state.others.isEmpty {
                Section(themed: "Other households") {
                    ForEach(state.others, id: \.id) { cookbook in
                        Button { onOpen(cookbook.id) } label: { CookbookRow(cookbook: cookbook) }
                    }
                }
            }
        }
        .environment(\.editMode, .constant(state.isReordering ? .active : .inactive))
        .animation(.default, value: state.isReordering)
        .refreshable { onEvent(CookbooksIntent.OnRefresh.shared) }
        .navigationTitle("Cookbooks")
        .toolbar {
            if state.isReordering {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", systemImage: "checkmark") { onEvent(CookbooksIntent.OnDoneReorder.shared) }
                }
            } else if state.mine.count > 1 {
                ToolbarItem(placement: .primaryAction) {
                    Button("Reorder") { onEvent(CookbooksIntent.OnStartReorder.shared) }
                }
            }
        }
        .task {
            if startReordering && !state.isReordering { onEvent(CookbooksIntent.OnStartReorder.shared) }
        }
    }
}
