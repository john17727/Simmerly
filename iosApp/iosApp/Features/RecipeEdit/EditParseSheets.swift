import Shared
import SwiftUI

/// Paste a list of ingredients; the server splits each line, and the review pushes over this so
/// Back returns to the text.
struct PasteIngredientsSheet: View {
    let state: RecipeEditState
    let onEvent: (RecipeEditIntent) -> Void
    let onClose: () -> Void
    @State private var text = ""
    @FocusState private var focused: Bool

    var body: some View {
        let lines = text.split(whereSeparator: \.isNewline)
            .filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }.count
        NavigationStack {
            Form {
                Section {
                    TextField("2 cups flour", text: $text, axis: .vertical)
                        .lineLimit(8...)
                        .focused($focused)
                } header: {
                    Text("One per line. Your server splits each into amount, unit and food, and you check them before they’re added.")
                        .textCase(nil)
                }
            }
            .navigationTitle("Paste ingredients")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", action: onClose) }
                ToolbarItem(placement: .confirmationAction) {
                    if state.isParsing {
                        ProgressView().accessibilityLabel("Reading")
                    } else {
                        Button(lines == 1 ? "Read 1 line" : "Read \(lines) lines") {
                            focused = false
                            onEvent(RecipeEditIntent.ReadPaste(text: text))
                        }
                        .disabled(lines == 0 || state.isOffline)
                    }
                }
            }
            .navigationDestination(isPresented: Binding(
                get: { state.parseReview != nil },
                set: { if !$0 && state.parseReview != nil { onEvent(RecipeEditIntent.DismissParsed.shared) } }
            )) {
                if let review = state.parseReview {
                    ParseReviewList(review: review, onEvent: onEvent, onApplied: onClose)
                }
            }
            .onAppear { focused = text.isEmpty && state.parseReview == nil }
        }
    }
}

/// How the server split each pasted or matched line; the ones it isn't sure of are highlighted.
struct ParseReviewList: View {
    let review: ParseReview
    let onEvent: (RecipeEditIntent) -> Void
    let onApplied: () -> Void

    var body: some View {
        let rows = review.reviewRows
        ScrollView {
            VStack(alignment: .leading, spacing: 8) {
                EditHint(review.isMatch
                    ? "Your server split these into amount, unit and food. Check the highlighted ones."
                    : "Your server split each line. Check the highlighted ones, then add them to the end of the list.")
                    .padding(.bottom, 4)
                ForEach(rows, id: \.index) { row in card(row) }
            }
            .padding(16)
        }
        .background(SimmerlyColor.background)
        .navigationTitle(review.isMatch ? "Check matches" : "Check lines")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button(review.isMatch ? "Update \(rows.count)" : "Add \(rows.count)") {
                    onEvent(RecipeEditIntent.ApplyParsed.shared)
                    onApplied()
                }
                .disabled(rows.isEmpty)
            }
        }
    }

    private func card(_ row: ParseReviewRow) -> some View {
        let flagged = row.needsCheck && !row.asText
        return VStack(alignment: .leading, spacing: 6) {
            Text("“\(row.input)”").font(SimmerlyFont.bodyMedium).lineLimit(2)
            if row.asText {
                EditHint("Kept as plain text. It won’t scale or group on shopping lists.")
            } else {
                FlowLayout(spacing: 6) {
                    if !row.amount.isEmpty { part("Amount", row.amount) }
                    if let food = row.food { part(row.newFood ? "New food" : "Food", food, highlighted: row.newFood) }
                    if !row.note.isEmpty { part("Note", row.note) }
                }
                if flagged {
                    Label(warning(row), systemImage: "questionmark.circle")
                        .font(SimmerlyFont.bodySmall)
                }
            }
            Button(row.asText ? "Split it up" : "Keep as text") {
                onEvent(RecipeEditIntent.ToggleParsedAsText(index: Int32(row.index)))
            }
            .font(SimmerlyFont.labelLarge)
            .tint(SimmerlyColor.primary)
            .frame(minHeight: 36)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(flagged ? SimmerlyColor.tertiaryContainer.opacity(0.5) : .clear, in: RoundedRectangle(cornerRadius: 12))
        .overlay(
            RoundedRectangle(cornerRadius: 12)
                .strokeBorder(flagged ? SimmerlyColor.tertiary : SimmerlyColor.outlineVariant, lineWidth: 1)
        )
    }

    private func warning(_ row: ParseReviewRow) -> LocalizedStringKey {
        if row.newFood { return "New food. Keep as text if it’s not a real ingredient" }
        return row.missingAmount ? "Not sure about the amount" : "Check this one"
    }

    private func part(_ name: LocalizedStringKey, _ value: String, highlighted: Bool = false) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 4) {
            Text(name).font(SimmerlyFont.labelSmall).foregroundStyle(SimmerlyColor.onSurfaceVariant)
            Text(value).font(SimmerlyFont.labelMedium.weight(.semibold))
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 4)
        .background(highlighted ? SimmerlyColor.tertiaryContainer : SimmerlyColor.surfaceContainer, in: RoundedRectangle(cornerRadius: 8))
        .accessibilityElement(children: .combine)
    }
}
