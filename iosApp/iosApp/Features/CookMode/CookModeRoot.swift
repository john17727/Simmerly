import SwiftUI
import Shared
import UserNotifications

/// Mirrors recipes/presentation/cookmode/CookModeScreen.kt: the entry point for the full-screen
/// cooking flow, hosting whichever phase view is current plus the two timer sheets. Presented as
/// a `.fullScreenCover` by `CookingHost`, over whichever tab is showing.
///
/// The model outlives the cover: `CookingModel` keeps it while the recipe is being cooked, so the
/// strip above the tab bar shows the same step and timers. The shared `CookSession` owns the view model.
@MainActor
@Observable
final class CookModeModel: Identifiable {
    let recipeId: String
    private let vm: CookModeViewModel
    private(set) var state: CookModeState
    /// Ticks at ~4Hz whenever a timer is running (see `CookModeViewModel.runTicker`). Split out
    /// from `state` so a timer countdown can read it without invalidating every `@Observable`
    /// consumer of `model.state` four times a second — see `apply(_:)`.
    private(set) var nowMillis: Int64
    var snackbar: SnackbarMessage?
    /// Runs for as long as the model does, so a timer also buzzes with cook mode closed.
    @ObservationIgnored private var observation: Task<Void, Never>?
    private let onSaved: () -> Void

    init(cook: ActiveCook, onSaved: @escaping () -> Void) {
        self.onSaved = onSaved
        recipeId = cook.recipeId
        vm = cook.viewModel
        let initial = vm.stateFlow.value
        state = initial
        nowMillis = initial.nowMillis
        observation = Task { [weak self, vm] in await Self.observeCook(vm, for: { self }) }
    }

    isolated deinit {
        observation?.cancel()
    }

    private static func observeCook(_ vm: CookModeViewModel, for model: @escaping () -> CookModeModel?) async {
        await observe(
            state: vm.stateFlow,
            onState: { newState in model()?.apply(newState) },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { effect in
                switch effect.sealedType() {
                case .exit:
                    model()?.onSaved()
                case .showMessage(let box):
                    model()?.snackbar = SnackbarMessage(text: box.value.message.localized)
                case .timerFinished:
                    // IosCookTimerAlerts' notification brings the sound; this is the buzz on top,
                    // and the sound for a cook who didn't allow notifications.
                    AppHaptics.confirm()
                    CookTimerSound.playIfNotificationsAreOff()
                }
            }
        )
    }

    /// Haptics are added here, once, so buttons and swipes all feel the same (as in CookModeScreen.kt).
    func send(_ intent: CookModeIntent) {
        if intent is CookModeIntent.NextStep || intent is CookModeIntent.PreviousStep
            || intent is CookModeIntent.JumpToStep || intent is CookModeIntent.BeginSteps
            || intent is CookModeIntent.AddServing || intent is CookModeIntent.RemoveServing
            || intent is CookModeIntent.ToggleIngredient {
            AppHaptics.tick()
        }
        if intent is CookModeIntent.RemoveTimer || intent is CookModeIntent.AddMinute {
            CookTimerSound.stop()
        }
        vm.onEvent(event: intent)
    }

    /// Always advances the clock, but only republishes `state` when something other than the
    /// clock actually changed — see `CookModeState.withoutNow()`.
    private func apply(_ newState: CookModeState) {
        nowMillis = newState.nowMillis
        if newState.withoutNow() != state.withoutNow() {
            state = newState
        }
    }
}

struct CookModeRoot: View {
    @Bindable var model: CookModeModel
    /// Closes cook mode and keeps cooking.
    let onExit: () -> Void
    /// Stops cooking, and clears the timers.
    let onEnd: () -> Void

    var body: some View {
        Group {
            if model.state.loading {
                ProgressView()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(OpenSimmerColor.background)
            } else {
                phaseContent
                    .animation(.easeInOut(duration: 0.2), value: model.state.phase)
            }
        }
        // Above Done and Back to the recipe.
        .snackbar($model.snackbar, lift: 120)
        .keepsScreenAwake()
        .task {
            // Fire-and-forget: a cook who declines still gets the in-app rail, and the haptic and
            // sound above, just not a notification while backgrounded.
            _ = try? await UNUserNotificationCenter.current()
                .requestAuthorization(options: [.alert, .badge, .sound])
        }
        .sheet(
            isPresented: Binding(
                get: { model.state.newTimerDraft != nil },
                set: { isPresented in
                    if !isPresented { model.send(CookModeIntent.DismissNewTimerSheet.shared) }
                }
            )
        ) {
            if let draft = model.state.newTimerDraft {
                NewTimerSheet(
                    draft: draft,
                    presets: ExportedKotlinPackages.dev.juanrincon.opensimmer.recipes.presentation.cookmode.models.toTimerPresets(model.state.steps),
                    onDraftChange: { model.send(CookModeIntent.UpdateTimerDraft(draft: $0)) },
                    onDismiss: { model.send(CookModeIntent.DismissNewTimerSheet.shared) },
                    onConfirm: { model.send(CookModeIntent.ConfirmNewTimer.shared) }
                )
                .interactiveDismissDisabled(true)
                .presentationDetents([.large])
                .presentationBackground(OpenSimmerColor.surfaceContainerLow)
            }
        }
        .sheet(
            isPresented: Binding(
                get: { model.state.showTimerList },
                set: { isPresented in
                    if !isPresented { model.send(CookModeIntent.DismissTimerList.shared) }
                }
            )
        ) {
            TimerListSheet(
                timers: model.state.timers,
                nowMillis: model.nowMillis,
                onDismiss: { model.send(CookModeIntent.DismissTimerList.shared) },
                onAddTimer: { model.send(CookModeIntent.ShowNewTimerSheet.shared) },
                onEvent: model.send
            )
            .presentationDetents([.medium, .large])
            .presentationBackground(OpenSimmerColor.surfaceContainerLow)
        }
    }

    @ViewBuilder
    private var phaseContent: some View {
        switch model.state.phase {
        case .MISE_EN_PLACE:
            MiseEnPlaceView(state: model.state, onEvent: model.send, onExit: onExit, onEnd: onEnd)
        case .STEPS:
            CookStepView(state: model.state, nowMillis: model.nowMillis, onEvent: model.send, onExit: onExit, onEnd: onEnd)
        case .DONE:
            CookDoneView(state: model.state, onEvent: model.send, onExit: onExit, onEnd: onEnd)
        }
    }
}

/// Closes cook mode without stopping: the strip above the tab bar carries on.
struct KeepCookingButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: "chevron.down")
                .foregroundStyle(OpenSimmerColor.onSurface)
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .accessibilityLabel("Keep cooking in the bar")
    }
}

/// Stops cooking and clears the timers.
struct EndCookingButton: View {
    let action: () -> Void

    var body: some View {
        Button("End", action: action)
            .frame(minHeight: 44)
            .accessibilityLabel("End cooking")
    }
}
