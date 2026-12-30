import SwiftUI
import Shared

/// The field that adds an item to a list. Mirrors shoppinglists/presentation/detail/AddItemBar.kt:
/// free text is resolved by the ViewModel (suggestion, exact match, parser, or plain note), so this
/// only reports typing, focus and submits.
///
/// Pinned above the list's items, where they stay in sight while typing.
struct AddItemBar: View {
    @Binding var text: String
    let isAdding: Bool
    var focused: FocusState<Bool>.Binding
    let onSubmit: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            EditingField(
                systemImage: "plus.circle",
                placeholder: String(localized: "Add an item, like 2 lb chicken thighs"),
                text: $text,
                focused: focused,
                submitLabel: .done,
                onSubmit: onSubmit
            )
            if focused.wrappedValue || !text.isEmpty {
                AddButton(isAdding: isAdding, isEnabled: canSubmit, action: onSubmit)
            }
        }
        .frame(height: 48)
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
    }

    private var canSubmit: Bool {
        !text.trimmingCharacters(in: .whitespaces).isEmpty && !isAdding
    }
}

/// A rounded field with a coral ring while focused and a clear button once there's text.
private struct EditingField: View {
    let systemImage: String
    let placeholder: String
    @Binding var text: String
    var focused: FocusState<Bool>.Binding
    let submitLabel: SubmitLabel
    let onSubmit: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: systemImage)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .accessibilityHidden(true)
            TextField(placeholder, text: $text)
                .font(OpenSimmerFont.bodyLarge)
                .textInputAutocapitalization(.sentences)
                .submitLabel(submitLabel)
                .focused(focused)
                .onSubmit(onSubmit)
            if !text.isEmpty {
                Button {
                    text = ""
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 36, height: 36)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Clear")
            }
        }
        .padding(.leading, 16)
        .padding(.trailing, 4)
        .frame(maxHeight: .infinity)
        .background(OpenSimmerColor.surfaceContainer, in: Capsule())
        .overlay(
            Capsule().strokeBorder(focused.wrappedValue ? OpenSimmerColor.primary : Color.clear, lineWidth: 2)
        )
    }
}

/// The coral Add button beside the field.
private struct AddButton: View {
    let isAdding: Bool
    let isEnabled: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Group {
                if isAdding {
                    ProgressView().tint(OpenSimmerColor.onPrimary)
                } else {
                    Text("Add").font(OpenSimmerFont.labelLarge)
                }
            }
            .foregroundStyle(OpenSimmerColor.onPrimary)
            .padding(.horizontal, 18)
            .frame(maxHeight: .infinity)
            .background(OpenSimmerColor.primary.opacity(isEnabled ? 1 : 0.5), in: Capsule())
        }
        .buttonStyle(.plain)
        .disabled(!isEnabled)
        .accessibilityLabel("Add item")
    }
}

/// Foods matching what's being typed, under the add bar.
struct AddItemSuggestions: View {
    let suggestions: [FoodOptionUi]
    let query: String
    let highlightedId: String?
    let onPicked: (FoodOptionUi) -> Void

    /// Six rows show at once; any more scroll inside the card.
    private let rowHeight: CGFloat = 48
    private let visibleRows = 6

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(suggestions.count == 1 ? "1 matching ingredient" : "\(suggestions.count) matching ingredients")
                .font(OpenSimmerFont.labelMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.horizontal, 16)
                .padding(.top, 12)
                .padding(.bottom, 4)
            ScrollView {
                LazyVStack(spacing: 0) {
                    ForEach(suggestions, id: \.id) { food in
                        Button {
                            onPicked(food)
                        } label: {
                            HStack(spacing: 12) {
                                highlightMatch(food.name.localized)
                                    .font(OpenSimmerFont.bodyLarge)
                                    .foregroundStyle(OpenSimmerColor.onSurface)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                Text(food.aisle?.localized ?? String(localized: "No aisle"))
                                    .font(OpenSimmerFont.bodySmall)
                                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            }
                            .padding(.horizontal, 16)
                            .frame(minHeight: rowHeight)
                            .background(food.id == highlightedId ? OpenSimmerColor.surfaceContainer : Color.clear)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.bottom, 4)
            }
            .frame(maxHeight: rowHeight * CGFloat(min(suggestions.count, visibleRows)) + 4)
            .accessibilityLabel("Matching ingredients")
        }
        // The shadow sits on the card's shape only, so the rows inside don't each cast one.
        .background {
            RoundedRectangle(cornerRadius: 12)
                .fill(OpenSimmerColor.surface)
                .shadow(color: .black.opacity(0.10), radius: 6, y: 4)
        }
        .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
    }

    /// `name` with the first occurrence of `query` in bold, as the design marks the match.
    private func highlightMatch(_ name: String) -> Text {
        let term = query.trimmingCharacters(in: .whitespaces)
        guard !term.isEmpty, let range = name.range(of: term, options: .caseInsensitive) else {
            return Text(name)
        }
        let before = String(name[..<range.lowerBound])
        let match = String(name[range])
        let after = String(name[range.upperBound...])
        return Text("\(before)\(Text(match).bold())\(after)")
    }
}

// MARK: - Previews

private struct AddItemBarPreview: View {
    @State var text: String
    var isAdding = false
    @FocusState private var focused: Bool

    var body: some View {
        VStack {
            AddItemBar(text: $text, isAdding: isAdding, focused: $focused, onSubmit: {})
            Spacer()
        }
    }
}

#Preview("Empty") {
    AddItemBarPreview(text: "")
}

#Preview("Typing") {
    AddItemBarPreview(text: "2 cups milk")
}

#Preview("Adding") {
    AddItemBarPreview(text: "2 cups milk", isAdding: true)
}

#Preview("Suggestions") {
    func food(_ id: String, _ name: String, _ aisle: String?) -> FoodOptionUi {
        FoodOptionUi(id: id, name: UiText.Dynamic(text: name), aisle: aisle.map { UiText.Dynamic(text: $0) })
    }
    return AddItemSuggestions(
        suggestions: [
            food("1", "milk", "Dairy and eggs"),
            food("2", "milk cream", "Dairy and eggs"),
            food("3", "milk powder", "Baking"),
            food("4", "milk breads", "Bakery"),
            food("5", "milkfats", nil),
            food("6", "nut milk", "Dairy and eggs"),
            food("7", "oat milk", "Dairy and eggs"),
        ],
        query: "milk",
        highlightedId: "1",
        onPicked: { _ in }
    )
    .padding()
}
