import Shared
import SwiftUI

/// The open line on a phone, pushed over the list, with its pickers pushed over it in turn.
struct CheckLineScreen: View {
    let state: RecipeEditState
    let check: CheckState
    let line: CheckLine
    let onEvent: (RecipeEditIntent) -> Void

    var body: some View {
        VStack(spacing: 0) {
            if line.flagged { progress }
            CheckLineForm(state: state, check: check, line: line, wide: false, onEvent: onEvent).id(line.key)
        }
        .background(OpenSimmerColor.surface)
        .navigationTitle(line.flagged ? "Check ingredient" : "Edit ingredient")
        .navigationSubtitle(line.flagged ? checkPosition(check, line) : "")
        .navigationBarTitleDisplayMode(.inline)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            CheckFooter {
                Spacer()
                CheckNextButton(check: check, onEvent: onEvent)
            }
        }
        .navigationDestination(isPresented: Binding(
            get: { state.check?.picker != nil },
            set: { if !$0 && state.check?.picker != nil { onEvent(CheckIntent.PickerClosed.shared) } }
        )) {
            Lasting(check.picker == nil ? nil : check) { check in
                CheckPickerList(state: state, check: check, beside: false, onEvent: onEvent)
            }
        }
    }

    private var progress: some View {
        HStack(spacing: 4) {
            ForEach(check.flagged, id: \.key) { other in
                Capsule()
                    .fill(other.key == line.key ? OpenSimmerColor.primary : other.needsCheck ? OpenSimmerColor.outlineVariant : OpenSimmerColor.tertiary)
                    .frame(height: 4)
            }
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 8)
        .accessibilityHidden(true)
    }
}

/// "2 of 4", among the ones that needed a look.
private func checkPosition(_ check: CheckState, _ line: CheckLine) -> String {
    String(localized: "\(Int(check.position(line: line))) of \(check.flagged.count)")
}

/// One line: what the recipe said, and the fields it was split into.
struct CheckLineForm: View {
    let state: RecipeEditState
    let check: CheckState
    let line: CheckLine
    /// Beside the list: pickers open next to their fields.
    let wide: Bool
    let onEvent: (RecipeEditIntent) -> Void

    var body: some View {
        ThemedForm(surface: .screen) {
            source
            if line.asText || line.removed {
                out
            } else {
                fields
                note
                SubstitutionsSection(
                    substitutions: line.substitutions,
                    wide: wide,
                    onAdd: { onEvent(CheckIntent.SubstitutionAdded.shared) },
                    onPickFood: { index, _ in open(CheckPicker.Substitute(index: Int32(index))) },
                    onNote: { onEvent(CheckIntent.SubstitutionNoteChanged(index: Int32($0), text: $1)) },
                    onRemove: { onEvent(CheckIntent.SubstitutionRemoved(index: Int32($0))) },
                    picking: check.pickingSubstitute.map { Int($0) },
                    onPickerClosed: closePicker,
                    picker: { pickerBeside }
                )
                Section(themed: "Shows as") {
                    MarkdownText(markdown: line.showsAs.isEmpty ? "–" : line.showsAs).font(OpenSimmerFont.bodyLarge)
                }
                Section {
                    Button("Keep as text", systemImage: "textformat") { onEvent(CheckIntent.KeepAsText.shared) }
                        .tint(OpenSimmerColor.primary)
                    Button("Remove", systemImage: "trash", role: .destructive) { onEvent(CheckIntent.Remove.shared) }
                        .foregroundStyle(OpenSimmerColor.error)
                }
            }
        }
        .scrollDismissesKeyboard(.interactively)
    }

    /// The line as it was written, and how sure the server is about it.
    private var source: some View {
        Section {
            VStack(alignment: .leading, spacing: 8) {
                Text(line.input).font(OpenSimmerFont.bodyLarge).italic()
                HStack {
                    if let confidence = line.confidence {
                        IconLabel(
                            "\(Int((confidence * 100).rounded()))% sure",
                            systemImage: line.isUnsure ? "questionmark.circle" : "checkmark.circle"
                        )
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(line.isUnsure ? OpenSimmerAmber.content : OpenSimmerColor.onSurfaceVariant)
                    }
                    Spacer()
                    if check.isRereading {
                        ProgressView()
                        Text("Reading…").font(OpenSimmerFont.labelLarge)
                    } else {
                        ReadAgainMenu(title: "Read again", all: false, state: state, onEvent: onEvent)
                            .font(OpenSimmerFont.labelLarge)
                            .tint(OpenSimmerColor.primary)
                            .buttonStyle(.borderless)
                    }
                }
                .frame(minHeight: 32)
            }
        } header: {
            if wide {
                HStack {
                    Text(line.flagged ? "Check ingredient" : "Edit ingredient")
                        .font(OpenSimmerFont.titleMedium)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                    Spacer()
                    if line.flagged { Text(checkPosition(check, line)).foregroundStyle(OpenSimmerColor.onSurfaceVariant) }
                }
                .textCase(nil)
            } else {
                Text("From the recipe")
            }
        }
    }

    private var out: some View {
        Section {
            Text(line.removed
                ? "This one is left out of the recipe."
                : "Stays exactly as written. It won’t scale with servings or group on shopping lists.")
            Button(line.removed ? "Put it back" : "Split it up instead") { onEvent(CheckIntent.Restore.shared) }
                .tint(OpenSimmerColor.primary)
        }
    }

    private var fields: some View {
        Section {
            if !line.isUnsettled && !line.done {
                if line.food == nil {
                    CheckNotice("Your server didn’t find a food in this one. Choose one, or keep it as text.")
                } else if line.isUnsure {
                    CheckNotice("Your server wasn’t sure how to split this one. Check each field.")
                }
            }
            LabeledContent("Amount") {
                TextField("None", text: Binding(
                    get: { line.quantity },
                    set: { onEvent(CheckIntent.QuantityChanged(text: $0)) }
                ))
                // Not the decimal pad: amounts can be typed as 1/2.
                .keyboardType(.numbersAndPunctuation)
                .autocorrectionDisabled()
                .submitLabel(.done)
                .multilineTextAlignment(.trailing)
            }
            pickerRow(
                line.unit != nil && line.unit?.id == nil ? "Unit (new)" : "Unit",
                value: line.unit?.name ?? (line.unitIsMissing ? String(localized: "Choose a unit") : String(localized: "No unit")),
                attention: line.unitIsMissing,
                isOpen: check.isPickingUnit
            ) {
                onEvent(RecipeEditIntent.LoadUnits.shared)
                open(CheckPicker.Unit.shared)
            }
            if line.unitIsMissing {
                CheckNotice("“\(line.missingUnit ?? "")” isn’t one of your units yet.") {
                    if state.checkSetup.canCreate {
                        Button { onEvent(CheckIntent.UnitCreated(name: "")) } label: { IconLabel("Create unit", systemImage: "plus") }
                    }
                    Button("Use no unit") { onEvent(CheckIntent.UnitPicked(unit: nil)) }
                }
            }
            pickerRow(
                line.food != nil && line.food?.id == nil ? "Food (new)" : "Food",
                value: line.food?.name ?? String(localized: "Choose a food"),
                attention: line.food == nil,
                isOpen: check.isPickingFood
            ) { open(CheckPicker.Food.shared) }
            if line.foodIsMissing {
                let suggestion = check.suggestion
                CheckNotice("“\(line.missingFood ?? "")” isn’t one of your foods yet.") {
                    if let suggestion {
                        Button("Use \(suggestion.food.name.lowercased())") { onEvent(CheckIntent.SuggestionUsed.shared) }
                    }
                    if state.checkSetup.canCreate {
                        Button { onEvent(CheckIntent.FoodCreated(name: "")) } label: { IconLabel("Create food", systemImage: "plus") }
                    }
                    if suggestion == nil {
                        Button("Keep as text") { onEvent(CheckIntent.KeepAsText.shared) }
                    }
                }
            }
            if let name = line.standsInFor, state.checkSetup.canCreate {
                Toggle(
                    "Next time, read “\(name)” as \(line.food?.name.lowercased() ?? "")",
                    isOn: Binding(get: { line.remember }, set: { _ in onEvent(CheckIntent.RememberToggled.shared) })
                )
                .tint(OpenSimmerColor.primary)
            }
        }
    }

    private var note: some View {
        Section(themed: "Note") {
            TextField("chopped, room temperature…", text: Binding(
                get: { line.note },
                set: { onEvent(CheckIntent.NoteChanged(text: $0)) }
            ), axis: .vertical)
            .accessibilityLabel("Note")
            if let leftover = line.leftover {
                Button("Add “\(leftover)” to the note", systemImage: "plus") { onEvent(CheckIntent.LeftoverAdded.shared) }
                    .tint(OpenSimmerColor.primary)
            }
        }
    }

    private func pickerRow(
        _ label: LocalizedStringKey,
        value: String,
        attention: Bool,
        isOpen: Bool,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack {
                Text(label).foregroundStyle(OpenSimmerColor.onSurface)
                Spacer()
                if attention {
                    Image(systemName: "exclamationmark.circle").foregroundStyle(OpenSimmerAmber.content).accessibilityHidden(true)
                }
                Text(value)
                    .foregroundStyle(attention ? OpenSimmerAmber.content : OpenSimmerColor.onSurfaceVariant)
                    .multilineTextAlignment(.trailing)
                PickerChevron(opensBeside: wide)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .popover(isPresented: Binding(get: { wide && isOpen }, set: { if !$0 { closePicker() } })) { pickerBeside }
    }

    private var pickerBeside: some View {
        Lasting(check.picker == nil ? nil : check) { check in
            CheckPickerList(state: state, check: check, beside: true, onEvent: onEvent)
        }
        .frame(width: 340, height: 400)
    }

    private func open(_ picker: any CheckPicker) { onEvent(CheckIntent.PickerOpened(picker: picker)) }

    private func closePicker() {
        if state.check?.picker != nil { onEvent(CheckIntent.PickerClosed.shared) }
    }
}

/// An amber row about something that needs a choice, with the choices.
private struct CheckNotice<Actions: View>: View {
    let text: LocalizedStringKey
    @ViewBuilder let actions: Actions

    init(_ text: LocalizedStringKey, @ViewBuilder actions: () -> Actions = { EmptyView() }) {
        self.text = text
        self.actions = actions()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(text).font(OpenSimmerFont.bodyMedium)
            if Actions.self != EmptyView.self {
                FlowLayout(spacing: 8) { actions }
                    .outlinedButton(content: OpenSimmerAmber.content, border: OpenSimmerAmber.content.opacity(0.5))
                    .font(OpenSimmerFont.labelLarge)
            }
        }
        .foregroundStyle(OpenSimmerAmber.content)
        .frame(maxWidth: .infinity, alignment: .leading)
        .listRowBackground(OpenSimmerAmber.container)
    }
}

/// Foods or units for the open picker, closest matches first, with "Create" pinned under them.
private struct CheckPickerList: View {
    let state: RecipeEditState
    let check: CheckState
    /// In a popover, which has no bar for the search field.
    let beside: Bool
    let onEvent: (RecipeEditIntent) -> Void

    private var isUnit: Bool { check.isPickingUnit }
    private var typed: Bool { !check.query.trimmingCharacters(in: .whitespaces).isEmpty }
    private var prompt: LocalizedStringKey { isUnit ? "Search units" : "Search foods" }

    private var query: Binding<String> {
        Binding(
            get: { check.query },
            // The bar also clears its text on the way out, when nothing is open.
            set: { if $0 != check.query && state.check?.picker != nil { onEvent(CheckIntent.QueryChanged(query: $0)) } }
        )
    }

    var body: some View {
        if beside {
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass").foregroundStyle(OpenSimmerColor.onSurfaceVariant).accessibilityHidden(true)
                    TextField(prompt, text: query)
                }
                .padding(.horizontal, 12)
                .frame(minHeight: 40)
                .background(OpenSimmerColor.surfaceContainer, in: Capsule())
                .padding(12)
                list
            }
            .autocorrectionDisabled()
            .textInputAutocapitalization(.never)
        } else {
            list
                .searchable(text: query, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(prompt))
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
                .navigationTitle(isUnit ? "Choose a unit" : check.pickingSubstitute != nil ? "Substitute food" : "Choose a food")
                .navigationBarTitleDisplayMode(.inline)
        }
    }

    private var list: some View {
        List {
            Group { if isUnit { units } else { foods } }
                .listRowBackground(OpenSimmerColor.surface)
                .listRowSeparatorTint(OpenSimmerColor.outlineVariant)
        }
        .listStyle(.plain)
        .themedListBackground(.screen)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if let name = state.checkCreatableName {
                VStack(alignment: .leading, spacing: 0) {
                    Divider().overlay(OpenSimmerColor.outlineVariant)
                    CreateRow(name: name, note: isUnit ? "Adds a unit for everyone when you save" : "Adds a food for everyone when you save") {
                        onEvent(isUnit ? CheckIntent.UnitCreated(name: name) : CheckIntent.FoodCreated(name: name))
                    }
                    .padding(.horizontal, 20)
                    .padding(.vertical, 12)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(OpenSimmerColor.background)
            }
        }
    }

    @ViewBuilder
    private var units: some View {
        let line = check.current
        Section(themed: typed ? "Results" : "All units") {
            if !typed {
                PickRow(
                    label: String(localized: "No unit"),
                    detail: String(localized: "For things you count, like 2 lemons"),
                    selected: line?.unit == nil && line?.unitIsMissing == false
                ) { onEvent(CheckIntent.UnitPicked(unit: nil)) }
            }
            ForEach(state.checkUnits, id: \.name) { unit in
                PickRow(
                    label: unit.name,
                    detail: unit.abbreviation == unit.name ? "" : unit.abbreviation,
                    selected: line?.unit?.name == unit.name
                ) { onEvent(CheckIntent.UnitPicked(unit: unit)) }
            }
        }
    }

    @ViewBuilder
    private var foods: some View {
        let choices = check.foodChoices(searched: state.foodResults)
        let offersNone = check.pickingSubstitute != nil && !typed
        if check.book == nil && state.isSearchingFoods && choices.closest.isEmpty && choices.others.isEmpty {
            ProgressView().frame(maxWidth: .infinity)
        }
        if !choices.closest.isEmpty {
            Section(themed: "Closest matches") { rows(choices.closest) }
        }
        if offersNone || !choices.others.isEmpty {
            Section(themed: typed ? "Results" : "All foods") {
                if offersNone {
                    PickRow(label: String(localized: "No food, just the note"), detail: "", selected: check.isPicked(food: nil)) {
                        onEvent(CheckIntent.FoodPicked(food: nil))
                    }
                }
                rows(choices.others)
            }
        }
    }

    private func rows(_ foods: [KnownFood]) -> some View {
        ForEach(foods, id: \.food.name) { known in
            let count = Int(known.recipeCount)
            PickRow(
                label: known.food.name,
                detail: count == 0 ? "" : count == 1 ? String(localized: "1 recipe") : String(localized: "\(count) recipes"),
                selected: check.isPicked(food: known.food)
            ) { onEvent(CheckIntent.FoodPicked(food: known.food)) }
        }
    }
}
