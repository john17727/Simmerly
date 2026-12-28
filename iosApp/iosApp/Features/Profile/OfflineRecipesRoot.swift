import SwiftUI
import Shared

/// Bridges `OfflineRecipesViewModel` into SwiftUI, mirroring OfflineRecipesScreen.kt, including the
/// "Offline copies removed" snackbar whose Undo cancels the removal and whose timeout commits it.
@MainActor
@Observable
final class OfflineRecipesModel {
    private let vm: OfflineRecipesViewModel
    private(set) var state: OfflineRecipesState
    var snackbar: SnackbarMessage?
    /// Undo was tapped on the current snackbar, so its going away doesn't commit the removal.
    private var undone = false

    init() {
        vm = OpenSimmerViewModels.shared.offlineRecipes()
        state = vm.state.value
    }

    /// Leaving while the snackbar is up still removes the copies: the ViewModel commits on clear.
    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.state) { [weak self] newState in self?.update(newState) }
    }

    func send(_ intent: OfflineRecipesIntent) {
        vm.onIntent(intent: intent)
    }

    /// The snackbar went away: by Undo, or on its own, which is when the removal happens.
    func snackbarDismissed() {
        if !undone && state.removingAll { send(OfflineRecipesIntent.RemoveAllCommitted.shared) }
        undone = false
    }

    private func update(_ newState: OfflineRecipesState) {
        let started = newState.removingAll && !state.removingAll
        state = newState
        if started {
            undone = false
            snackbar = SnackbarMessage(
                text: String(localized: "Offline copies removed"),
                actionLabel: String(localized: "Undo"),
                action: { [weak self] in
                    self?.undone = true
                    self?.send(OfflineRecipesIntent.RemoveAllUndone.shared)
                }
            )
        }
    }
}

struct OfflineRecipesRoot: View {
    @State private var model = OfflineRecipesModel()

    var body: some View {
        OfflineRecipesView(state: model.state, onIntent: model.send)
            .snackbar($model.snackbar)
            .onChange(of: model.snackbar == nil) { _, gone in
                if gone { model.snackbarDismissed() }
            }
            .task { await model.activate() }
    }
}
