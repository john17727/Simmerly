import SwiftUI
import Shared

struct MealPlanCartView: View {
    let state: MealPlanCartState
    let singleEntry: Bool
    let onEvent: (MealPlanCartIntent) -> Void
    let onClose: () -> Void

    @State private var detent: PresentationDetent = .large

    var body: some View {
        NavigationStack {
            ThemedForm {
                if !singleEntry { scopeSection }
                recipesSection
                if state.isLoading {
                    Section { ProgressView().frame(maxWidth: .infinity) }
                } else {
                    if state.includedEntries.count > 1 {
                        Section {
                            Toggle("Combine into one list", isOn: Binding(
                                get: { state.combine }, set: { onEvent(MealPlanCartIntent.SetCombine(combine: $0)) }
                            ))
                        } footer: {
                            Text("Merges matching ingredients across recipes.")
                                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        }
                    }
                    ingredientSections
                    listSection
                }
            }
            .navigationTitle("Add to shopping list")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", action: onClose) }
                ToolbarItem(placement: .confirmationAction) {
                    Button(state.selectedCount > 0 ? "Add \(state.selectedCount)" : "Add") {
                        onEvent(MealPlanCartIntent.Confirm.shared)
                    }
                    .disabled(!state.canAdd)
                }
            }
        }
        .disabled(state.isSubmitting)
        .presentationDetents([.medium, .large], selection: $detent)
        .tint(OpenSimmerColor.primary)
    }

    private var scopeSection: some View {
        Section {
            Picker("Scope", selection: Binding(
                get: { state.scope }, set: { onEvent(MealPlanCartIntent.SetScope(scope: $0)) }
            ).tickOnChange()) {
                Text(PlanDay.dayTitle(PlanDay.epochDay(state.date))).tag(CartScope.Day)
                Text("This week").tag(CartScope.Week)
            }
            .pickerStyle(.segmented)
            .listRowBackground(Color.clear)
            .listRowInsets(EdgeInsets())
        }
    }

    private var recipesSection: some View {
        Section(themed: "Recipes") {
            if state.candidates.isEmpty && !state.isLoading {
                Text("No recipes planned").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            ForEach(state.candidates, id: \.entry.id) { candidate in
                Button {
                    AppHaptics.toggle(!candidate.included)
                    onEvent(MealPlanCartIntent.ToggleEntry(entryId: candidate.entry.id))
                } label: {
                    HStack(spacing: 12) {
                        OpenSimmerCheckbox(checked: candidate.included)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(candidate.entry.recipe?.name ?? candidate.entry.title)
                                .foregroundStyle(OpenSimmerColor.onSurface)
                            Text(subtitle(candidate))
                                .font(OpenSimmerFont.bodySmall)
                                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        }
                    }
                }
                .accessibilityAddTraits(candidate.included ? .isSelected : [])
            }
            ForEach(state.notes, id: \.id) { note in
                Label(note.title, systemImage: "note.text")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
        }
    }

    private func subtitle(_ candidate: CartEntry) -> String {
        let entry = candidate.entry
        let when = candidate.unscheduled
            ? String(localized: "\(entry.type.label) · any day")
            : "\(entry.type.label) · \(PlanDay.shortDay(PlanDay.epochDay(entry.date)))"
        return when
    }

    @ViewBuilder
    private var ingredientSections: some View {
        ForEach(Array(state.groups.enumerated()), id: \.offset) { index, group in
            Section {
                if index == 0 {
                    Button(state.allSelected ? "Deselect all" : "Select all") {
                        onEvent(MealPlanCartIntent.ToggleAll.shared)
                    }
                }
                ForEach(group.rows, id: \.key) { row in
                    Button {
                        AppHaptics.toggle(!row.selected)
                        onEvent(MealPlanCartIntent.ToggleRow(key: row.key))
                    } label: {
                        HStack(spacing: 12) {
                            OpenSimmerCheckbox(checked: row.selected)
                            VStack(alignment: .leading, spacing: 0) {
                                Text(rowText(row)).font(OpenSimmerFont.bodyMedium).foregroundStyle(OpenSimmerColor.onSurface)
                                if let note = row.note?.localized {
                                    Text(note).font(OpenSimmerFont.bodySmall).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    .accessibilityAddTraits(row.selected ? .isSelected : [])
                }
            } header: {
                if let entry = group.entry {
                    Text(entry.recipe?.name ?? entry.title).foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                } else {
                    ThemedSectionTitle(title: Text("Ingredients"))
                }
            }
        }
    }

    private func rowText(_ row: CartRow) -> String {
        var parts: [String] = []
        if let quantity = row.quantity, quantity > 0 {
            parts.append(ExportedKotlinPackages.dev.juanrincon.opensimmer.core.utils.formatAmount(
                quantity: quantity, unit: row.unit, format: AppSettings.shared.amountFormat, scaled: row.scaled
            ))
        }
        parts.append(row.food)
        return parts.joined(separator: " ")
    }

    @ViewBuilder
    private var listSection: some View {
        Section {
            Picker("Lists", selection: Binding(
                get: { state.filter }, set: { onEvent(MealPlanCartIntent.SetFilter(filter: $0)) }
            ).tickOnChange()) {
                Text("Mine").tag(ListFilter.Mine)
                Text("Household").tag(ListFilter.Household)
            }
            .pickerStyle(.segmented)
            Button {
                onEvent(MealPlanCartIntent.SelectNewList.shared)
            } label: {
                HStack {
                    Label("New list", systemImage: "plus").foregroundStyle(OpenSimmerColor.onSurface)
                    Spacer()
                    if state.creatingNew { Image(systemName: "checkmark").foregroundStyle(OpenSimmerColor.primary) }
                }
            }
            if state.creatingNew {
                TextField("List name", text: Binding(
                    get: { state.newListName }, set: { onEvent(MealPlanCartIntent.SetNewListName(name: $0)) }
                ))
                .textInputAutocapitalization(.sentences)
            }
            if let lists = state.lists {
                ForEach(lists, id: \.id) { list in
                    Button {
                        onEvent(MealPlanCartIntent.SelectList(listId: list.id))
                    } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(list.name).foregroundStyle(OpenSimmerColor.onSurface)
                                Text(list.alreadyHasRecipe ? "Already has a recipe from this plan" : (list.itemCount == 1 ? "1 item" : "\(list.itemCount) items"))
                                    .font(OpenSimmerFont.bodySmall)
                                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            }
                            Spacer()
                            if isTarget(list) { Image(systemName: "checkmark").foregroundStyle(OpenSimmerColor.primary) }
                        }
                    }
                    .accessibilityAddTraits(isTarget(list) ? .isSelected : [])
                }
            } else {
                ProgressView().frame(maxWidth: .infinity)
            }
        } header: {
            Text("Add to")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
    }

    private func isTarget(_ list: AddToListRowUi) -> Bool {
        guard let target = state.target else { return false }
        if case .existing(let existing) = target.sealedType() { return existing.value.id == list.id }
        return false
    }
}
