import SwiftUI

struct SplashView: View {
    var body: some View {
        ZStack {
            OpenSimmerColor.surface.ignoresSafeArea()
            Image("LaunchLogo")
                .renderingMode(.template)
                .resizable()
                .aspectRatio(contentMode: .fit)
                .frame(minWidth: 100, idealWidth: 125, maxWidth: 150, minHeight: 100, idealHeight: 125, maxHeight: 150)
                .foregroundStyle(OpenSimmerColor.primary)
                .accessibilityLabel("OpenSimmer Logo")
        }
    }
}

#Preview {
    SplashView()
}
