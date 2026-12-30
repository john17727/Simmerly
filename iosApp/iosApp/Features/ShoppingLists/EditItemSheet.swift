import SwiftUI
import Shared

/// Edits one item's quantity, unit, food and note. Mirrors
/// shoppinglists/presentation/detail/EditItemSheet.kt: choosing a food files the item under that
/// food's aisle; clearing the food field leaves a note-only item.
struct EditItemSheet: View {
    let editor: ItemEditorUi
    let units: [UnitOptionUi]
    let foodSuggestions: [FoodOptionUi]
    let onEvent: (ShoppingListDetailIntent) -> Void

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    TextField(
                        "Quantity",
                        text: Binding(
                            get: { editor.quantity },
                            set: { onEvent(ShoppingListDetailIntent.OnEditorQuantityChanged(quantity: $0)) }
                        )
                    )
                    .keyboardType(.decimalPad)
                    Picker(
                        "Unit",
                        selection: Binding(
                            get: { editor.unitId },
                            set: { onEvent(ShoppingListDetailIntent.OnEditorUnitSelected(unitId: $0)) }
                        )
                    ) {
                        Text("No unit").tag(String?.none)
                        ForEach(units, id: \.id) { unit in
                            Text(unit.name.localized).tag(Optional(unit.id))
                        }
                    }
                }
                Section {
                    TextField(
                        "Search foods",
                        text: Binding(
                            get: { editor.foodQuery },
                            set: { onEvent(ShoppingListDetailIntent.OnEditorFoodQueryChanged(query: $0)) }
                        )
                    )
                    .textInputAutocapitalization(.never)
                    ForEach(foodSuggestions, id: \.id) { food in
                        Button {
                            onEvent(ShoppingListDetailIntent.OnEditorFoodSelected(food: food))
                        } label: {
                            HStack {
                                Text(food.name.localized).foregroundStyle(OpenSimmerColor.onSurface)
                                Spacer()
                                Text(food.aisle?.localized ?? String(localized: "No aisle"))
                                    .font(OpenSimmerFont.bodySmall)
                                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            }
                        }
                    }
                } header: {
                    Text("Food")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                } footer: {
                    Text("Foods put the item in their aisle. Leave empty for a plain note.")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                Section(themed: editor.food == nil ? "Item" : "Note") {
                    TextField(
                        editor.food == nil ? "Item" : "Note",
                        text: Binding(
                            get: { editor.note },
                            set: { onEvent(ShoppingListDetailIntent.OnEditorNoteChanged(note: $0)) }
                        )
                    )
                    .textInputAutocapitalization(.sentences)
                }
                Section {
                    Button("Delete item", role: .destructive) {
                        onEvent(ShoppingListDetailIntent.OnEditorDeleteClicked.shared)
                    }
                    .foregroundStyle(OpenSimmerColor.error)
                }
            }
            .navigationTitle("Edit item")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { onEvent(ShoppingListDetailIntent.OnEditorDismissed.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    if editor.isSaving {
                        ProgressView()
                    } else {
                        Button("Save") { onEvent(ShoppingListDetailIntent.OnEditorSaveClicked.shared) }
                            .disabled(editor.food == nil && editor.note.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}

// MARK: - Previews

#Preview("Food item") {
    EditItemSheet(
        editor: ItemEditorUi(
            itemId: "1", quantity: "2", unitId: "cup", foodQuery: "milk",
            food: FoodOptionUi(id: "milk", name: UiText.Dynamic(text: "milk"), aisle: UiText.Dynamic(text: "Dairy")),
            note: "oat", isSaving: false
        ),
        units: [UnitOptionUi(id: "cup", name: UiText.Dynamic(text: "cup"))],
        foodSuggestions: [],
        onEvent: { _ in }
    )
}

#Preview("Note only") {
    EditItemSheet(
        editor: ItemEditorUi(
            itemId: "1", quantity: "1", unitId: nil, foodQuery: "", food: nil,
            note: "Paper napkins", isSaving: false
        ),
        units: [],
        foodSuggestions: [],
        onEvent: { _ in }
    )
}
