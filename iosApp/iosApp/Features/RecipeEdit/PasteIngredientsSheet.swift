import Shared
import SwiftUI

/// Paste a list of ingredients; the server splits each line, and checking them pushes over this so
/// Back returns to the text.
struct PasteIngredientsSheet: View {
    let state: RecipeEditState
    let wide: Bool
    let onEvent: (RecipeEditIntent) -> Void
    let onClose: () -> Void
    @State private var text = ""
    @FocusState private var focused: Bool

    var body: some View {
        let lines = text.split(whereSeparator: \.isNewline)
            .filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }.count
        NavigationStack {
            ThemedForm {
                Section {
                    TextField("2 cups flour", text: $text, axis: .vertical)
                        .lineLimit(8...)
                        .focused($focused)
                } header: {
                    Text("One per line. Your server splits each into amount, unit and food, and you check them before they’re added.")
                        .textCase(nil)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            }
            .navigationTitle("Paste ingredients")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", action: onClose) }
                ToolbarItem(placement: .confirmationAction) {
                    Button(lines == 1 ? "Read 1 line" : "Read \(lines) lines") {
                        focused = false
                        onEvent(CheckIntent.ReadPasted(text: text, openFirst: wide))
                    }
                    .disabled(lines == 0 || state.isOffline)
                }
            }
            .navigationDestination(isPresented: Binding(
                get: { state.check != nil },
                set: { if !$0 && state.check != nil { onEvent(CheckIntent.Close.shared) } }
            )) {
                Lasting(state.check) { check in
                    CheckIngredientsView(state: state, check: check, wide: wide, onEvent: onEvent, onDone: onClose)
                }
            }
            .onAppear { focused = text.isEmpty && state.check == nil }
        }
    }
}
