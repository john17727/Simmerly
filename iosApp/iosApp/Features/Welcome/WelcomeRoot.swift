import AuthenticationServices
import SwiftUI
import Shared

/// A sign-in page waiting to be opened; each request is its own, even for the same address.
struct AuthorizationRequest: Equatable {
    let id = UUID()
    let url: URL
}

@MainActor
@Observable
final class WelcomeModel {
    private let vm: WelcomeViewModel
    private(set) var state: WelcomeState
    var loginFailedMessage: String?
    var snackbar: SnackbarMessage?
    private(set) var authorization: AuthorizationRequest?

    init() {
        vm = OpenSimmerViewModels.shared.welcome()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observe(
            state: vm.stateFlow,
            onState: { [weak self] newState in self?.state = newState },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { [weak self] effect in
                guard let self else { return }
                snackbar = nil
                switch effect.sealedType() {
                case .loginFailed(let failedBox):
                    let failed = failedBox.value
                    loginFailedMessage = failed.message.localized
                case .openAuthorization(let openBox):
                    let open = openBox.value
                    if let url = URL(string: open.url) {
                        authorization = AuthorizationRequest(url: url)
                    }
                case .ssoFailed(let failedBox):
                    let failed = failedBox.value
                    snackbar = SnackbarMessage(
                        text: failed.message.localized,
                        actionLabel: String(localized: "Try again"),
                        action: { [weak self] in self?.send(WelcomeIntent.OnSsoClicked.shared) }
                    )
                }
            }
        )
    }

    func send(_ intent: WelcomeIntent) {
        vm.onEvent(event: intent)
    }

    func authorizationHandled() {
        authorization = nil
    }
}

struct WelcomeRoot: View {
    @State private var model = WelcomeModel()
    @Environment(\.webAuthenticationSession) private var webAuthenticationSession

    /// The scheme of AppSchemeRedirectReceiver.REDIRECT_URI.
    private static let callbackScheme = "opensimmer"

    var body: some View {
        WelcomeView(
            state: model.state,
            serverAddress: Binding(
                get: { model.state.serverAddress },
                set: { model.send(WelcomeIntent.OnServerAddressChanged(value: $0)) }
            ),
            username: Binding(
                get: { model.state.username },
                set: { model.send(WelcomeIntent.OnUsernameChanged(value: $0)) }
            ),
            password: Binding(
                get: { model.state.password },
                set: { model.send(WelcomeIntent.OnPasswordChanged(value: $0)) }
            ),
            send: model.send
        )
        .snackbar($model.snackbar)
        .task { await model.activate() }
        .task(id: model.authorization) { await authorize() }
        .alert(
            "Login failed",
            isPresented: Binding(
                get: { model.loginFailedMessage != nil },
                set: { isPresented in if !isPresented { model.loginFailedMessage = nil } }
            )
        ) {
            Button("OK") { model.loginFailedMessage = nil }
        } message: {
            Text(model.loginFailedMessage ?? "")
        }
    }

    /// Runs the pending sign-in in the system's web authentication sheet.
    private func authorize() async {
        guard let request = model.authorization else { return }
        let intent: WelcomeIntent
        do {
            let callback = try await webAuthenticationSession.authenticate(
                using: request.url,
                callbackURLScheme: Self.callbackScheme
            )
            intent = WelcomeIntent.OnSsoRedirect(url: callback.absoluteString)
        } catch {
            intent = WelcomeIntent.OnSsoCancelled.shared
        }
        model.send(intent)
        model.authorizationHandled()
    }
}
