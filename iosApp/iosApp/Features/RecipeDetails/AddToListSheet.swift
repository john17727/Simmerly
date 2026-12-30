import SwiftUI
import Shared

/// The "Add to shopping list" flow: choose a list (or name a new one), then pick which
/// ingredients to add and for how many servings. Mirrors
/// recipes/presentation/details/AddToListSheet.kt; the step order and back navigation live in
/// `RecipeDetailsViewModel`, so this only renders `AddToListState` and sends intents.
struct AddToListSheet: View {
    let sheet: AddToListState
    let recipeTitle: String
    let ingredients: [IngredientUi]
    let onEvent: (RecipeDetailsIntent) -> Void

    /// Follows the step: the ingredient list wants the full height (Android fills 90% there),
    /// while choosing a list or naming one fits the medium detent.
    @State private var detent: PresentationDetent = .medium

    var body: some View {
        NavigationStack {
            Group {
                switch sheet.step {
                case .ChooseList: chooseList
                case .NewListName: newListName
                case .PickIngredients: pickIngredients
                }
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    if sheet.step == .ChooseList {
                        Button("Cancel") { onEvent(RecipeDetailsIntent.DismissAddToList.shared) }
                    } else {
                        Button("Back", systemImage: "chevron.backward") {
                            onEvent(RecipeDetailsIntent.AddToListBack.shared)
                        }
                    }
                }
                if sheet.step == .NewListName {
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Next") { onEvent(RecipeDetailsIntent.AddToListNameConfirmed.shared) }
                            .disabled(sheet.newListName.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                }
            }
        }
        .disabled(sheet.isSubmitting)
        .interactiveDismissDisabled(sheet.isSubmitting)
        .presentationDetents([.medium, .large], selection: $detent)
        .onChange(of: sheet.step) { _, step in
            detent = step == .PickIngredients ? .large : .medium
        }
        .tint(OpenSimmerColor.primary)
    }

    private var title: LocalizedStringKey {
        switch sheet.step {
        case .ChooseList: "Add to shopping list"
        case .NewListName: "New list"
        case .PickIngredients: "Add ingredients"
        }
    }

    // MARK: Choose list

    private var chooseList: some View {
        ThemedForm {
            Section {
                Picker(
                    "Lists",
                    selection: Binding(
                        get: { sheet.filter },
                        set: { onEvent(RecipeDetailsIntent.AddToListFilterChanged(filter: $0)) }
                    ).tickOnChange()
                ) {
                    Text("Mine").tag(ListFilter.Mine)
                    Text("Household").tag(ListFilter.Household)
                }
                .pickerStyle(.segmented)
            } footer: {
                Text("For \(recipeTitle)")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }

            Section {
                Button {
                    onEvent(RecipeDetailsIntent.AddToListNewListClicked.shared)
                } label: {
                    Label("New list", systemImage: "plus")
                }

                if let lists = sheet.lists {
                    ForEach(lists, id: \.id) { list in
                        Button {
                            onEvent(RecipeDetailsIntent.AddToListListChosen(listId: list.id))
                        } label: {
                            listRow(list)
                        }
                    }
                } else {
                    ProgressView().frame(maxWidth: .infinity)
                }
            }
        }
    }

    private func listRow(_ list: AddToListRowUi) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(list.name)
                    .foregroundStyle(OpenSimmerColor.onSurface)
                Text(list.alreadyHasRecipe ? String(localized: "Already has this recipe") : itemCountText(list.itemCount))
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            Spacer()
            Image(systemName: "chevron.right")
                .font(.footnote)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
    }

    private func itemCountText(_ count: Int32) -> String {
        count == 1 ? String(localized: "1 item") : String(localized: "\(Int(count)) items")
    }

    // MARK: New list

    private var newListName: some View {
        ThemedForm {
            Section {
                HStack {
                    TextField(
                        "List name",
                        text: Binding(
                            get: { sheet.newListName },
                            set: { onEvent(RecipeDetailsIntent.AddToListNameChanged(name: $0)) }
                        )
                    )
                    .textInputAutocapitalization(.sentences)
                    .submitLabel(.next)
                    .onSubmit { onEvent(RecipeDetailsIntent.AddToListNameConfirmed.shared) }
                    if !sheet.newListName.isEmpty {
                        Button {
                            onEvent(RecipeDetailsIntent.AddToListNameChanged(name: ""))
                        } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Clear name")
                    }
                }
            } footer: {
                Text("For \(recipeTitle)")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }

            Section(themed: "Or use") {
                Button {
                    onEvent(RecipeDetailsIntent.AddToListNameChanged(name: recipeTitle))
                } label: {
                    HStack {
                        Label(recipeTitle, systemImage: "fork.knife")
                            .foregroundStyle(OpenSimmerColor.onSurface)
                        Spacer()
                        if sheet.newListName == recipeTitle {
                            Image(systemName: "checkmark")
                                .foregroundStyle(OpenSimmerColor.primary)
                        }
                    }
                }
                .accessibilityAddTraits(sheet.newListName == recipeTitle ? .isSelected : [])
            }
        }
    }

    // MARK: Pick ingredients

    private var pickIngredients: some View {
        ThemedForm {
            Section {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(servingsText)
                            .font(OpenSimmerFont.titleSmall)
                        Text("Amounts scale to match")
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    Spacer()
                    HStack(spacing: 4) {
                        AddToListStepperButton(systemImage: "minus", label: "Fewer servings") {
                            onEvent(RecipeDetailsIntent.AddToListRemoveServing.shared)
                        }
                        .disabled(sheet.servings <= 1)
                        AddToListStepperButton(systemImage: "plus", label: "More servings") {
                            onEvent(RecipeDetailsIntent.AddToListAddServing.shared)
                        }
                    }
                }
            } header: {
                Text("From \(recipeTitle)")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }

            Section {
                ForEach(Array(ingredients.enumerated()), id: \.element.referenceId) { index, ingredient in
                    Button {
                        AppHaptics.toggle(!sheet.selected.contains(Int32(index)))
                        onEvent(RecipeDetailsIntent.AddToListToggleIngredient(index: Int32(index)))
                    } label: {
                        HStack(spacing: 12) {
                            OpenSimmerCheckbox(checked: sheet.selected.contains(Int32(index)))
                            VStack(alignment: .leading, spacing: 0) {
                                Text(ingredientText(ingredient))
                                    .font(OpenSimmerFont.bodyMedium)
                                    .foregroundStyle(OpenSimmerColor.onSurface)
                                if let note = ingredient.note, !note.isEmpty {
                                    Text(note)
                                        .font(OpenSimmerFont.bodySmall)
                                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                                }
                            }
                            Spacer(minLength: 0)
                        }
                    }
                    .accessibilityAddTraits(
                        sheet.selected.contains(Int32(index)) ? .isSelected : []
                    )
                }
            } header: {
                HStack {
                    Text("Ingredients").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    Spacer()
                    Button(allSelected ? "Clear all" : "Select all") {
                        onEvent(RecipeDetailsIntent.AddToListToggleAll.shared)
                    }
                    .textCase(nil)
                }
            }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            Button {
                onEvent(RecipeDetailsIntent.AddToListConfirm.shared)
            } label: {
                Group {
                    if sheet.isSubmitting {
                        ProgressView()
                    } else {
                        Text(confirmLabel)
                    }
                }
                .frame(maxWidth: .infinity, minHeight: 28)
            }
            .filledButton()
            .controlSize(.large)
            .disabled(sheet.selected.isEmpty || sheet.isSubmitting)
            .padding(16)
            .background(OpenSimmerColor.surfaceContainerLow)
        }
    }

    private var allSelected: Bool {
        !ingredients.isEmpty && sheet.selected.count == ingredients.count
    }

    private var servingsText: String {
        let count = sheet.servings.formatted(.number.precision(.fractionLength(0...1)))
        return sheet.servings == 1 ? String(localized: "\(count) serving") : String(localized: "\(count) servings")
    }

    private func ingredientText(_ ingredient: IngredientUi) -> String {
        [ingredient.formattedQuantity(format: AppSettings.shared.amountFormat), ingredient.plainDisplay]
            .compactMap { $0 }
            .filter { !$0.isEmpty }
            .joined(separator: " ")
    }

    private var confirmLabel: LocalizedStringKey {
        let count = sheet.selected.count
        let isNew = sheet.target is AddToListTarget.New
        switch (count, isNew) {
        case (0, _): return "Select ingredients to add"
        case (1, true): return "Create list with 1 item"
        case (_, true): return "Create list with \(count) items"
        case (1, false): return "Add 1 item"
        default: return "Add \(count) items"
        }
    }
}

private struct AddToListStepperButton: View {
    let systemImage: String
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.system(size: 15, weight: .medium))
                .frame(width: 32, height: 32)
                .overlay(Circle().strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        }
        .buttonStyle(.plain)
        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        .accessibilityLabel(label)
    }
}
