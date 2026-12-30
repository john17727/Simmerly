import Shared
import SwiftUI

/// A recipe already saved from the link about to be imported. The photo comes from outside, since the
/// app and its share extension load images differently.
struct DuplicateCard<Photo: View>: View {
    let recipe: ExistingRecipe
    let onOpen: () -> Void
    @ViewBuilder let photo: Photo

    var body: some View {
        VStack(alignment: .trailing, spacing: 12) {
            HStack(spacing: 12) {
                photo
                    .frame(width: 64, height: 64)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text("You already have this one").font(OpenSimmerFont.bodyMedium.weight(.semibold))
                    Text("\(recipe.name) was imported from the same link on \(day).").font(OpenSimmerFont.bodyMedium)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            Button("Open that recipe", action: onOpen)
                .font(OpenSimmerFont.labelLarge)
                .tonalButton(container: OpenSimmerColor.surface, content: OpenSimmerColor.onSurface)
        }
        .foregroundStyle(OpenSimmerAmber.content)
        .tint(OpenSimmerAmber.content)
        .padding(12)
        .background(OpenSimmerAmber.container, in: RoundedRectangle(cornerRadius: 12))
    }

    private var day: String {
        let date = Date(timeIntervalSince1970: recipe.addedAtSeconds)
        let thisYear = Calendar.current.isDate(date, equalTo: .now, toGranularity: .year)
        return date.formatted(thisYear ? .dateTime.month().day() : .dateTime.month().day().year())
    }
}
