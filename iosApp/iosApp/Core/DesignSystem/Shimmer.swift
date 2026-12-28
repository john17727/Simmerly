import SwiftUI

/// Port of the Compose shimmer: a highlight band sweeps across placeholder shapes, which are
/// `surfaceContainer` with a `surfaceContainerHighest` highlight.
struct ShimmerFill: View {
    @State private var phase: CGFloat = -1

    var body: some View {
        GeometryReader { proxy in
            OpenSimmerColor.surfaceContainer
                .overlay {
                    LinearGradient(
                        colors: [.clear, OpenSimmerColor.surfaceContainerHighest, .clear],
                        startPoint: .leading,
                        endPoint: .trailing
                    )
                    .frame(width: proxy.size.width)
                    .offset(x: phase * proxy.size.width)
                }
                .clipped()
        }
        .onAppear {
            withAnimation(.linear(duration: 1.2).repeatForever(autoreverses: false)) { phase = 1 }
        }
    }
}
