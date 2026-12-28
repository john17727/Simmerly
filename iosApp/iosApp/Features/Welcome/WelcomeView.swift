import SwiftUI
import Shared

struct WelcomeView: View {
    let state: WelcomeState
    @Binding var serverAddress: String
    @Binding var username: String
    @Binding var password: String
    let send: (WelcomeIntent) -> Void

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    var body: some View {
        GeometryReader { geometry in
            if horizontalSizeClass == .regular {
                expandedLayout(size: geometry.size)
            } else {
                compactLayout(size: geometry.size)
            }
        }
        .background(OpenSimmerColor.surface)
        // Opened by Switch server over the signed-in app: closing it goes back there untouched.
        .overlay(alignment: .topLeading) {
            if state.switching {
                Button {
                    send(WelcomeIntent.OnSwitchClosed.shared)
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(OpenSimmerColor.onSurface)
                        .frame(width: 44, height: 44)
                        .background(OpenSimmerColor.surfaceContainerHigh, in: Circle())
                }
                .accessibilityLabel(String(localized: "Close, stay on the current server"))
                // The same rule as WelcomeViewModel: not while a sign-in is finishing.
                .disabled(state.isLoading || state.sso == .Exchanging)
                .padding(.leading, 16)
                .padding(.top, 8)
            }
        }
    }

    private func compactLayout(size: CGSize) -> some View {
        ScrollView {
            VStack(spacing: 0) {
                WelcomeCollage(style: .compact, width: size.width)
                    .padding(.vertical, 16)
                header
                Spacer(minLength: 16)
                form.padding(16)
                Spacer(minLength: 8)
            }
            .frame(maxWidth: .infinity, minHeight: size.height)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollDismissesKeyboard(.interactively)
        .background { wash(from: .top, to: .bottom, tintEnd: 0.4, surfaceStart: 0.72) }
    }

    private func expandedLayout(size: CGSize) -> some View {
        let paneWidth = size.width / 2
        let gutter: CGFloat = paneWidth >= 500 ? 76 : 24
        return HStack(spacing: 0) {
            centered(height: size.height) {
                VStack(spacing: 32) {
                    WelcomeCollage(style: .expanded, width: paneWidth)
                    header
                }
                .padding(.vertical, 24)
            }
            .frame(width: paneWidth)

            centered(height: size.height) {
                VStack(alignment: .leading, spacing: 24) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Sign in")
                            .font(OpenSimmerFont.headlineLarge)
                            .foregroundStyle(OpenSimmerColor.onSurface)
                        Group {
                            if state.serverInfo == nil {
                                Text("Start with the address of your Mealie server.")
                            } else {
                                Text("Connected to \(state.serverAddress.trimmingCharacters(in: .whitespaces)).")
                            }
                        }
                        .font(OpenSimmerFont.bodyMedium)
                        .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    }
                    form
                }
                .frame(maxWidth: 436)
                .padding(.horizontal, gutter)
                .padding(.vertical, 32)
            }
            .frame(width: paneWidth)
        }
        .background { wash(from: .leading, to: .trailing, tintEnd: 0.3, surfaceStart: 0.54) }
    }

    /// Centers its content vertically, and scrolls once it no longer fits.
    private func centered(height: CGFloat, @ViewBuilder content: () -> some View) -> some View {
        ScrollView {
            content()
                .frame(maxWidth: .infinity, minHeight: height)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollDismissesKeyboard(.interactively)
    }

    /// The faint accent wash the screen fades out of.
    private func wash(from start: UnitPoint, to end: UnitPoint, tintEnd: CGFloat, surfaceStart: CGFloat) -> some View {
        let tint = OpenSimmerColor.surface.mix(with: OpenSimmerColor.primaryContainer, by: 0.4)
        return LinearGradient(
            stops: [
                .init(color: tint, location: 0),
                .init(color: tint, location: tintEnd),
                .init(color: OpenSimmerColor.surface, location: surfaceStart),
                .init(color: OpenSimmerColor.surface, location: 1),
            ],
            startPoint: start,
            endPoint: end
        )
        .ignoresSafeArea()
    }

    private var header: some View {
        VStack(spacing: 10) {
            Text("Welcome to OpenSimmer")
                .font(OpenSimmerFont.displayMedium)
                .foregroundStyle(OpenSimmerColor.onSurface)
            Text("Your self-hosted recipe nook.")
                .font(OpenSimmerFont.bodyLarge)
                .foregroundStyle(SignInColor.sage)
        }
        .multilineTextAlignment(.center)
        .padding(.horizontal, 16)
    }

    private var form: some View {
        SignInForm(
            state: state,
            serverAddress: $serverAddress,
            username: $username,
            password: $password,
            send: send
        )
    }
}
