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
                    .font(OpenSimmerFont.titleLarge)
                Text(recipeTitle)
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .multilineTextAlignment(.center)
            .padding(.top, 24)

            HStack(spacing: 4) {
                ForEach(1...5, id: \.self) { star in
                    Button { draft = star } label: {
                        Image(systemName: star <= draft ? "star.fill" : "star")
                            .font(.system(size: 40))
                            .foregroundStyle(star <= draft ? OpenSimmerColor.secondary : OpenSimmerColor.outline)
                            .frame(width: 56, height: 56)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(star == 1 ? "1 star" : "\(star) stars")
                    .accessibilityAddTraits(star == draft ? .isSelected : [])
                }
            }
            .padding(.top, 16)

            Text(Self.words[draft])
                .font(OpenSimmerFont.bodyLarge.weight(.medium))
                .foregroundStyle(draft == 0 ? OpenSimmerColor.onSurfaceVariant : OpenSimmerColor.onSurface)
                .padding(.top, 4)
                .accessibilityAddTraits(.updatesFrequently)

            Text("This is your own rating. The stars on the recipe show the average of everyone’s ratings.")
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
                .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
                .padding(.horizontal, 24)
                .padding(.top, 16)

            Divider().overlay(OpenSimmerColor.outlineVariant).padding(.top, 16)

            HStack(spacing: 8) {
                if draft > 0 {
                    Button("Clear rating") { draft = 0 }
                        .foregroundStyle(OpenSimmerColor.secondary)
                }
                Spacer()
                Button("Cancel") { dismiss() }
                    .foregroundStyle(OpenSimmerColor.secondary)
                Button {
                    onSave(draft > 0 ? Double(draft) : nil)
                    dismiss()
                } label: {
                    Text("Save")
                        .font(OpenSimmerFont.labelLarge)
                        .foregroundStyle(OpenSimmerColor.onPrimary)
                        .padding(.horizontal, 24)
                        .padding(.vertical, 12)
                        .background(OpenSimmerColor.primary, in: Capsule())
                }
            }
            .font(OpenSimmerFont.labelLarge)
            .buttonStyle(.plain)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .presentationDetents([.height(440)])
        .presentationBackground(OpenSimmerColor.surfaceContainerLow)
        .presentationDragIndicator(.visible)
    }
}
