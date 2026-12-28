import Shared
import SwiftUI

struct RecipeCard: View {
    let recipe: RecipeSummary
    var selected = false
    /// "Made 3 weeks ago", shown under the name while the list is sorted by last made.
    var madeLabel: String? = nil
    /// Nil leaves the heart out, for lists that don't support favoriting.
    var onFavoriteToggled: ((Bool) -> Void)? = nil
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack(alignment: .center, spacing: 16) {
                RemoteImage(
                    url: recipe.image,
                    targetSize: CGSize(width: 100, height: 100)
                ) {
                    RoundedRectangle(cornerRadius: 8).fill(
                        OpenSimmerColor.surfaceContainer
                    )
                }
                .frame(width: 100, height: 100)
                .clipShape(RoundedRectangle(cornerRadius: 8))

                VStack(alignment: .leading, spacing: 8) {
                    Text(recipe.name)
                        .font(OpenSimmerFont.titleMedium)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                        .multilineTextAlignment(.leading)

                    RecipeLimitedMetaRow(rating: recipe.rating, totalTime: recipe.totalTime)

                    if let madeLabel {
                        Label(madeLabel, systemImage: "fork.knife")
                            .font(OpenSimmerFont.labelMedium)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }

                    TagRow(tags: recipe.tags)
                }
                .padding(.trailing, onFavoriteToggled == nil ? 0 : 32)

                Spacer(minLength: 0)
            }
            .padding(10)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .background(
            selected ? OpenSimmerColor.secondaryContainer.opacity(0.4) : OpenSimmerColor.surfaceContainerLow,
            in: RoundedRectangle(cornerRadius: 12)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 12).strokeBorder(
                selected ? OpenSimmerColor.primary : OpenSimmerColor.outlineVariant,
                lineWidth: 1
            )
        )
        .overlay(alignment: .topTrailing) {
            if let onFavoriteToggled {
                Button { onFavoriteToggled(!recipe.isFavorite) } label: {
                    Image(systemName: recipe.isFavorite ? "heart.fill" : "heart")
                        .font(.system(size: 20))
                        .foregroundStyle(recipe.isFavorite ? OpenSimmerColor.secondary : OpenSimmerColor.onSurfaceVariant)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .padding(.top, 2)
                .padding(.trailing, 2)
                .accessibilityLabel(recipe.isFavorite ? "Remove from favorites" : "Add to favorites")
            }
        }
    }
}

struct RecipeCardSkeleton: View {
    var body: some View {
        HStack(spacing: 16) {
            ShimmerFill()
                .frame(width: 100, height: 100)
                .clipShape(RoundedRectangle(cornerRadius: 12))
            VStack(alignment: .leading, spacing: 8) {
                ShimmerFill()
                    .frame(height: 18)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                ShimmerFill()
                    .frame(width: 80, height: 14)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
            }
        }
        .padding(10)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .accessibilityHidden(true)
    }
}

// MARK: - Previews

@MainActor private let recipe =
    RecipeSummary(
        id: "1",
        name: "Recipe 1",
        image: "",
        tags: [],
        categories: [],
        rating: 4.5,
        totalTime: "1 hr 20 min",
        prepTime: "20 min",
        performTime: "1 hr",
        description: "Recip1 is delicious",
        isFavorite: false,
        lastMade: nil
    )

#Preview {
    RecipeCard(recipe: recipe, onTap: {})
}
