import SwiftUI
import Shared

/// Feeds the shared `DeviceSettings` into `AppSettings` for the whole app, and applies the theme
/// mode and accent at the root. Mirrors how App.kt wraps the app in OpenSimmerTheme.
@MainActor
@Observable
final class AppSettingsModel {
    private let vm: AppearanceViewModel

    init() {
        vm = OpenSimmerViewModels.shared.appearance()
        AppSettings.shared.apply(vm.settings.value)
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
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
            .tint(OpenSimmerColor.primary)
            .preferredColorScheme(AppSettings.shared.colorScheme)
            .task { await model.activate() }
    }
}
