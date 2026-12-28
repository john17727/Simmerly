import SwiftUI
import Shared

/// Bridges `ProfileScreenViewModel` into SwiftUI, mirroring profile/presentation/ProfileContent.kt.
@MainActor
@Observable
final class ProfileModel {
    private let vm: ProfileScreenViewModel
    private(set) var state: ProfileState
    /// A row the ViewModel asked to open; the tab view hands it to navigation and clears it.
    var rowToOpen: ProfileRow?
    /// A Mealie web path (or absolute URL) the ViewModel asked to open in the browser.
    var webToOpen: String?

    init() {
        vm = OpenSimmerViewModels.shared.profileScreen()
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
                case .openRow(let openBox): let open = openBox.value; self?.rowToOpen = open.row
                case .openWeb(let openBox): let open = openBox.value; self?.webToOpen = open.path
                }
            }
        )
    }

    func send(_ intent: ProfileIntent) {
        vm.onEvent(event: intent)
    }

    /// The URL for a web row: an absolute address as is, otherwise relative to the server.
    func webURL(for path: String) -> URL? {
        if path.hasPrefix("http") { return URL(string: path) }
        return URL(string: state.server?.address ?? "").flatMap { URL(string: $0.absoluteString + path) }
    }

    /// The release notes for the update the server is waiting on.
    var whatsNewURL: URL? {
        guard let latest = state.server?.latestVersion else { return nil }
        let version = latest.hasPrefix("v") ? String(latest.dropFirst()) : latest
        return URL(string: "https://github.com/mealie-recipes/mealie/releases/tag/v\(version)")
    }
}
