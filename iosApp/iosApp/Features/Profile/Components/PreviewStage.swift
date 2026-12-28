import SwiftUI

/// The stage behind a settings preview: a soft accent gradient with the sample floating on a card
/// and a centered caption under it. Mirrors profile/presentation/components/PreviewStage.kt and is
/// shared by Appearance, Amounts and Reminders on iPhone and iPad.
struct PreviewStage<Content: View>: View {
    let caption: String
    var cardSpacing: CGFloat = 0
    var cardPadding = EdgeInsets(top: 12, leading: 14, bottom: 12, trailing: 14)
    @ViewBuilder let content: Content

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let dark = colorScheme == .dark
        VStack(spacing: 8) {
            VStack(alignment: .leading, spacing: cardSpacing) {
                content
            }
            .padding(cardPadding)
            .frame(maxWidth: .infinity, alignment: .leading)
            // Opaque on purpose, as on Android: white at 92% laid over the stage's end color.
            .background(
                dark ? OpenSimmerColor.surfaceContainerLow : Color.white.opacity(0.92),
                in: RoundedRectangle(cornerRadius: 16)
            )
            .background(dark ? Color.clear : OpenSimmerColor.surfaceContainerHigh, in: RoundedRectangle(cornerRadius: 16))
            .shadow(color: .black.opacity(dark ? 0.3 : 0.12), radius: dark ? 3 : 2, y: 1)
            Text(caption)
                .font(OpenSimmerFont.bodySmall)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
        }
        .padding(16)
        .background {
            CSSLinearGradient(angle: 160, from: OpenSimmerColor.primaryContainer, to: OpenSimmerColor.surfaceContainerHigh, endStop: 0.7)
                .clipShape(RoundedRectangle(cornerRadius: 20))
        }
    }
}

/// A CSS `linear-gradient(<angle>deg, from 0%, to <endStop>)`: 0° points up, angles turn
/// clockwise, and the gradient line is sized so its ends touch the box's far corners.
struct CSSLinearGradient: View {
    let angle: Double
    let from: Color
    let to: Color
    let endStop: CGFloat

    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            let rad = angle * .pi / 180
            let dx = sin(rad)
            let dy = -cos(rad)
            let half = (abs(size.width * dx) + abs(size.height * dy)) / 2
            // Unit points relative to the box, from the center out along the angle.
            let start = UnitPoint(
                x: 0.5 - dx * half / max(size.width, 1),
                y: 0.5 - dy * half / max(size.height, 1)
            )
            let end = UnitPoint(
                x: 0.5 + dx * half / max(size.width, 1),
                y: 0.5 + dy * half / max(size.height, 1)
            )
            LinearGradient(
                stops: [.init(color: from, location: 0), .init(color: to, location: endStop), .init(color: to, location: 1)],
                startPoint: start,
                endPoint: end
            )
        }
    }
}
