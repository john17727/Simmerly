import Shared
import SwiftUI

/// One ingredient's amount, unit, food and note, with how the recipe will show it. Unit and food
/// pickers push inside the sheet and can make new ones, which reach the server on Save.
struct EditIngredientSheet: View {
    let editor: IngredientEditor
    let state: RecipeEditState
    /// Substitutions take one row each where there's room.
    let wide: Bool
    let onEvent: (RecipeEditIntent) -> Void

    private enum Page: Hashable { case unit, food, substitute(Int) }
    @State private var path: [Page] = []

    var body: some View {
        NavigationStack(path: $path) {
            ThemedForm {
                Section {
                    LabeledContent("Amount") {
                        TextField("None", text: Binding(
                            get: { editor.quantity },
                            set: { onEvent(RecipeEditIntent.EditingQuantityChanged(text: $0)) }
                        ))
                        // Not the decimal pad: amounts can be typed as 1/2.
                        .keyboardType(.numbersAndPunctuation)
                        .autocorrectionDisabled()
                        .submitLabel(.done)
                        .multilineTextAlignment(.trailing)
                    }
                    pickerRow("Unit", value: editor.unit?.name ?? String(localized: "No unit")) {
                        onEvent(RecipeEditIntent.LoadUnits.shared)
                        path.append(.unit)
                    }
                    pickerRow("Ingredient", value: editor.food?.name ?? String(localized: "Pick or create a food")) {
                        onEvent(RecipeEditIntent.FoodQueryChanged(query: editor.food?.name ?? String(editor.importedText.prefix(40))))
                        path.append(.food)
                    }
                } header: {
                    if !editor.importedText.isEmpty {
                        Text("Imported as “\(editor.importedText)”")
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            .textCase(nil)
                    }
                } footer: {
                    Text("Linked to a food, it groups on shopping lists and works with ingredient filters.")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                Section {
                    TextField("Note", text: Binding(
                        get: { editor.note },
                        set: { onEvent(RecipeEditIntent.EditingNoteChanged(text: $0)) }
                    ), axis: .vertical)
                } footer: {
                    Text(verbatim: String(localized: "Markdown works here, like **bold** or [a link](url)."))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
                if editor.takesSubstitutions {
                    SubstitutionsSection(
                        substitutions: editor.substitutions,
                        wide: wide,
                        onAdd: { onEvent(RecipeEditIntent.EditingSubstitutionAdded.shared) },
                        onPickFood: { index, food in
                            onEvent(RecipeEditIntent.FoodQueryChanged(query: food?.name ?? ""))
                            path.append(.substitute(index))
                        },
                        onNote: { onEvent(RecipeEditIntent.EditingSubstitutionNoteChanged(index: Int32($0), text: $1)) },
                        onRemove: { onEvent(RecipeEditIntent.EditingSubstitutionRemoved(index: Int32($0))) }
                    )
                }
                Section(themed: "Shows as") {
                    MarkdownText(markdown: editor.showsAs.isEmpty ? "–" : editor.showsAs)
                        .font(OpenSimmerFont.bodyLarge)
                }
                if !editor.isNew {
                    Section {
                        Button("Delete ingredient", role: .destructive) { onEvent(RecipeEditIntent.DeleteIngredient.shared) }
                            .foregroundStyle(OpenSimmerColor.error)
                    }
                }
            }
            .navigationTitle(editor.isNew ? "Add ingredient" : "Edit ingredient")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { onEvent(RecipeEditIntent.CloseIngredient.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { onEvent(RecipeEditIntent.CommitIngredient.shared) }
                        .disabled(!editor.canCommit)
                }
            }
            .navigationDestination(for: Page.self) { page in
                switch page {
                case .unit: UnitPicker(editor: editor, state: state, onEvent: onEvent, onPicked: { path = [] })
                case .food: FoodPicker(editor: editor, state: state, onEvent: onEvent, onPicked: { path = [] })
                case .substitute(let index):
                    SubstitutePicker(editor: editor, index: index, state: state, onEvent: onEvent, onPicked: { path = [] })
                }
            }
        }
    }

    private func pickerRow(_ label: LocalizedStringKey, value: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack {
                Text(label).foregroundStyle(OpenSimmerColor.onSurface)
                Spacer()
                Text(value).foregroundStyle(OpenSimmerColor.onSurfaceVariant).multilineTextAlignment(.trailing)
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(OpenSimmerColor.outline)
                    .accessibilityHidden(true)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

private struct UnitPicker: View {
    let editor: IngredientEditor
    let state: RecipeEditState
    let onEvent: (RecipeEditIntent) -> Void
    let onPicked: () -> Void
    @State private var query = ""

    var body: some View {
        let name = query.trimmingCharacters(in: .whitespacesAndNewlines)
        ThemedList {
            PickRow(label: String(localized: "No unit"), detail: String(localized: "For things you count, like 2 lemons"), selected: editor.unit == nil) {
                onEvent(RecipeEditIntent.EditingUnitPicked(unit: nil))
                onPicked()
            }
            ForEach(state.unitRows(query: query), id: \.name) { unit in
                PickRow(
                    label: unit.name,
                    detail: unit.abbreviation == unit.name ? "" : unit.abbreviation,
                    selected: editor.unit?.name == unit.name
                ) {
                    onEvent(RecipeEditIntent.EditingUnitPicked(unit: unit))
                    onPicked()
                }
            }
            if state.canCreateUnit(name: name) {
                CreateRow(name: name, note: "Adds a unit for everyone on your server") {
                    onEvent(RecipeEditIntent.EditingUnitCreated(name: name))
                    onPicked()
                }
            }
        }
        .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: "Search units")
        .autocorrectionDisabled()
        .textInputAutocapitalization(.never)
        .navigationTitle("Unit")
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct FoodPicker: View {
    let editor: IngredientEditor
    let state: RecipeEditState
    let onEvent: (RecipeEditIntent) -> Void
    let onPicked: () -> Void

    var body: some View {
        let name = state.foodQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        ThemedList {
            if state.isSearchingFoods && state.foodResults.isEmpty {
                ProgressView().frame(maxWidth: .infinity)
            }
            ForEach(state.foodResults, id: \.name) { food in
                PickRow(label: food.name, detail: "", selected: editor.food?.name == food.name) {
                    onEvent(RecipeEditIntent.EditingFoodPicked(food: food))
                    onPicked()
                }
            }
            if state.canCreateFood(name: name) && !state.isSearchingFoods {
                CreateRow(name: name, note: "Adds a food for everyone on your server") {
                    onEvent(RecipeEditIntent.EditingFoodCreated(name: name))
                    onPicked()
                }
            }
        }
        .searchable(
            text: Binding(
                get: { state.foodQuery },
                set: { if $0 != state.foodQuery { onEvent(RecipeEditIntent.FoodQueryChanged(query: $0)) } }
            ),
            placement: .navigationBarDrawer(displayMode: .always),
            prompt: "Search foods"
        )
        .autocorrectionDisabled()
        .textInputAutocapitalization(.never)
        .navigationTitle("Ingredient")
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// Foods for a substitution. Mealie doesn't create one here; a food it doesn't have goes in the note.
private struct SubstitutePicker: View {
    let editor: IngredientEditor
    let index: Int
    let state: RecipeEditState
    let onEvent: (RecipeEditIntent) -> Void
    let onPicked: () -> Void

    var body: some View {
        let substitutions = editor.substitutions
        let picked = index < substitutions.count ? substitutions[index].food : nil
        let foods = state.substituteFoods(index: Int32(index))
        ThemedList {
            PickRow(label: String(localized: "No food, just the note"), detail: "", selected: picked == nil) { pick(nil) }
            if state.isSearchingFoods && foods.isEmpty {
                ProgressView().frame(maxWidth: .infinity)
            }
            ForEach(foods, id: \.name) { food in
                PickRow(label: food.name, detail: "", selected: food.isSame(other: picked)) { pick(food) }
            }
        }
        .searchable(
            text: Binding(
                get: { state.foodQuery },
                set: { if $0 != state.foodQuery { onEvent(RecipeEditIntent.FoodQueryChanged(query: $0)) } }
            ),
            placement: .navigationBarDrawer(displayMode: .always),
            prompt: "Search foods"
        )
        .autocorrectionDisabled()
        .textInputAutocapitalization(.never)
        .navigationTitle("Substitute food")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func pick(_ food: EditFood?) {
        onEvent(RecipeEditIntent.EditingSubstitutionFoodPicked(index: Int32(index), food: food))
        onPicked()
    }
}

struct PickRow: View {
    let label: String
    let detail: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(label).foregroundStyle(OpenSimmerColor.onSurface)
                    if !detail.isEmpty {
                        Text(detail).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
                Spacer()
                if selected { Image(systemName: "checkmark").foregroundStyle(OpenSimmerColor.primary) }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

struct CreateRow: View {
    let name: String
    let note: LocalizedStringKey
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Label {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Create “\(name)”")
                    Text(note).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                }
            } icon: {
                Image(systemName: "plus.circle")
            }
        }
        .tint(OpenSimmerColor.primary)
    }
}
