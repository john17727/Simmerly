import Shared
import SwiftUI

/// What an ingredient may be replaced with, each a food, a note or both. Used while checking and in
/// the ingredient editor, which open their own food picker for `onPickFood`.
struct SubstitutionsSection<Picker: View>: View {
    let substitutions: [EditSubstitution]
    /// Food, note and delete share a row.
    let wide: Bool
    let onAdd: () -> Void
    let onPickFood: (Int, EditFood?) -> Void
    let onNote: (Int, String) -> Void
    let onRemove: (Int) -> Void
    /// The one whose `picker` is open beside its field, where pickers are popovers.
    var picking: Int?
    var onPickerClosed: () -> Void = {}
    @ViewBuilder var picker: Picker

    var body: some View {
        Section {
            ForEach(Array(substitutions.enumerated()), id: \.offset) { index, substitution in
                if wide {
                    HStack(spacing: 12) {
                        food(index, substitution)
                        Divider().overlay(OpenSimmerColor.outlineVariant)
                        note(index, substitution)
                        delete(index)
                    }
                } else {
                    VStack(spacing: 4) {
                        food(index, substitution).frame(minHeight: 36)
                        Divider().overlay(OpenSimmerColor.outlineVariant)
                        HStack(spacing: 4) {
                            note(index, substitution)
                            delete(index)
                        }
                    }
                }
            }
            Button("Add a substitution", systemImage: "plus", action: onAdd)
                .tint(OpenSimmerColor.primary)
        } header: {
            Text("Substitutions")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        }
    }

    private func food(_ index: Int, _ substitution: EditSubstitution) -> some View {
        Button { onPickFood(index, substitution.food) } label: {
            HStack {
                Text(substitution.food?.name ?? String(localized: "Food (optional)"))
                    .foregroundStyle(substitution.food == nil ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onSurface)
                    .frame(maxWidth: .infinity, alignment: .leading)
                PickerChevron(opensBeside: Picker.self != EmptyView.self && wide)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .popover(isPresented: Binding(get: { wide && picking == index }, set: { if !$0 { onPickerClosed() } })) { picker }
    }

    private func note(_ index: Int, _ substitution: EditSubstitution) -> some View {
        TextField("Note", text: Binding(get: { substitution.note }, set: { onNote(index, $0) }))
            .textInputAutocapitalization(.never)
            .accessibilityLabel("Note for substitution \(index + 1)")
    }

    private func delete(_ index: Int) -> some View {
        Button { onRemove(index) } label: {
            Image(systemName: "trash")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.borderless)
        .accessibilityLabel("Remove substitution \(index + 1)")
    }
}

extension SubstitutionsSection where Picker == EmptyView {
    init(
        substitutions: [EditSubstitution],
        wide: Bool,
        onAdd: @escaping () -> Void,
        onPickFood: @escaping (Int, EditFood?) -> Void,
        onNote: @escaping (Int, String) -> Void,
        onRemove: @escaping (Int) -> Void
    ) {
        self.init(
            substitutions: substitutions, wide: wide, onAdd: onAdd, onPickFood: onPickFood,
            onNote: onNote, onRemove: onRemove, picker: { EmptyView() }
        )
    }
}

/// What a picker row ends with: pushed to the side, or opened beside the row.
struct PickerChevron: View {
    let opensBeside: Bool

    var body: some View {
        Image(systemName: opensBeside ? "chevron.up.chevron.down" : "chevron.right")
            .font(.system(size: 13, weight: .semibold))
            .foregroundStyle(OpenSimmerColor.outline)
            .accessibilityHidden(true)
    }
}
