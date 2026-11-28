import Shared
import SwiftUI

/// Port of CategoriesAndTagsSheet.kt. Chips are display-only for now, as on Android: filtering
/// the recipe list by one is not designed yet.
struct CategoriesAndTagsSheet: View {
    let categories: [Shared.Category]
    let tags: [Tag]
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 4) {
                Text("Categories and tags")
                    .font(SimmerlyFont.titleLarge)
                Text("Tap one to see every recipe that has it.")
                    .font(SimmerlyFont.bodyMedium)
                    .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            }
            .padding(.horizontal, 24)
            .padding(.top, 24)

            VStack(alignment: .leading, spacing: 20) {
                if !categories.isEmpty {
                    group("Categories") {
                        ForEach(categories, id: \.id) {
                            CategoryTagChip(text: $0.name, kind: .category, height: 40, font: SimmerlyFont.labelLarge, horizontalPadding: 14)
                        }
                    }
                }
                if !tags.isEmpty {
                    group("Tags") {
                        ForEach(tags, id: \.id) {
                            CategoryTagChip(text: $0.name, kind: .tag, height: 40, font: SimmerlyFont.labelLarge, horizontalPadding: 14)
                        }
                    }
                }
            }
            .padding(.horizontal, 24)
            .padding(.top, 16)

            Divider().overlay(SimmerlyColor.outlineVariant).padding(.top, 20)
            HStack {
                Spacer()
                Button("Close") { dismiss() }
                    .font(SimmerlyFont.labelLarge)
                    .foregroundStyle(SimmerlyColor.secondary)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
    }

    private func group<Chips: View>(_ title: LocalizedStringKey, @ViewBuilder chips: () -> Chips) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(SimmerlyFont.labelMedium)
                .foregroundStyle(SimmerlyColor.onSurfaceVariant)
            FlowLayout(spacing: 8) { chips() }
        }
    }
}
