import SwiftUI
import Shared

/// Bridges `AppearanceViewModel` into SwiftUI, mirroring profile/presentation/AppearanceScreen.kt.
@MainActor
@Observable
final class AppearanceModel {
    private let vm: AppearanceViewModel
    private(set) var settings: DeviceSettings

    init() {
        vm = OpenSimmerViewModels.shared.appearance()
        settings = vm.settings.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.settings) { [weak self] newSettings in self?.settings = newSettings }
    }

    func selectTheme(_ mode: ThemeMode) { vm.onThemeModeSelected(value: mode) }
    func setPureBlack(_ value: Bool) { vm.onPureBlackChanged(value: value) }
    func selectAccent(_ accent: AccentColor) { vm.onAccentSelected(value: accent) }
    func selectTextSize(_ size: RecipeTextSize) { vm.onRecipeTextSizeSelected(value: size) }
}

struct AppearanceRoot: View {
    @State private var model = AppearanceModel()

    var body: some View {
        AppearanceView(model: model)
            .task { await model.activate() }
    }
}
