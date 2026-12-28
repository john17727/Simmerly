import SwiftUI
import Shared

/// Bridges `InviteViewModel` into SwiftUI, mirroring `InviteModal` in profile/presentation/InviteScreen.kt.
@MainActor
@Observable
final class InviteModel {
    private let vm: InviteViewModel
    private(set) var state: InviteState
    private var opened = false

    init() {
        vm = OpenSimmerViewModels.shared.invite()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        if !opened {
            opened = true
            send(InviteIntent.Opened.shared)
        }
        await observeFlow(vm.stateFlow) { [weak self] newState in self?.state = newState }
    }

    func send(_ intent: InviteIntent) {
        vm.onEvent(event: intent)
    }
}

/// Invite someone, over the profile: a sheet on iPhone and a form-sized sheet on iPad, the
/// counterparts of the Compose bottom sheet and centred dialog.
struct InviteRoot: View {
    let onClose: () -> Void
    @State private var model = InviteModel()

    var body: some View {
        InviteView(state: model.state, onEvent: model.send, onClose: onClose)
            .task { await model.activate() }
            .presentationDetents([.large])
            .presentationSizing(.form)
            .presentationBackground(OpenSimmerColor.surface)
    }
}
