import SwiftUI
import Shared

/// Bridges `HouseholdSettingsViewModel` into SwiftUI, mirroring profile/presentation/HouseholdSettingsScreen.kt.
@MainActor
@Observable
final class HouseholdSettingsModel {
    private let vm: HouseholdSettingsViewModel
    private(set) var state: HouseholdSettingsState
    /// "Couldn't save…" with Retry, shown when Mealie refuses a change.
    var snackbar: SnackbarMessage?
    private var opened = false

    init() {
        vm = OpenSimmerViewModels.shared.householdSettings()
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        if !opened {
            opened = true
            send(HouseholdSettingsIntent.Opened.shared)
        }
        await observeFlow(vm.stateFlow) { [weak self] newState in
            guard let self else { return }
            state = newState
            if let change = newState.failedChange { showFailure(change) }
        }
    }

    func send(_ intent: HouseholdSettingsIntent) {
        vm.onEvent(event: intent)
    }

    /// The snackbar keeps its own copy of the change, so Retry re-sends it and the ViewModel can
    /// forget the failure straight away.
    private func showFailure(_ change: HouseholdChange) {
        let householdName = state.displayName
        let retry: HouseholdSettingsIntent
        let text: String
        if let toggle = change as? HouseholdChange.Toggle {
            let title = toggle.`switch`.title(householdName)
            text = toggle.on
                ? String(localized: "Couldn’t save. “\(title)” is back to off.")
                : String(localized: "Couldn’t save. “\(title)” is back to on.")
            retry = HouseholdSettingsIntent.Toggled(switch: toggle.`switch`, on: toggle.on)
        } else if let week = change as? HouseholdChange.WeekStart {
            let previous = RemindersIos.shared.dayName(day: week.previous)
            text = String(localized: "Couldn’t save. “Week starts on” is back to \(previous).")
            retry = HouseholdSettingsIntent.WeekStartPicked(day: week.day)
        } else {
            return
        }
        snackbar = SnackbarMessage(
            text: text,
            actionLabel: String(localized: "Retry"),
            action: { [weak self] in self?.send(retry) }
        )
        send(HouseholdSettingsIntent.FailureShown.shared)
    }
}

struct HouseholdSettingsRoot: View {
    @State private var model = HouseholdSettingsModel()

    var body: some View {
        HouseholdSettingsView(state: model.state, onEvent: model.send)
            .snackbar($model.snackbar)
            .task { await model.activate() }
    }
}
