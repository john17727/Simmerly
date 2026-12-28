import SwiftUI
import Shared

/// Bridges `ServerStorageViewModel` into SwiftUI, mirroring server/presentation/ServerStorageScreen.kt.
@MainActor
@Observable
final class ServerStorageModel {
    private let vm: ServerStorageViewModel
    private(set) var state: ServerStorageState
    var snackbar: SnackbarMessage?
    /// "Back up first" from the confirm sheet: Backups opens on top.
    var openBackups = false

    init() {
        vm = OpenSimmerViewModels.shared.serverStorage()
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
            onSideEffect: { [weak self] effect in self?.handle(effect) }
        )
    }

    func send(_ intent: ServerStorageIntent) {
        vm.onEvent(event: intent)
    }

    private func handle(_ effect: any ServerStorageSideEffect) {
        switch effect.sealedType() {
        case .openBackups:
            openBackups = true
        case .cleaned(let box):
            snackbar = SnackbarMessage(text: Self.cleanedMessage(box.value))
        case .cleanFailed(let box):
            let failed = box.value
            let target = failed.target
            snackbar = SnackbarMessage(
                text: String(localized: "Couldn’t clean up. \(actionErrorText(failed.error))"),
                actionLabel: String(localized: "Retry"),
                action: { [weak self] in self?.send(ServerStorageIntent.CleanRetried(target: target)) }
            )
        }
    }

    private static func cleanedMessage(_ cleaned: ServerStorageSideEffect.Cleaned) -> String {
        let what: String
        switch (cleaned.target, cleaned.count.map(Int.init)) {
        case (.Images, let count?):
            what = count == 1 ? String(localized: "Deleted 1 unused image.") : String(localized: "Deleted \(count) unused images.")
        case (.RecipeFolders, let count?):
            what = count == 1 ? String(localized: "Deleted 1 empty folder.") : String(localized: "Deleted \(count) empty folders.")
        case (.Temp, _):
            what = String(localized: "Deleted temporary files.")
        default:
            what = String(localized: "Cleaned up.")
        }
        guard let freed = cleaned.freed else { return what }
        return what + " " + String(localized: "\(serverSize(freed)) freed.")
    }
}

/// Storage and cleanup, pushed from Server details. Backups pushes on the same stack.
struct ServerStorageRoot: View {
    @State private var model = ServerStorageModel()

    var body: some View {
        ServerStorageView(state: model.state, onEvent: model.send)
            .snackbar($model.snackbar)
            .navigationDestination(isPresented: $model.openBackups) { ServerBackupsRoot() }
            .task { await model.activate() }
    }
}
