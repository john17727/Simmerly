import SwiftUI
import Shared

/// Feeds the shared `DeviceSettings` into `AppSettings` for the whole app, and applies the theme
/// mode and accent at the root. Mirrors how App.kt wraps the app in SimmerlyTheme.
@MainActor
@Observable
final class AppSettingsModel {
    private let vm: AppearanceViewModel

    init() {
        vm = SimmerlyViewModels.shared.appearance()
        AppSettings.shared.apply(vm.settings.value)
    }

    isolated deinit {
        SimmerlyViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.settings) { settings in AppSettings.shared.apply(settings) }
    }
}

struct ThemedRoot<Content: View>: View {
    @State private var model = AppSettingsModel()
    @ViewBuilder let content: Content

    var body: some View {
        content
            .tint(SimmerlyColor.primary)
            .preferredColorScheme(AppSettings.shared.colorScheme)
            .task { await model.activate() }
    }
}
