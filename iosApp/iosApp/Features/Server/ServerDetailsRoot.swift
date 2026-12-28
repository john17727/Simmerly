import SwiftUI
import Shared

/// Bridges `ServerDetailsViewModel` into SwiftUI, mirroring server/presentation/ServerDetailsScreen.kt.
@MainActor
@Observable
final class ServerDetailsModel {
    private let vm: ServerDetailsViewModel
    private(set) var state: ServerDetailsState
    var snackbar: SnackbarMessage?

    init() {
        vm = OpenSimmerViewModels.shared.serverDetails()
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
                switch effect.sealedType() {
                case .emailSent(let sentBox):
                    self?.snackbar = SnackbarMessage(text: String(localized: "Test email sent to \(sentBox.value.to)"))
                }
            }
        )
    }

    func send(_ intent: ServerDetailsIntent) {
        vm.onEvent(event: intent)
    }
}

/// Server details, pushed from the Server row on iPhone and in the iPad detail column. Storage and
/// Backups push on the same stack.
struct ServerDetailsRoot: View {
    let onSwitchServer: () -> Void
    @State private var model = ServerDetailsModel()

    var body: some View {
        ServerDetailsView(
            state: model.state,
            onEvent: model.send,
            onSwitchServer: onSwitchServer,
            onCopied: { model.snackbar = SnackbarMessage(text: String(localized: "Address copied")) }
        )
        .snackbar($model.snackbar)
        .task { await model.activate() }
    }
}
