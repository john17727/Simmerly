import SwiftUI

/// What to do from `QuickLookCard`. `onMatch` and `onSeeOriginal` are nil when there's nothing to
/// match or open.
struct QuickLook {
    let onMatch: (() -> Void)?
    /// The server already matched part of the ingredients.
    let someMatched: Bool
    let onSeeOriginal: (() -> Void)?
    let onEdit: () -> Void
    let onDelete: () -> Void
    let onDismiss: () -> Void
}

/// On a recipe that was just imported: servers misread pages, so it's worth a check.
struct QuickLookCard: View {
    let quickLook: QuickLook

    private var message: LocalizedStringKey {
        if quickLook.onMatch == nil { return "Check that the amounts and steps came over right." }
        return quickLook.someMatched
            ? "Some ingredients are plain text. Match them so they scale and group on shopping lists."
            : "The ingredients are plain text for now. Match them so they scale and group on shopping lists."
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 12) {
                Image(systemName: "checkmark.circle").font(.system(size: 18)).accessibilityHidden(true)
                Text("Imported. Give it a quick look")
                    .font(OpenSimmerFont.titleMedium)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .accessibilityAddTraits(.isHeader)
                Button(action: quickLook.onDismiss) {
                    Image(systemName: "xmark")
                        .font(.system(size: 14, weight: .semibold))
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel("Dismiss")
            }
            Text(message).font(OpenSimmerFont.bodyMedium).padding(.trailing, 12)
            if let onMatch = quickLook.onMatch {
                Button(action: onMatch) {
                    HStack {
                        Text("Match ingredients to foods")
                            .font(OpenSimmerFont.bodyMedium.weight(.semibold))
                            .foregroundStyle(OpenSimmerColor.onSurface)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Image(systemName: "chevron.right")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                            .accessibilityHidden(true)
                    }
                    .padding(.horizontal, 16)
                    .frame(minHeight: 48)
                    .background(OpenSimmerColor.surface, in: RoundedRectangle(cornerRadius: 12))
                }
                .padding(.top, 8)
                .padding(.trailing, 12)
            }
            HStack(spacing: 20) {
                Button("Delete it", action: quickLook.onDelete)
                Spacer(minLength: 0)
                if let onSeeOriginal = quickLook.onSeeOriginal { Button("See original", action: onSeeOriginal) }
                Button("Edit", action: quickLook.onEdit)
            }
            .font(OpenSimmerFont.labelLarge)
            .frame(minHeight: 44)
            .padding(.trailing, 12)
        }
        .buttonStyle(.plain)
        .foregroundStyle(OpenSimmerColor.onTertiaryContainer)
        .padding(EdgeInsets(top: 4, leading: 16, bottom: 4, trailing: 4))
        .background(OpenSimmerColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 16))
    }
}
