import SwiftUI

/// Port of RateRecipeSheet.kt: pick 1-5 stars, then Save; "Clear rating" removes the user's own.
struct RateRecipeSheet: View {
    let recipeTitle: String
    let currentRating: Double?
    /// A whole number of stars, or nil to clear.
    let onSave: (Double?) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var draft: Int

    private static let words = [
        String(localized: "Tap a star to rate"),
        String(localized: "Not for us"),
        String(localized: "It was fine"),
        String(localized: "Good"),
        String(localized: "Really good"),
        String(localized: "A keeper"),
    ]

    init(recipeTitle: String, currentRating: Double?, onSave: @escaping (Double?) -> Void) {
        self.recipeTitle = recipeTitle
        self.currentRating = currentRating
        self.onSave = onSave
        _draft = State(initialValue: Int((currentRating ?? 0).rounded()))
    }

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 4) {
                Text("Rate this recipe")
                    .font(SimmerlyFont.titleLarge)
                Text(recipeTitle)
                    .font(SimmerlyFont.bodyMedium)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
            .multilineTextAlignment(.center)
            .padding(.top, 24)

            HStack(spacing: 4) {
                ForEach(1...5, id: \.self) { star in
                    Button { draft = star } label: {
                        Image(systemName: star <= draft ? "star.fill" : "star")
                            .font(.system(size: 40))
                            .foregroundStyle(star <= draft ? SimmerlyColor.secondary : SimmerlyColor.outline)
                            .frame(width: 56, height: 56)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(star == 1 ? "1 star" : "\(star) stars")
                    .accessibilityAddTraits(star == draft ? .isSelected : [])
                }
            }
            .padding(.top, 16)

            Text(Self.words[draft])
                .font(SimmerlyFont.bodyLarge.weight(.medium))
                .foregroundStyle(draft == 0 ? SimmerlyColor.onSurfaceVariant : SimmerlyColor.onSurface)
                .padding(.top, 4)
                .accessibilityAddTraits(.updatesFrequently)

            Text("This is your own rating. The stars on the recipe show the average of everyone’s ratings.")
                .font(SimmerlyFont.bodySmall)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(SimmerlyColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
                .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(SimmerlyColor.outlineVariant, lineWidth: 1))
                .padding(.horizontal, 24)
                .padding(.top, 16)

            Divider().overlay(SimmerlyColor.outlineVariant).padding(.top, 16)

            HStack(spacing: 8) {
                if draft > 0 {
                    Button("Clear rating") { draft = 0 }
                        .foregroundStyle(SimmerlyColor.secondary)
                }
                Spacer()
                Button("Cancel") { dismiss() }
                    .foregroundStyle(SimmerlyColor.secondary)
                Button {
                    onSave(draft > 0 ? Double(draft) : nil)
                    dismiss()
                } label: {
                    Text("Save")
                        .font(SimmerlyFont.labelLarge)
                        .foregroundStyle(SimmerlyColor.onPrimary)
                        .padding(.horizontal, 24)
                        .padding(.vertical, 12)
                        .background(SimmerlyColor.primary, in: Capsule())
                }
            }
            .font(SimmerlyFont.labelLarge)
            .buttonStyle(.plain)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .presentationDetents([.height(440)])
        .presentationDragIndicator(.visible)
    }
}
