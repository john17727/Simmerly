import SwiftUI
import Shared

/// Bridges `StartScreenViewModel` into SwiftUI, mirroring profile/presentation/StartScreenScreen.kt.
@MainActor
@Observable
final class StartScreenModel {
    private let vm: StartScreenViewModel
    private(set) var settings: DeviceSettings
    /// The list "Most recent list" would open right now, named in its description.
    private(set) var recentListName: String?

    init() {
        vm = OpenSimmerViewModels.shared.startScreen()
        settings = vm.settings.value
        recentListName = vm.recentListName.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    /// Each flow in its own `.task`, both for as long as the screen is up.
    func observeSettings() async {
        await observeFlow(vm.settings) { [weak self] in self?.settings = $0 }
    }

    func observeRecentList() async {
        await observeFlow(vm.recentListName) { [weak self] in self?.recentListName = $0 }
    }

    func selectStart(_ value: StartScreen) { vm.onStartScreenSelected(value: value) }
    func selectMealPlanStart(_ value: MealPlanStart) { vm.onMealPlanStartSelected(value: value) }
    func selectShoppingStart(_ value: ShoppingStart) { vm.onShoppingStartSelected(value: value) }
}

struct StartScreenRoot: View {
    @State private var model = StartScreenModel()

    var body: some View {
        StartScreenView(model: model)
            .task { await model.observeSettings() }
            .task { await model.observeRecentList() }
    }
}
