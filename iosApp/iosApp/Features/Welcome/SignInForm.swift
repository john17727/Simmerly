import SwiftUI
import Shared

enum SignInColor {
    static let sage = Color(light: OpenSimmerPalette.herbSageDark, dark: OpenSimmerPalette.herbSageLight)
}

/// Everything under the header: the server's address first, then whichever ways of signing in that
/// server turns out to offer. The counterpart of welcome/presentation/SignInForm.kt.
struct SignInForm: View {
    let state: WelcomeState
    @Binding var serverAddress: String
    @Binding var username: String
    @Binding var password: String
    let send: (WelcomeIntent) -> Void

    @FocusState private var focusedField: Field?
    @State private var secretVisible = false

    private enum Field: Hashable {
        case serverAddress, username, secret
    }

    private var usesCredentials: Bool { state.effectiveCredentialType == .CREDENTIALS }

    var body: some View {
        VStack(spacing: 20) {
            addressField
            if state.serverInfo == nil {
                continueButton
            }
            if let provider = state.ssoProviderName?.localized {
                ssoSection(provider: provider)
            }
            if state.showCredentialForm {
                credentialForm
            }
        }
        .animation(.snappy, value: state.showCredentialForm)
        .onChange(of: state.isSigningIn) { _, signingIn in
            if signingIn { focusedField = nil }
        }
    }

    // MARK: Server

    private var isUnreachable: Bool {
        if case .unreachable = state.server.sealedType() { return true }
        return false
    }

    private var isChecking: Bool {
        if case .checking = state.server.sealedType() { return true }
        return false
    }

    private var addressField: some View {
        VStack(alignment: .leading, spacing: 4) {
            SignInField(
                label: "Server Address",
                systemImage: "server.rack",
                isEmpty: serverAddress.isEmpty,
                isError: isUnreachable
            ) {
                TextField("Server Address", text: $serverAddress)
                    .textContentType(.URL)
                    .keyboardType(.URL)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
                    .focused($focusedField, equals: .serverAddress)
                    .submitLabel(state.serverInfo == nil ? .go : .next)
                    .onSubmit {
                        if state.serverInfo == nil {
                            send(WelcomeIntent.OnContinueClicked.shared)
                        } else if state.showCredentialForm {
                            focusedField = usesCredentials ? .username : .secret
                        }
                    }
            } trailing: {
                if isChecking {
                    ProgressView().controlSize(.small)
                }
            }
            // Switch server already checked this address; signing in here is only for it.
            .disabled(state.isLoading || state.isSigningIn || !state.isAddressEditable)

            serverStatus
                .font(OpenSimmerFont.bodySmall)
                .padding(.horizontal, 16)
        }
    }

    @ViewBuilder
    private var serverStatus: some View {
        switch state.server.sealedType() {
        case .unchecked:
            Text("Your Mealie address, like recipes.example.com")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        case .checking:
            Text("Looking for Mealie…")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
        case .unreachable:
            Label("Can't reach Mealie at this address", systemImage: "exclamationmark.circle.fill")
                .foregroundStyle(OpenSimmerColor.error)
        case .found(let foundBox):
            let found = foundBox.value
            Label("Mealie \(found.info.version) found", systemImage: "checkmark.circle.fill")
                .foregroundStyle(SignInColor.sage)
        }
    }

    private var continueButton: some View {
        Button {
            send(WelcomeIntent.OnContinueClicked.shared)
        } label: {
            Text(isChecking ? "Checking…" : "Continue")
        }
        .buttonStyle(SignInButtonStyle(kind: .filled))
        .disabled(!state.isContinueEnabled)
    }

    // MARK: Single sign-on

    private func ssoSection(provider: String) -> some View {
        VStack(spacing: 12) {
            Button {
                send(WelcomeIntent.OnSsoClicked.shared)
            } label: {
                HStack(spacing: 8) {
                    if state.isSigningIn {
                        ProgressView().tint(OpenSimmerColor.onPrimary)
                        Text("Signing in…")
                    } else {
                        Image(systemName: "person.badge.key.fill")
                        Text("Continue with \(provider)")
                    }
                }
            }
            .buttonStyle(SignInButtonStyle(kind: .filled))
            .disabled(state.isLoading || state.isSigningIn)
            // Disabled while signing in, but not greyed out.
            .environment(\.signInButtonStaysLit, state.isSigningIn)

            if state.isSigningIn {
                note("Finishing sign-in with Mealie")
            } else {
                if !state.passwordLoginAllowed {
                    note("This server signs people in with \(provider). Password sign-in is turned off.")
                }
                VStack(spacing: 4) {
                    HStack(spacing: 12) {
                        divider
                        Text("or")
                            .font(OpenSimmerFont.bodySmall)
                            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                        divider
                    }
                    .padding(.horizontal, 8)
                    .accessibilityHidden(true)

                    Button {
                        send(WelcomeIntent.OnToggleOtherWays.shared)
                    } label: {
                        HStack(spacing: 4) {
                            Text(state.passwordLoginAllowed ? "Use a password or API token" : "Use an API token instead")
                            Image(systemName: state.otherWaysExpanded ? "chevron.up" : "chevron.down")
                        }
                        .font(OpenSimmerFont.titleSmall)
                        .foregroundStyle(OpenSimmerColor.onSurface)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    private var divider: some View {
        Rectangle().fill(OpenSimmerColor.outlineVariant).frame(height: 1)
    }

    private func note(_ text: LocalizedStringKey) -> some View {
        Text(text)
            .font(OpenSimmerFont.bodyMedium)
            .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity)
    }

    // MARK: Password and token

    private var credentialForm: some View {
        VStack(spacing: 20) {
            if state.passwordLoginAllowed {
                HStack(spacing: 2) {
                    segment(.CREDENTIALS, title: "Credentials", systemImage: "person.fill")
                    segment(.API_TOKEN, title: "API Token", systemImage: "key.fill")
                }
                .accessibilityElement(children: .contain)
                .accessibilityLabel("Sign in with")
            } else if state.ssoProviderName == nil {
                tokenOnlyNote
            }

            VStack(spacing: 16) {
                if usesCredentials {
                    SignInField(label: "Username/Email", systemImage: "person.fill", isEmpty: username.isEmpty) {
                        TextField("Username/Email", text: $username)
                            .textContentType(.username)
                            .keyboardType(.emailAddress)
                            .autocorrectionDisabled()
                            .textInputAutocapitalization(.never)
                            .focused($focusedField, equals: .username)
                            .submitLabel(.next)
                            .onSubmit { focusedField = .secret }
                    }
                }
                secretField
            }
            .disabled(state.isLoading)

            Button {
                send(WelcomeIntent.OnLoginClicked.shared)
            } label: {
                if state.isLoading {
                    ProgressView().tint(OpenSimmerColor.onPrimary)
                } else {
                    Text("Login")
                }
            }
            // Beside single sign-on this is the second choice, so it steps back.
            .buttonStyle(SignInButtonStyle(kind: state.ssoProviderName == nil ? .filled : .tonal))
            .disabled(!state.isLoginButtonEnabled || state.isLoading)
            .environment(\.signInButtonStaysLit, state.isLoading)
        }
    }

    private func segment(_ type: CredentialType, title: LocalizedStringKey, systemImage: String) -> some View {
        let selected = state.effectiveCredentialType == type
        let leading = type == .CREDENTIALS
        let outer: CGFloat = 20
        let inner: CGFloat = selected ? 20 : 8
        return Button {
            send(WelcomeIntent.OnCredentialTypeChanged(credentialType: type))
        } label: {
            Label(title, systemImage: systemImage)
                .font(OpenSimmerFont.titleSmall)
                .foregroundStyle(selected ? OpenSimmerColor.onPrimary : OpenSimmerColor.onSurface)
                .frame(maxWidth: .infinity, minHeight: 40)
                .background(
                    selected ? OpenSimmerColor.primary : OpenSimmerColor.surfaceContainer,
                    in: UnevenRoundedRectangle(
                        topLeadingRadius: leading ? outer : inner,
                        bottomLeadingRadius: leading ? outer : inner,
                        bottomTrailingRadius: leading ? inner : outer,
                        topTrailingRadius: leading ? inner : outer
                    )
                )
        }
        .buttonStyle(.plain)
        .disabled(state.isLoading)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private var tokenOnlyNote: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: "info.circle")
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
            Text("Password sign-in is turned off on this server. Sign in with an API token from your Mealie profile.")
                .font(OpenSimmerFont.bodyMedium)
                .foregroundStyle(OpenSimmerColor.onSurface)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(OpenSimmerColor.surfaceContainerLow, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(OpenSimmerColor.outlineVariant))
    }

    private var secretField: some View {
        let label: LocalizedStringKey = usesCredentials ? "Password" : "API Token"
        return SignInField(label: label, systemImage: usesCredentials ? "lock.fill" : "key.fill", isEmpty: password.isEmpty) {
            Group {
                if secretVisible {
                    TextField(label, text: $password)
                } else {
                    SecureField(label, text: $password)
                }
            }
            .textContentType(usesCredentials ? .password : nil)
            .autocorrectionDisabled()
            .textInputAutocapitalization(.never)
            .focused($focusedField, equals: .secret)
            .submitLabel(.go)
            .onSubmit { send(WelcomeIntent.OnLoginClicked.shared) }
        } trailing: {
            Button {
                secretVisible.toggle()
            } label: {
                Image(systemName: secretVisible ? "eye" : "eye.slash")
                    .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel(secretVisible ? "Hide" : "Show")
        }
    }
}

/// A bordered field with a leading icon whose label moves onto the border once there is text.
struct SignInField<Content: View, Trailing: View>: View {
    let label: LocalizedStringKey
    let systemImage: String
    let isEmpty: Bool
    var isError = false
    @ViewBuilder let content: () -> Content
    @ViewBuilder let trailing: () -> Trailing

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: systemImage)
                .foregroundStyle(OpenSimmerColor.onSurfaceVariant)
                .frame(width: 24)
                .accessibilityHidden(true)
            content()
                .font(OpenSimmerFont.bodyLarge)
                .foregroundStyle(OpenSimmerColor.onSurface)
            trailing()
        }
        .padding(.leading, 12)
        .padding(.trailing, 8)
        .frame(height: 56)
        .background(OpenSimmerColor.surface, in: RoundedRectangle(cornerRadius: 4))
        .overlay(
            RoundedRectangle(cornerRadius: 4)
                .stroke(isError ? OpenSimmerColor.error : OpenSimmerColor.outline, lineWidth: isError ? 2 : 1)
        )
        .overlay(alignment: .topLeading) {
            if !isEmpty {
                Text(label)
                    .font(OpenSimmerFont.bodySmall)
                    .foregroundStyle(isError ? OpenSimmerColor.error : OpenSimmerColor.onSurfaceVariant)
                    .padding(.horizontal, 4)
                    .background(OpenSimmerColor.surface)
                    .padding(.leading, 12)
                    .offset(y: -8)
                    .accessibilityHidden(true)
            }
        }
    }
}

extension SignInField where Trailing == EmptyView {
    init(
        label: LocalizedStringKey,
        systemImage: String,
        isEmpty: Bool,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self.init(label: label, systemImage: systemImage, isEmpty: isEmpty, content: content, trailing: { EmptyView() })
    }
}

extension EnvironmentValues {
    /// A button that is busy rather than unavailable keeps its colours while disabled.
    @Entry var signInButtonStaysLit = false
}

struct SignInButtonStyle: ButtonStyle {
    enum Kind { case filled, tonal }
    let kind: Kind

    func makeBody(configuration: Configuration) -> some View {
        Content(kind: kind, configuration: configuration)
    }

    private struct Content: View {
        let kind: Kind
        let configuration: Configuration

        @Environment(\.isEnabled) private var isEnabled
        @Environment(\.signInButtonStaysLit) private var staysLit

        private var lit: Bool { isEnabled || staysLit }

        var body: some View {
            configuration.label
                .font(OpenSimmerFont.titleMedium)
                .foregroundStyle(foreground)
                .frame(maxWidth: .infinity, minHeight: 56)
                .background(background, in: Capsule())
                .opacity(configuration.isPressed ? 0.85 : 1)
        }

        private var foreground: Color {
            guard lit else { return OpenSimmerColor.onSurface.opacity(0.38) }
            return kind == .filled ? OpenSimmerColor.onPrimary : OpenSimmerColor.onPrimaryContainer
        }

        private var background: Color {
            guard lit else { return OpenSimmerColor.onSurface.opacity(0.1) }
            return kind == .filled ? OpenSimmerColor.primary : OpenSimmerColor.primaryContainer
        }
    }
}
