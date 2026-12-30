import SwiftUI
import Shared
import UserNotifications

/// Mirrors recipes/presentation/cookmode/CookModeScreen.kt: the entry point for the full-screen
/// cooking flow, hosting whichever phase view is current plus the two timer sheets. Presented as
/// a `.fullScreenCover` from `RecipesTabView` — see that file for why it's an overlay rather than
/// a pushed destination, matching Compose's `BottomSheetSceneStrategy`.
@MainActor
@Observable
final class CookModeModel {
    private let vm: CookModeViewModel
    private(set) var state: CookModeState
    /// Ticks at ~4Hz whenever a timer is running (see `CookModeViewModel.runTicker`). Split out
    /// from `state` so a timer countdown can read it without invalidating every `@Observable`
    /// consumer of `model.state` four times a second — see `apply(_:)`.
    private(set) var nowMillis: Int64
    private(set) var didExit = false
    var snackbar: SnackbarMessage?

    init(recipeId: String) {
        vm = OpenSimmerViewModels.shared.cookMode(recipeId: recipeId)
        let initial = vm.stateFlow.value
        state = initial
        nowMillis = initial.nowMillis
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observe(
            state: vm.stateFlow,
            onState: { [weak self] newState in self?.apply(newState) },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { [weak self] effect in
                switch effect.sealedType() {
                case .exit:
                    self?.didExit = true
                case .showMessage(let box):
                    self?.snackbar = SnackbarMessage(text: box.value.message.localized)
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
        if intent is CookModeIntent.CancelTimer || intent is CookModeIntent.DismissFinishedTimer {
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
    @State private var model: CookModeModel
    let onExit: () -> Void

    init(recipeId: String, onExit: @escaping () -> Void) {
        _model = State(initialValue: CookModeModel(recipeId: recipeId))
        self.onExit = onExit
    }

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
        .task { await model.activate() }
        .task {
            // Fire-and-forget: a cook who declines still gets the in-app rail, and the haptic and
            // sound above, just not a notification while backgrounded.
            _ = try? await UNUserNotificationCenter.current()
                .requestAuthorization(options: [.alert, .badge, .sound])
        }
        .onChange(of: model.didExit) { _, didExit in
            if didExit { onExit() }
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
                onAddTimer: { model.send(CookModeIntent.ShowNewTimerSheet(label: model.state.currentStep?.instruction.summary.localized ?? "")) },
                onPauseTimer: { model.send(CookModeIntent.PauseTimer(id: $0)) },
                onResumeTimer: { model.send(CookModeIntent.ResumeTimer(id: $0)) },
                onCancelTimer: { model.send(CookModeIntent.CancelTimer(id: $0)) }
            )
            .presentationDetents([.medium, .large])
        }
    }

    @ViewBuilder
    private var phaseContent: some View {
        switch model.state.phase {
        case .MISE_EN_PLACE:
            MiseEnPlaceView(state: model.state, onEvent: model.send, onExit: onExit)
        case .STEPS:
            CookStepView(state: model.state, nowMillis: model.nowMillis, onEvent: model.send, onExit: onExit)
        case .DONE:
            CookDoneView(state: model.state, onEvent: model.send, onExit: onExit)
        }
    }
}
