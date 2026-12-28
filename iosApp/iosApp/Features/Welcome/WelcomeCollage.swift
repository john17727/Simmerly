import SwiftUI

/// Decorative image collage ported from welcome/presentation/WelcomeCollage.kt: five columns bled
/// past the edge, three rows on a phone and four beside the form.
struct WelcomeCollage: View {
    enum Style { case compact, expanded }

    let style: Style
    /// Width of the area the collage sits in; the grid itself is wider.
    let width: CGFloat

    private let columns = 5

    private var gap: CGFloat { style == .compact ? 8 : 10 }
    private var leadingBleed: CGFloat { style == .compact ? width / 8 : 56 }
    private var trailingBleed: CGFloat { style == .compact ? width / 8 : -32 }
    private var cellSize: CGFloat {
        max(0, (width + leadingBleed + trailingBleed - gap * CGFloat(columns - 1)) / CGFloat(columns))
    }

    private var rows: [[Cell]] {
        var rows: [[Cell]] = [
            [.square("recipe_1"), .block(OpenSimmerColor.secondaryContainer), .square("recipe_5"), .square("recipe_7"), .square("recipe_10")],
            [.square("recipe_2"), .logo, .block(OpenSimmerColor.primary), .circle("recipe_8"), .square("recipe_11")],
            [.block(OpenSimmerColor.tertiary), .circle("recipe_3"), .square("recipe_6"), .square("recipe_9"), .block(OpenSimmerColor.tertiaryContainer)],
        ]
        if style == .expanded {
            rows.append([.square("recipe_12"), .dot(OpenSimmerColor.secondaryContainer), .circle("recipe_13"), .block(OpenSimmerColor.tertiary), .square("recipe_14")])
        }
        return rows
    }

    var body: some View {
        VStack(spacing: gap) {
            ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                HStack(spacing: gap) {
                    ForEach(Array(row.enumerated()), id: \.offset) { _, cell in
                        view(for: cell)
                            .frame(width: cellSize, height: cellSize)
                    }
                }
            }
        }
        .fixedSize()
        .offset(x: (trailingBleed - leadingBleed) / 2)
        .frame(width: width)
        .clipped()
        .accessibilityElement(children: .ignore)
        .accessibilityHidden(true)
    }

    private enum Cell {
        case square(String)
        case circle(String)
        case block(Color)
        case dot(Color)
        case logo
    }

    @ViewBuilder
    private func view(for cell: Cell) -> some View {
        switch cell {
        case .square(let name):
            photo(name).clipShape(RoundedRectangle(cornerRadius: 12))
        case .circle(let name):
            photo(name).clipShape(Circle())
        case .block(let color):
            RoundedRectangle(cornerRadius: 12).fill(color)
        case .dot(let color):
            Circle().fill(color)
        case .logo:
            Image("LaunchLogo")
                .renderingMode(.template)
                .resizable()
                .aspectRatio(contentMode: .fit)
                .frame(width: cellSize * 0.56, height: cellSize * 0.56)
                .foregroundStyle(OpenSimmerColor.primary)
        }
    }

    private func photo(_ name: String) -> some View {
        Image(name)
            .resizable()
            .aspectRatio(contentMode: .fill)
            .frame(width: cellSize, height: cellSize)
    }
}

#Preview {
    WelcomeCollage(style: .compact, width: 390)
}
