import Shared
import SwiftUI

/// The steps as cards, written in place. A step's timer, ingredients, section and order are in a
/// sheet on a phone; with `selection` (beside the ingredients) they open inside the card.
struct EditStepsList: View {
    let state: RecipeEditState
    var selection: Binding<String?>? = nil
    let onEvent: (RecipeEditIntent) -> Void
    let onOpenSheet: (EditSheet) -> Void
    /// Steps showing how they'll look instead of their text box.
    @State private var previews: Set<String> = []
    /// The step whose text box has the keyboard, so a title can hand over to it.
    @FocusState private var writing: String?

    var body: some View {
        let steps = state.draft.steps
        let links = Dictionary(state.linkRows.map { ($0.key, $0.shownLabel) }, uniquingKeysWith: { first, _ in first })
        List {
            if let selection {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Steps").font(OpenSimmerFont.titleLarge).accessibilityAddTraits(.isHeader)
                    if let index = steps.firstIndex(where: { $0.key == selection.wrappedValue }) {
                        EditHint("Step \(index + 1) selected")
                    } else {
                        EditHint("Open a step’s options for its timer and ingredients")
                    }
                }
                .editRow(top: 16)
            }
            HStack(alignment: .top, spacing: 8) {
                Image(systemName: "bold").font(.system(size: 13)).foregroundStyle(OpenSimmerColor.outline)
                Text(verbatim: selection == nil
                    ? String(localized: "Steps support markdown, like **bold**, *italic*, lists and links. Tap Preview to see how a step will look. A step title is optional and shows above the step on the recipe.")
                    : String(localized: "Steps support markdown, like **bold**, *italic*, lists and links. Use Preview to see how a step will look. A step title is optional and shows above the step on the recipe."))
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .editRow(top: 12, bottom: 6)
            ForEach(Array(steps.enumerated()), id: \.element.key) { index, step in
                VStack(alignment: .leading, spacing: 8) {
                    if step.isSection {
                        EditSectionHeading(
                            title: Binding(
                                get: { step.title },
                                set: { onEvent(RecipeEditIntent.StepTitleChanged(key: step.key, title: $0)) }
                            ),
                            removeLabel: "Remove section heading",
                            onRemove: { onEvent(RecipeEditIntent.StepSectionToggled(key: step.key)) }
                        )
                        .padding(.top, 8)
                    }
                    card(step, index: index, count: steps.count, links: links)
                }
                .editRow(top: 6, bottom: 6)
            }
            .onMove { source, destination in
                guard let moved = movedIndex(from: source, to: destination) else { return }
                onEvent(RecipeEditIntent.MoveStep(from: moved.from, to: moved.to))
            }
            EditAddButton(title: "Step", prominent: true) { onEvent(RecipeEditIntent.AddStep.shared) }
                .editRow(top: 6, bottom: 40)
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .scrollDismissesKeyboard(.interactively)
        .environment(\.defaultMinListRowHeight, 0)
    }

    private func openOptions(_ step: EditStep, links: Bool = false) {
        if let selection { selection.wrappedValue = step.key } else { onOpenSheet(.step(key: step.key, links: links)) }
    }

    private func card(_ step: EditStep, index: Int, count: Int, links: [String: String]) -> some View {
        let selected = selection != nil && selection?.wrappedValue == step.key
        let preview = previews.contains(step.key)
        return VStack(alignment: .leading, spacing: 8) {
            header(step, index: index, selected: selected, preview: preview)
            if preview {
                let hasTitle = !step.summary.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                VStack(alignment: .leading, spacing: 6) {
                    if hasTitle { Text(step.summary).bold() }
                    if !step.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        MarkdownBlocks(markdown: step.text)
                    } else if !hasTitle {
                        Text("Nothing written yet.").italic().foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                }
                .font(OpenSimmerFont.bodyMedium)
                .padding(.vertical, 4)
            } else {
                TextField("Step title (optional)", text: Binding(
                    get: { step.summary },
                    set: { onEvent(RecipeEditIntent.StepSummaryChanged(key: step.key, summary: $0)) }
                ))
                .font(OpenSimmerFont.bodyMedium.weight(.semibold))
                .submitLabel(.next)
                .onSubmit { writing = step.key }
                .padding(.horizontal, 12)
                .frame(minHeight: 44)
                .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(OpenSimmerColor.outline, lineWidth: 1))
                .accessibilityLabel("Step \(index + 1) title, optional")
                TextField("What to do in this step", text: Binding(
                    get: { step.text },
                    set: { onEvent(RecipeEditIntent.StepTextChanged(key: step.key, text: $0)) }
                ), axis: .vertical)
                .focused($writing, equals: step.key)
                .font(OpenSimmerFont.bodyMedium)
                .lineLimit(3...)
                .padding(12)
                .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(OpenSimmerColor.outline, lineWidth: 1))
                .accessibilityLabel("Step \(index + 1)")
            }
            if selected {
                EditHint("Tick ingredients on the left")
                inlineOptions(step, index: index, count: count)
            } else {
                linked(step, links: links)
            }
        }
        .padding(12)
        .background(OpenSimmerColor.background, in: RoundedRectangle(cornerRadius: 12))
        .overlay(
            RoundedRectangle(cornerRadius: 12)
                .strokeBorder(selected ? OpenSimmerColor.primary : OpenSimmerColor.outlineVariant, lineWidth: selected ? 2 : 1)
        )
    }

    private func header(_ step: EditStep, index: Int, selected: Bool, preview: Bool) -> some View {
        HStack(spacing: 8) {
            DragGrip()
            Text("\(index + 1)")
                .font(OpenSimmerFont.labelLarge.weight(.semibold))
                .foregroundStyle(OpenSimmerColor.onPrimaryContainer)
                .frame(width: 28, height: 28)
                .background(OpenSimmerColor.primaryContainer, in: Circle())
                .accessibilityLabel("Step \(index + 1)")
            if step.timerMinutes > 0 {
                Button { openOptions(step) } label: {
                    IconLabel(verbatim: timerText(Int(step.timerMinutes)), systemImage: "timer")
                        .font(OpenSimmerFont.labelLarge)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                        .padding(.horizontal, 8)
                        .frame(height: 32)
                        .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 8))
                }
                .accessibilityLabel("Timer, \(timerText(Int(step.timerMinutes)))")
            }
            Spacer(minLength: 0)
            Button {
                if preview { previews.remove(step.key) } else { previews.insert(step.key) }
            } label: {
                IconLabel(preview ? "Write" : "Preview", systemImage: preview ? "pencil" : "eye")
            }
            .font(OpenSimmerFont.labelLarge)
            .frame(minHeight: 44)
            if selected {
                Button { selection?.wrappedValue = nil } label: { IconLabel("Done", systemImage: "checkmark") }
                    .font(OpenSimmerFont.labelLarge)
                    .frame(minHeight: 44)
            } else {
                Button { openOptions(step) } label: {
                    Image(systemName: selection == nil ? "ellipsis" : "slider.horizontal.3")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel(selection == nil ? "Step \(index + 1) options" : "Step \(index + 1) timer and ingredients")
            }
        }
        // Several buttons share the row, so each must answer only its own taps.
        .buttonStyle(.borderless)
        .tint(OpenSimmerColor.primary)
    }

    private func linked(_ step: EditStep, links: [String: String]) -> some View {
        let names = step.linkedKeys.compactMap { links[$0] }
        return FlowLayout(spacing: 8) {
            ForEach(Array(names.enumerated()), id: \.offset) { _, name in
                Text(name)
                    .font(OpenSimmerFont.labelMedium)
                    .lineLimit(1)
                    .padding(.horizontal, 8)
                    .frame(height: 28)
                    .background(OpenSimmerColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 8))
            }
            Button { openOptions(step, links: true) } label: {
                IconLabel(names.isEmpty ? "Link ingredients" : "Edit ingredients", systemImage: names.isEmpty ? "link" : "pencil")
                    .font(OpenSimmerFont.labelMedium)
                    .frame(height: 28)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.borderless)
            .tint(OpenSimmerColor.primary)
        }
    }

    /// What the phone's step sheet holds, inside the selected step's card.
    private func inlineOptions(_ step: EditStep, index: Int, count: Int) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Divider().overlay(OpenSimmerColor.outlineVariant)
            StepTimerChips(step: step, onEvent: onEvent)
            Divider().overlay(OpenSimmerColor.outlineVariant)
            VStack(alignment: .leading, spacing: 4) {
                StepActions(step: step, index: index, count: count, onEvent: onEvent) { selection?.wrappedValue = nil }
            }
            .labelStyle(.titleAndIcon)
            .buttonStyle(.borderless)
        }
    }
}

/// "5 min", "1 hr", "1 hr 30 min".
private func timerText(_ minutes: Int) -> String {
    let (h, m) = (minutes / 60, minutes % 60)
    if h == 0 { return String(localized: "\(m) min") }
    if m == 0 { return String(localized: "\(h) hr") }
    return String(localized: "\(h) hr \(m) min")
}

/// The cook-mode timer choices for a step.
private struct StepTimerChips: View {
    let step: EditStep
    let onEvent: (RecipeEditIntent) -> Void

    var body: some View {
        let current = Int(step.timerMinutes)
        let choices = Set([0, 5, 10, 15, 20, 30, 45, 60, current]).sorted()
        VStack(alignment: .leading, spacing: 8) {
            Text("Timer in cook mode").font(OpenSimmerFont.labelLarge)
            FlowLayout(spacing: 8) {
                ForEach(choices, id: \.self) { minutes in
                    Button {
                        AppHaptics.tick()
                        onEvent(RecipeEditIntent.StepTimerChanged(key: step.key, minutes: Int32(minutes)))
                    } label: {
                        RailChip(
                            label: minutes == 0 ? String(localized: "None") : timerText(minutes),
                            systemImage: minutes == current ? "checkmark" : nil,
                            selected: minutes == current
                        )
                    }
                }
            }
            .buttonStyle(.borderless)
        }
    }
}

/// Section, order and delete: the same rows in the sheet and in the card.
private struct StepActions: View {
    let step: EditStep
    let index: Int
    let count: Int
    let onEvent: (RecipeEditIntent) -> Void
    let onDeleted: () -> Void

    var body: some View {
        Group {
            Button(step.isSection ? "Remove section heading" : "Start a section here", systemImage: "text.alignleft") {
                onEvent(RecipeEditIntent.StepSectionToggled(key: step.key))
            }
            Button("Move up", systemImage: "arrow.up") {
                onEvent(RecipeEditIntent.MoveStep(from: Int32(index), to: Int32(index - 1)))
            }
            .disabled(index == 0)
            Button("Move down", systemImage: "arrow.down") {
                onEvent(RecipeEditIntent.MoveStep(from: Int32(index), to: Int32(index + 1)))
            }
            .disabled(index >= count - 1)
        }
        .foregroundStyle(OpenSimmerColor.onSurface)
        .frame(minHeight: 32)
        Button("Delete step", systemImage: "trash", role: .destructive) {
            onDeleted()
            onEvent(RecipeEditIntent.DeleteStep(key: step.key))
        }
        .foregroundStyle(OpenSimmerColor.error)
        .frame(minHeight: 32)
    }
}

/// A step's options on a phone, with its ingredients a push away.
struct StepSheet: View {
    let stepKey: String
    /// Opened from the step's ingredient chips: straight to the checklist.
    let startWithLinks: Bool
    let state: RecipeEditState
    let onEvent: (RecipeEditIntent) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var showLinks = false

    var body: some View {
        let steps = state.draft.steps
        NavigationStack {
            if let index = steps.firstIndex(where: { $0.key == stepKey }) {
                let step = steps[index]
                Group {
                    if startWithLinks { links(step, index: index) } else { options(step, index: index, count: steps.count) }
                }
                .toolbar {
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Done", systemImage: "checkmark") { dismiss() }
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func options(_ step: EditStep, index: Int, count: Int) -> some View {
        ThemedList {
            Section { StepTimerChips(step: step, onEvent: onEvent) }
            Section {
                Button { showLinks = true } label: {
                    HStack {
                        Label("Ingredients used", systemImage: "link").foregroundStyle(OpenSimmerColor.onSurface)
                        Spacer()
                        if !step.linkedKeys.isEmpty {
                            Text("\(step.linkedKeys.count)").foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        }
                        Image(systemName: "chevron.right")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(OpenSimmerColor.outline)
                    }
                }
                .tint(OpenSimmerColor.onSurface)
                StepActions(step: step, index: index, count: count, onEvent: onEvent) { dismiss() }
            }
        }
        .navigationTitle("Step \(index + 1)")
        .navigationBarTitleDisplayMode(.inline)
        .navigationDestination(isPresented: $showLinks) { links(step, index: index) }
    }

    private func links(_ step: EditStep, index: Int) -> some View {
        ThemedList {
            Section {
                StepLinkChecklist(state: state, step: step, onEvent: onEvent)
            } header: {
                if let line = step.text.split(whereSeparator: \.isNewline).first {
                    MarkdownText(markdown: String(line)).textCase(nil).lineLimit(2)
                }
            } footer: {
                Text("Cook mode shows these with the step.")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
        }
        .navigationTitle("Ingredients in step \(index + 1)")
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// The selected step's ingredients, in place of the ingredient list on the wide layouts.
struct StepIngredientsPanel: View {
    let state: RecipeEditState
    let index: Int
    let onEvent: (RecipeEditIntent) -> Void
    let onDone: () -> Void

    var body: some View {
        List {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Ingredients in step \(index + 1)").font(OpenSimmerFont.titleLarge).accessibilityAddTraits(.isHeader)
                    EditHint("Tick what this step uses. Cook mode shows them with the step.")
                }
                Spacer()
                Button("Done", action: onDone).buttonStyle(.borderless).tint(OpenSimmerColor.primary)
            }
            .editRow(top: 16, bottom: 8)
            StepLinkChecklist(state: state, step: state.draft.steps[index], onEvent: onEvent)
                .editRow(top: 10, bottom: 10)
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .environment(\.defaultMinListRowHeight, 0)
    }
}

/// A checkbox row per ingredient, ticked when `step` uses it.
private struct StepLinkChecklist: View {
    let state: RecipeEditState
    let step: EditStep
    let onEvent: (RecipeEditIntent) -> Void

    var body: some View {
        let rows = state.linkRows
        let linked = Set(step.linkedKeys)
        if rows.isEmpty { EditHint("Add ingredients first.") }
        ForEach(rows, id: \.key) { row in
            let on = linked.contains(row.key)
            Button {
                AppHaptics.toggle(!on)
                onEvent(RecipeEditIntent.StepLinkToggled(stepKey: step.key, ingredientKey: row.key))
            } label: {
                CheckRow(label: row.shownLabel, detail: row.amount, checked: on)
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(on ? .isSelected : [])
        }
    }
}

private extension EditLinkRow {
    var shownLabel: String { label.isEmpty ? String(localized: "Ingredient") : label }
}
