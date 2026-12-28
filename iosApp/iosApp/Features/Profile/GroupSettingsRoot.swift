import SwiftUI
import Shared

/// Bridges `GroupSettingsViewModel` into SwiftUI, mirroring profile/presentation/GroupSettingsScreen.kt.
@MainActor
@Observable
final class GroupSettingsModel {
    private let vm: GroupSettingsViewModel
    private(set) var state: GroupSettingsState
    /// "Couldn't save…" with Retry, shown when Mealie refuses a change. While it shows, the
    /// ViewModel keeps the failed change so Retry can re-send it; when it goes away untouched,
    /// the ViewModel forgets it.
    var snackbar: SnackbarMessage? {
        didSet {
            if snackbar == nil && failureShowing {
                failureShowing = false
                send(GroupSettingsIntent.FailureShown.shared)
            }
        }
    }
    private var failureShowing = false
    private var opened = false

    init() {
        vm = OpenSimmerViewModels.shared.groupSettings()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        if !opened {
            opened = true
            send(GroupSettingsIntent.Opened.shared)
        }
        await observeFlow(vm.stateFlow) { [weak self] newState in
            guard let self else { return }
            state = newState
            if let change = newState.failedChange, !failureShowing { showFailure(change) }
        }
    }

    func send(_ intent: GroupSettingsIntent) {
        vm.onEvent(event: intent)
    }

    private func showFailure(_ change: GroupChange) {
        let text: String
        // The setting went back to the opposite of what was asked for.
        if let privacy = change as? GroupChange.PrivateGroup {
            text = privacy.on
                ? String(localized: "Couldn’t save. “Private group” is back to off.")
                : String(localized: "Couldn’t save. “Private group” is back on.")
        } else if let enrich = change as? GroupChange.EnrichImports {
            text = enrich.on
                ? String(localized: "Couldn’t save. “Tidy up other imports” is back to off.")
                : String(localized: "Couldn’t save. “Tidy up other imports” is back on.")
        } else if let role = change as? GroupChange.Role {
            let previous = role.previous ?? role.role.noneValue
            text = String(localized: "Couldn’t save. \(role.role.title) is back to \(previous).")
        } else {
            return
        }
        failureShowing = true
        snackbar = SnackbarMessage(
            text: text,
            actionLabel: String(localized: "Retry"),
            action: { [weak self] in
                guard let self else { return }
                // RetryClicked clears the failure itself.
                failureShowing = false
                send(GroupSettingsIntent.RetryClicked.shared)
            }
        )
    }
}

struct GroupSettingsRoot: View {
    @State private var model = GroupSettingsModel()
    @State private var promptsOpen = false

    var body: some View {
        GroupSettingsView(state: model.state, onEvent: model.send, onOpenPrompts: { promptsOpen = true })
            .snackbar($model.snackbar)
            .task { await model.activate() }
            .navigationDestination(isPresented: $promptsOpen) {
                AiPromptsRoot()
            }
    }
}
