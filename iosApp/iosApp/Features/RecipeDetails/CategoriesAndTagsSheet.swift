import Shared
import SwiftUI

/// Port of CategoriesAndTagsSheet.kt. Tapping a chip opens Recipes with only that filter on.
struct CategoriesAndTagsSheet: View {
    let categories: [Category]
    let tags: [Tag]
    let onOrganizerTapped: (OrganizerGroup, Organizer) -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 4) {
                Text("Categories and tags")
                    .font(OpenSimmerFont.titleLarge)
                Text("Tap one to see every recipe that has it.")
                    .font(OpenSimmerFont.bodyMedium)
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            }
            .padding(.horizontal, 24)
            .padding(.top, 24)

            VStack(alignment: .leading, spacing: 20) {
                if !categories.isEmpty {
                    group("Categories") {
                        ForEach(categories, id: \.id) {
                            OrganizerChipButton(group: .Categories, organizer: Organizer(id: $0.id, name: $0.name), height: 40, horizontalPadding: 14, onTap: onOrganizerTapped)
                        }
                    }
                }
                if !tags.isEmpty {
                    group("Tags") {
                        ForEach(tags, id: \.id) {
                            OrganizerChipButton(group: .Tags, organizer: Organizer(id: $0.id, name: $0.name), height: 40, horizontalPadding: 14, onTap: onOrganizerTapped)
                        }
                    }
                }
            }
            .padding(.horizontal, 24)
            .padding(.top, 16)

            Divider().overlay(OpenSimmerColor.outlineVariant).padding(.top, 20)
            HStack {
                Spacer()
                Button("Close") { dismiss() }
                    .font(OpenSimmerFont.labelLarge)
                    .foregroundStyle(OpenSimmerColor.secondary)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .presentationDetents([.medium, .large])
        .presentationBackground(OpenSimmerColor.surfaceContainerLow)
        .presentationDragIndicator(.visible)
    }

    private func group<Chips: View>(_ title: LocalizedStringKey, @ViewBuilder chips: () -> Chips) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(OpenSimmerFont.labelMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            FlowLayout(spacing: 8) { chips() }
        }
    }
}
