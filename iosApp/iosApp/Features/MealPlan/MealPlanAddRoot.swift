import SwiftUI
import Shared

@MainActor
@Observable
final class MealPlanAddModel {
    private let vm: MealPlanAddViewModel
    private(set) var state: MealPlanAddState
    var snackbar: SnackbarMessage?
    private let onSaved: (MealPlanEntry, Bool) -> Void

    init(args: MealPlanAddArgs, onSaved: @escaping (MealPlanEntry, Bool) -> Void) {
        self.onSaved = onSaved
        vm = OpenSimmerViewModels.shared.mealPlanAdd(args: args)
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observe(
            state: vm.stateFlow,
            onState: { [weak self] in self?.state = $0 },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { [weak self] effect in
                guard let self else { return }
                switch effect.sealedType() {
                case .showMessage(let messageBox):
                    let message = messageBox.value
                    snackbar = SnackbarMessage(text: message.message.localized)
                case .saved(let savedBox):
                    let saved = savedBox.value
                    onSaved(saved.entry, saved.wasEdit)
                }
            }
        )
    }

    func send(_ intent: MealPlanAddIntent) {
        vm.onEvent(event: intent)
    }
}

/// "Plan a meal" / edit, and (with a recipe id in `args`) "Add to meal plan" from a recipe. Shown
/// in a sheet by the caller; `onSaved` gets the saved entry.
struct MealPlanAddRoot: View {
    @State private var model: MealPlanAddModel
    let onClose: () -> Void

    /// `onSaved` receives the entry's first day (epoch day).
    init(args: MealPlanAddArgs, onClose: @escaping () -> Void, onSaved: @escaping (Int) -> Void) {
        self.onClose = onClose
        _model = State(
            initialValue: MealPlanAddModel(args: args, onSaved: { entry, _ in
                onSaved(PlanDay.epochDay(entry.date))
            })
        )
    }

    /// Variant for the recipe sheet, which needs the whole entry for its "View plan" snackbar.
    init(args: MealPlanAddArgs, onClose: @escaping () -> Void, onSavedEntry: @escaping (MealPlanEntry) -> Void) {
        self.onClose = onClose
        _model = State(initialValue: MealPlanAddModel(args: args, onSaved: { entry, _ in onSavedEntry(entry) }))
    }

    var body: some View {
        MealPlanAddView(state: model.state, onEvent: { model.send($0) }, onClose: onClose)
            .snackbar($model.snackbar)
            .task { await model.activate() }
            .presentationDetents([.large])
            .interactiveDismissDisabled(model.state.isSaving)
    }
}
