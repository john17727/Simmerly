import SwiftUI
import Shared

/// Bridges `EditProfileViewModel` into SwiftUI, mirroring profile/presentation/EditProfileScreen.kt.
@MainActor
@Observable
final class EditProfileModel {
    private let vm: EditProfileViewModel
    private(set) var state: EditProfileState
    private var opened = false

    init() {
        vm = OpenSimmerViewModels.shared.editProfile()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        // Once per opening: a fresh model comes with each push, and `.task` re-runs if the view
        // reappears (e.g. back from the photo picker), which must not wipe what's typed.
        if !opened {
            opened = true
            send(EditProfileIntent.Opened.shared)
        }
        await observeFlow(vm.stateFlow) { [weak self] newState in self?.state = newState }
    }

    func send(_ intent: EditProfileIntent) {
        vm.onEvent(event: intent)
    }
}

struct EditProfileRoot: View {
    @State private var model = EditProfileModel()

    var body: some View {
        EditProfileView(state: model.state, onEvent: model.send)
            .task { await model.activate() }
    }
}
