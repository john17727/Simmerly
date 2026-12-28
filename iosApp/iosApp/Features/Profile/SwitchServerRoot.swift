import SwiftUI
import Shared

/// Bridges `SwitchServerViewModel` into SwiftUI, mirroring profile/presentation/SwitchServerScreen.kt.
@MainActor
@Observable
final class SwitchServerModel {
    private let vm: SwitchServerViewModel
    private(set) var state: SwitchServerState
    /// Set when sign-in for the new server is opening over the app: this screen should go.
    var closeRequested = false

    init() {
        vm = OpenSimmerViewModels.shared.switchServer()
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
                case .close: self?.closeRequested = true
                }
            }
        )
    }

    func send(_ intent: SwitchServerIntent) {
        vm.onEvent(event: intent)
    }
}

/// Switch server: pushed on iPhone, a sheet on iPad (`inSheet`, with its own close button).
struct SwitchServerRoot: View {
    var inSheet = false
    let onClose: () -> Void
    @State private var model = SwitchServerModel()

    var body: some View {
        SwitchServerView(state: model.state, onEvent: model.send, inSheet: inSheet, onClose: onClose)
            .task { await model.activate() }
            .onChange(of: model.closeRequested) { _, close in
                if close { onClose() }
            }
    }
}
