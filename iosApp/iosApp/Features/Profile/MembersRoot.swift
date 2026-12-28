import SwiftUI
import Shared

/// Bridges `MembersViewModel` into SwiftUI, mirroring profile/presentation/MembersScreen.kt.
@MainActor
@Observable
final class MembersModel {
    private let vm: MembersViewModel
    private(set) var state: MembersState
    /// "Maria moved to Cabin." and "Maria's account was deleted."
    var snackbar: SnackbarMessage?
    private var opened = false

    init() {
        vm = OpenSimmerViewModels.shared.members()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        if !opened {
            opened = true
            send(MembersIntent.Opened.shared)
        }
        await observeFlow(vm.stateFlow) { [weak self] newState in
            guard let self else { return }
            state = newState
            if let message = newState.message {
                snackbar = SnackbarMessage(text: message.text)
                send(MembersIntent.MessageShown.shared)
            }
        }
    }

    func send(_ intent: MembersIntent) {
        vm.onEvent(event: intent)
    }
}

private extension MembersMessage {
    var text: String {
        if let moved = self as? MembersMessage.Moved {
            return String(localized: "\(moved.name) moved to \(moved.household).")
        }
        if let deleted = self as? MembersMessage.Deleted {
            return String(localized: "\(deleted.name)’s account was deleted.")
        }
        return ""
    }
}

struct MembersRoot: View {
    /// Opens the Invite sheet the Profile tab owns.
    let onInvite: () -> Void
    /// Opens a path on the Mealie website.
    let onOpenWeb: (String) -> Void
    @State private var model = MembersModel()

    var body: some View {
        MembersView(state: model.state, onEvent: model.send, onInvite: onInvite, onOpenWeb: onOpenWeb)
            .snackbar($model.snackbar)
            .task { await model.activate() }
    }
}
