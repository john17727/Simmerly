import SwiftUI
import Shared

/// Ports of recipes/presentation/shared/RecipeSharedUI.kt.

struct TagChip: View {
    let name: String

    var body: some View {
        Text(name)
            .font(OpenSimmerFont.bodySmall)
            .foregroundStyle(OpenSimmerColor.onTertiaryContainer)
            .padding(.vertical, 4)
            .padding(.horizontal, 8)
            .background(OpenSimmerColor.tertiaryContainer, in: RoundedRectangle(cornerRadius: 8))
            .overlay(
                RoundedRectangle(cornerRadius: 8).strokeBorder(OpenSimmerColor.tertiary, lineWidth: 1)
            )
    }
}

struct TagRow: View {
    let tags: [Tag]

    var body: some View {
        if !tags.isEmpty {
            FlowLayout(spacing: 8) {
                ForEach(tags, id: \.id) { tag in
                    TagChip(name: tag.name)
                }
            }
        }
    }
}

/// Port of RatingStars: five stars, filled up to the rating rounded to the nearest whole star,
/// followed by the number. An unrated recipe still shows five empty stars.
struct RatingStars: View {
    let rating: Double?

    var body: some View {
        let filled = Int((rating ?? 0).rounded())
        HStack(spacing: 0) {
            ForEach(1...5, id: \.self) { index in
                Image(systemName: "star.fill")
                    .font(.system(size: 14))
                    .frame(width: 16, height: 16)
                    .foregroundStyle(index <= filled ? OpenSimmerColor.secondary : OpenSimmerColor.outline)
            }
            if let rating {
                Text(rating.formatted(.number.precision(.fractionLength(0...1))))
                    .font(OpenSimmerFont.bodyMedium.weight(.semibold))
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .padding(.leading, 6)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(rating.map { "Rated \($0.formatted(.number.precision(.fractionLength(0...1)))) out of 5" } ?? "Not rated")
    }
}

/// Port of RecipeLimitedMetaRow: stars plus the total time, as shown on a list card.
struct RecipeLimitedMetaRow: View {
    let rating: Double?
    let totalTime: String?

    var body: some View {
        HStack(spacing: 8) {
            RatingStars(rating: rating)
            if let totalTime {
                HStack(spacing: 4) {
                    Image(systemName: "timer")
                        .font(.system(size: 14))
                        .foregroundStyle(OpenSimmerColor.primary)
                    Text(totalTime)
                        .font(OpenSimmerFont.bodySmall)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                }
            }
        }
    }
}

private struct MetaItem: View {
    let systemImage: String
    let text: String
    let tint: Color

    var body: some View {
        HStack(spacing: 4) {
            Image(systemName: systemImage)
                .font(.system(size: 12))
                .foregroundStyle(tint)
            Text(text)
                .font(OpenSimmerFont.bodySmall)
        }
    }
}

// MARK: - Details: rating, times, categories and tags

/// Port of RatingChip: a pill with five stars, the value (or "Rate") and a chevron. Tapping opens
/// the rate sheet.
struct RatingPill: View {
    let rating: Double?
    let action: () -> Void

    var body: some View {
        let filled = Int((rating ?? 0).rounded()).clamped(to: 0...5)
        Button(action: action) {
            HStack(spacing: 8) {
                HStack(spacing: 2) {
                    ForEach(1...5, id: \.self) { index in
                        Image(systemName: "star.fill")
                            .font(.system(size: 17))
                            .foregroundStyle(index <= filled ? OpenSimmerColor.secondary : OpenSimmerColor.outline)
                    }
                }
                if let rating {
                    Text(rating.formatted(.number.precision(.fractionLength(1))))
                        .font(OpenSimmerFont.bodyLarge.weight(.medium))
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                } else {
                    Text("Rate")
                        .font(OpenSimmerFont.labelLarge)
                        .foregroundStyle(OpenSimmerColor.secondary)
                }
                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(rating == nil ? OpenSimmerColor.secondary : OpenSimmerColor.onSurfaceVariant)
            }
            .padding(.leading, 12)
            .padding(.trailing, 8)
            .frame(height: 36)
            .background(OpenSimmerColor.surfaceContainer, in: Capsule())
            .frame(minHeight: 44)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(
            rating.map { "Your rating: \(Int($0.rounded())) out of 5. Change rating" } ?? "Not rated yet. Rate this recipe"
        )
    }
}

/// Port of RatingInput, used where there is room for it (iPad): five tappable stars; tapping the
/// star that matches the current rating clears it.
struct RatingInput: View {
    let rating: Double?
    let onChange: (Double?) -> Void

    var body: some View {
        let current = Int((rating ?? 0).rounded())
        HStack(spacing: 0) {
            ForEach(1...5, id: \.self) { index in
                Button {
                    onChange(index == current ? nil : Double(index))
                } label: {
                    Image(systemName: "star.fill")
                        .font(.system(size: 24))
                        .foregroundStyle(index <= current ? OpenSimmerColor.secondary : OpenSimmerColor.outline)
                        .frame(width: 36, height: 36)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(index == 1 ? "1 star" : "\(index) stars")
            }
            if let rating {
                Text(rating.formatted(.number.precision(.fractionLength(0...1))))
                    .font(OpenSimmerFont.bodyLarge.weight(.semibold))
                    .padding(.leading, 8)
            }
            Text(rating == nil ? "Not rated yet" : "Your rating")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .padding(.leading, 8)
        }
    }
}

/// Port of RecipeTimes' compact form: icon + value for Total, Prep and Cook.
struct RecipeTimesInline: View {
    let totalTime: String?
    let prepTime: String?
    let cookTime: String?

    var body: some View {
        HStack(spacing: 14) {
            item("timer", String(localized: "Total time"), totalTime)
            item("fork.knife", String(localized: "Prep time"), prepTime)
            item("flame", String(localized: "Cook time"), cookTime)
        }
    }

    @ViewBuilder
    private func item(_ icon: String, _ label: String, _ value: String?) -> some View {
        if let value {
            HStack(spacing: 4) {
                Image(systemName: icon)
                    .font(.system(size: 15))
                    .foregroundStyle(OpenSimmerColor.primary)
                Text(value)
                    .font(OpenSimmerFont.labelLarge)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(label) \(value)")
        }
    }
}

/// Port of RecipeTimes' block form for wide layouts: a bordered row of Total / Prep / Cook cells.
struct RecipeTimesBlock: View {
    let totalTime: String?
    let prepTime: String?
    let cookTime: String?

    var body: some View {
        let cells: [(String, String, String, Bool)] = [
            ("timer", String(localized: "Total"), totalTime, true),
            ("fork.knife", String(localized: "Prep"), prepTime, false),
            ("flame", String(localized: "Cook"), cookTime, false),
        ].compactMap { icon, label, value, highlight in
            value.map { (icon, label, $0, highlight) }
        }
        if !cells.isEmpty {
            HStack(spacing: 0) {
                ForEach(Array(cells.enumerated()), id: \.offset) { index, cell in
                    VStack(alignment: .leading, spacing: 4) {
                        Label(cell.1, systemImage: cell.0)
                            .font(OpenSimmerFont.labelMedium)
                            .foregroundStyle(cell.3 ? OpenSimmerColor.onPrimaryContainer : OpenSimmerColor.onSurfaceVariant)
                        Text(cell.2)
                            .font(OpenSimmerFont.bodyLarge.weight(.semibold))
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(cell.3 ? OpenSimmerColor.primaryContainer.opacity(0.4) : Color.clear)
                    .overlay(alignment: .leading) {
                        if index > 0 { Rectangle().fill(OpenSimmerColor.outlineVariant).frame(width: 1) }
                    }
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).strokeBorder(OpenSimmerColor.outlineVariant, lineWidth: 1))
        }
    }
}

enum CategoryTagChipKind { case category, tag, more }

/// Port of CategoryTagChip: category = primaryContainer, tag = tertiaryContainer with a border,
/// more = a plain "+N".
struct CategoryTagChip: View {
    let text: String
    let kind: CategoryTagChipKind
    var height: CGFloat = 28
    var font: Font = OpenSimmerFont.labelMedium
    var horizontalPadding: CGFloat = 10

    var body: some View {
        Text(text)
            .font(font.weight(.medium))
            .foregroundStyle(foreground)
            .padding(.horizontal, horizontalPadding)
            .frame(height: height)
            .background(background, in: RoundedRectangle(cornerRadius: 8))
            .overlay {
                if kind == .tag {
                    RoundedRectangle(cornerRadius: 8).strokeBorder(OpenSimmerColor.tertiary, lineWidth: 1)
                }
            }
    }

    private var foreground: Color {
        switch kind {
        case .category: OpenSimmerColor.onPrimaryContainer
        case .tag: OpenSimmerColor.onTertiaryContainer
        case .more: OpenSimmerColor.onSurfaceVariant
        }
    }

    private var background: Color {
        switch kind {
        case .category: OpenSimmerColor.primaryContainer
        case .tag: OpenSimmerColor.tertiaryContainer
        case .more: OpenSimmerColor.surface
        }
    }
}

/// A category or tag that opens Recipes with only that filter on.
struct OrganizerChipButton: View {
    let group: OrganizerGroup
    let organizer: Organizer
    let height: CGFloat
    let horizontalPadding: CGFloat
    let onTap: (OrganizerGroup, Organizer) -> Void

    var body: some View {
        Button { onTap(group, organizer) } label: {
            CategoryTagChip(
                text: organizer.name,
                kind: group == .Categories ? .category : .tag,
                height: height,
                font: OpenSimmerFont.labelLarge,
                horizontalPadding: horizontalPadding
            )
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityHint(
            group == .Categories ? "Show all \(organizer.name) recipes" : "Show all recipes tagged \(organizer.name)"
        )
    }
}

/// Port of HeroCategoryTagChips: the first category, the first tag and "+N" for the rest (the
/// first two tags when there is no category). The whole group is one button.
struct HeroCategoryTagChips: View {
    let categories: [Category]
    let tags: [Tag]
    let onTap: () -> Void

    var body: some View {
        let shownCategories = Array(categories.prefix(1))
        let shownTags = Array(tags.prefix(shownCategories.isEmpty ? 2 : 1))
        let hidden = categories.count + tags.count - shownCategories.count - shownTags.count
        if !shownCategories.isEmpty || !shownTags.isEmpty {
            Button(action: onTap) {
                HStack(spacing: 6) {
                    ForEach(shownCategories, id: \.id) { CategoryTagChip(text: $0.name, kind: .category) }
                    ForEach(shownTags, id: \.id) { CategoryTagChip(text: $0.name, kind: .tag) }
                    if hidden > 0 { CategoryTagChip(text: "+\(hidden)", kind: .more) }
                }
                .shadow(color: .black.opacity(0.18), radius: 2, y: 1)
                .padding(4)
                .frame(minHeight: 44, alignment: .bottom)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Self.label(shownCategories.map(\.name) + shownTags.map(\.name), hidden: hidden))
            .accessibilityHint("Show all categories and tags")
        }
    }

    private static func label(_ names: [String], hidden: Int) -> String {
        let shown: String = names.joined(separator: ", ")
        if hidden > 0 { return String(localized: "Categories and tags: \(shown), and \(hidden) more") }
        return String(localized: "Categories and tags: \(shown)")
    }
}

/// Port of CategoriesAndTags: labelled rows of chips, for the wide summary.
struct CategoriesAndTagsRows: View {
    let categories: [Category]
    let tags: [Tag]
    let onOrganizerTapped: (OrganizerGroup, Organizer) -> Void

    var body: some View {
        if !categories.isEmpty || !tags.isEmpty {
            VStack(alignment: .leading, spacing: 12) {
                Divider().overlay(OpenSimmerColor.outlineVariant)
                if !categories.isEmpty {
                    row(categories.count == 1 ? "Category" : "Categories") {
                        ForEach(categories, id: \.id) {
                            OrganizerChipButton(group: .Categories, organizer: Organizer(id: $0.id, name: $0.name), height: 32, horizontalPadding: 12, onTap: onOrganizerTapped)
                        }
                    }
                }
                if !tags.isEmpty {
                    row("Tags") {
                        ForEach(tags, id: \.id) {
                            OrganizerChipButton(group: .Tags, organizer: Organizer(id: $0.id, name: $0.name), height: 32, horizontalPadding: 12, onTap: onOrganizerTapped)
                        }
                    }
                }
            }
        }
    }

    private func row<Chips: View>(_ title: LocalizedStringKey, @ViewBuilder chips: () -> Chips) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Text(title)
                .font(OpenSimmerFont.labelMedium)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(width: 80, alignment: .leading)
                .padding(.top, 8)
            FlowLayout(spacing: 8) { chips() }
        }
    }
}

extension Comparable {
    fileprivate func clamped(to range: ClosedRange<Self>) -> Self { min(max(self, range.lowerBound), range.upperBound) }
}

/// Minimal flow layout for tag chips — SwiftUI has no built-in wrap-on-overflow HStack.
struct FlowLayout: Layout {
    var spacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? .infinity
        var rowWidth: CGFloat = 0
        var totalHeight: CGFloat = 0
        var rowHeight: CGFloat = 0

        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if rowWidth + size.width > width, rowWidth > 0 {
                totalHeight += rowHeight + spacing
                rowWidth = 0
                rowHeight = 0
            }
            rowWidth += size.width + spacing
            rowHeight = max(rowHeight, size.height)
        }
        totalHeight += rowHeight
        return CGSize(width: width == .infinity ? rowWidth : width, height: totalHeight)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX
        var y = bounds.minY
        var rowHeight: CGFloat = 0

        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if x + size.width > bounds.maxX, x > bounds.minX {
                x = bounds.minX
                y += rowHeight + spacing
                rowHeight = 0
            }
            subview.place(at: CGPoint(x: x, y: y), proposal: .unspecified)
            x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
        }
    }
}
