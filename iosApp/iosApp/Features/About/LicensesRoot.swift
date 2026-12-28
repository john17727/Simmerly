import SwiftUI
import Shared

/// Bridges `LicensesViewModel` into SwiftUI, mirroring profile/presentation/LicensesScreen.kt. The
/// list and a project's license page share one model, so the catalog is read once.
@MainActor
@Observable
final class LicensesModel {
    private let vm: LicensesViewModel
    private(set) var state: LicensesState
    private var loaded = false

    init() {
        vm = OpenSimmerViewModels.shared.licenses()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        if !loaded {
            loaded = true
            load()
        }
        await observeFlow(vm.stateFlow) { [weak self] newState in self?.state = newState }
    }

    func send(_ intent: LicensesIntent) {
        vm.onEvent(event: intent)
    }

    /// Hands the bundled catalog and license texts to the ViewModel. Gradle writes the catalog
    /// from what ships on iOS (sharedLogic's iOS dependencies and the Swift packages).
    private func load() {
        let catalog = Self.bundledText("aboutlibraries", "json") ?? "{}"
        var texts: [String: String] = [:]
        for id in ExportedKotlinPackages.dev.juanrincon.opensimmer.about.domain.BUNDLED_LICENSE_TEXTS {
            if let text = Self.bundledText(id, "txt") { texts[id] = text }
        }
        send(LicensesIntent.Load(catalog: catalog, texts: texts, appVersion: AppInfo.version))
    }

    private static func bundledText(_ name: String, _ ext: String) -> String? {
        let url = Bundle.main.url(forResource: name, withExtension: ext)
            ?? Bundle.main.url(forResource: name, withExtension: ext, subdirectory: "Licenses")
        return url.flatMap { try? String(contentsOf: $0, encoding: .utf8) }
    }
}

/// Open-source licenses, pushed from the profile; a project's license pushes on the same stack.
struct LicensesRoot: View {
    @State private var model = LicensesModel()

    var body: some View {
        LicensesView(model: model)
            .task { await model.activate() }
    }
}
