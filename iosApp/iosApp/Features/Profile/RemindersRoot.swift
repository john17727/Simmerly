import SwiftUI
import Shared
import UserNotifications

/// Bridges `RemindersViewModel` into SwiftUI, mirroring `RemindersContent` in
/// profile/presentation/RemindersScreen.kt, including when to ask for notifications.
@MainActor
@Observable
final class RemindersModel {
    private let vm: RemindersViewModel
    private(set) var state: RemindersUiState

    init() {
        vm = SimmerlyViewModels.shared.reminders()
        state = vm.state.value
    }

    isolated deinit {
        SimmerlyViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.state) { [weak self] newState in self?.state = newState }
    }

    func setMealEnabled(_ on: Bool) { askIfNeeded(on); vm.onMealEnabledChanged(value: on) }
    func setMealTime(_ time: Kotlinx_datetimeLocalTime) { vm.onMealTimeChanged(value: time) }
    func selectMeal(_ meal: MealType) { vm.onMealTypeSelected(value: meal) }
    func setNudge(_ on: Bool) { vm.onNudgeChanged(value: on) }
    func setCookEnabled(_ on: Bool) { askIfNeeded(on); vm.onCookEnabledChanged(value: on) }
    func setReadyBy(_ time: Kotlinx_datetimeLocalTime) { vm.onReadyByChanged(value: time) }
    func setPlanEnabled(_ on: Bool) { askIfNeeded(on); vm.onPlanEnabledChanged(value: on) }
    func selectPlanDay(_ day: Kotlinx_datetimeDayOfWeek) { vm.onPlanDaySelected(value: day) }
    func setPlanTime(_ time: Kotlinx_datetimeLocalTime) { vm.onPlanTimeChanged(value: time) }

    /// The banner's button: the system prompt if it's never been shown, else Settings.
    func fixNotifications() {
        if state.notifications == .notAsked {
            requestPermission()
        } else {
            vm.onOpenSystemSettings()
        }
    }

    /// Back from Settings or the prompt.
    func resume() { vm.onResume() }

    /// Turning a reminder on is the moment to ask; a "no" leaves it on and shows the banner.
    private func askIfNeeded(_ on: Bool) {
        if on && state.notifications == .notAsked { requestPermission() }
    }

    private func requestPermission() {
        vm.onPermissionRequested()
        Task {
            _ = try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge])
            vm.onResume()
        }
    }
}

struct RemindersRoot: View {
    @State private var model = RemindersModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        RemindersView(model: model)
            .task { await model.activate() }
            .onAppear { model.resume() }
            .onChange(of: scenePhase) { _, phase in
                if phase == .active { model.resume() }
            }
    }
}
