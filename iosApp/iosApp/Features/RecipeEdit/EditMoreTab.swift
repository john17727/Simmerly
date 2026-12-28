import Shared
import SwiftUI

/// Nutrition and notes: stacked on a phone, side by side when there's room.
struct EditMoreTab: View {
    let state: RecipeEditState
    let columns: Bool
    let onEvent: (RecipeEditIntent) -> Void

    var body: some View {
        if columns {
            HStack(alignment: .top, spacing: 0) {
                scroll { nutrition }
                scroll { notes }
            }
        } else {
            scroll {
                nutrition
                notes
            }
        }
    }

    private func scroll<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24, content: content)
                .padding(.horizontal, columns ? 24 : 16)
                .padding(.top, 16)
                .padding(.bottom, 40)
        }
        .scrollDismissesKeyboard(.interactively)
    }

    private var nutrition: some View {
        EditSection(title: "Nutrition per serving", subtitle: "Optional. Shows on the recipe when Show nutrition is on in recipe settings.") {
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 8)], spacing: 8) {
                ForEach(Nutrient.allCases, id: \.self) { nutrient in
                    OutlinedInput(
                        label: nutrient.label,
                        text: Binding(
                            get: { state.nutrientValue(nutrient: nutrient) },
                            set: { onEvent(RecipeEditIntent.NutrientChanged(nutrient: nutrient, value: $0)) }
                        ),
                        placeholder: "–",
                        suffix: nutrient.unit,
                        keyboard: .decimalPad,
                        autocapitalize: false
                    )
                }
            }
        }
    }

    @ViewBuilder
    private var notes: some View {
        EditSection(title: "Notes", subtitle: "Tips, swaps and make-ahead advice. They show under the steps, and markdown works here too.") {
            ForEach(state.draft.notes, id: \.key) { note in
                VStack(spacing: 8) {
                    HStack(spacing: 4) {
                        OutlinedInput(label: String(localized: "Title"), text: Binding(
                            get: { note.title },
                            set: { onEvent(RecipeEditIntent.NoteTitleChanged(key: note.key, title: $0)) }
                        ))
                        Button { onEvent(RecipeEditIntent.DeleteNote(key: note.key)) } label: {
                            Image(systemName: "trash")
                                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                                .frame(width: 44, height: 44)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Delete note")
                    }
                    OutlinedInput(label: String(localized: "Note"), text: Binding(
                        get: { note.text },
                        set: { onEvent(RecipeEditIntent.NoteTextChanged(key: note.key, text: $0)) }
                    ), minLines: 3)
                }
                .padding(12)
                .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
            }
            EditAddButton(title: "Note", prominent: true) { onEvent(RecipeEditIntent.AddNote.shared) }
        }
        EditHint("Sharing, comments and locking are in recipe settings, the gear on the recipe.")
    }
}

extension Nutrient {
    fileprivate var label: String {
        switch self {
        case .Calories: String(localized: "Calories")
        case .Protein: String(localized: "Protein")
        case .Carbohydrates: String(localized: "Carbohydrates")
        case .Fat: String(localized: "Fat")
        case .SaturatedFat: String(localized: "Saturated fat")
        case .UnsaturatedFat: String(localized: "Unsaturated fat")
        case .TransFat: String(localized: "Trans fat")
        case .Fiber: String(localized: "Fiber")
        case .Sugar: String(localized: "Sugar")
        case .Sodium: String(localized: "Sodium")
        case .Cholesterol: String(localized: "Cholesterol")
        }
    }
}
