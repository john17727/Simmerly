import SwiftUI
import Shared

@MainActor
@Observable
final class MealPlanCartModel {
    private let vm: MealPlanCartViewModel
    private(set) var state: MealPlanCartState
    var snackbar: SnackbarMessage?
    private let onAdded: (String, String) -> Void

    init(args: MealPlanCartArgs, onAdded: @escaping (String, String) -> Void) {
        self.onAdded = onAdded
        vm = OpenSimmerViewModels.shared.mealPlanCart(args: args)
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
                case .added(let addedBox):
                    let added = addedBox.value
                    onAdded(added.message.localized, added.listId)
                }
            }
        )
    }

    func send(_ intent: MealPlanCartIntent) {
        vm.onEvent(event: intent)
    }
}

/// "Add to shopping list" for a day, the week or one planned recipe.
struct MealPlanCartRoot: View {
    @State private var model: MealPlanCartModel
    let singleEntry: Bool
    let onClose: () -> Void

    init(args: MealPlanCartArgs, onClose: @escaping () -> Void, onAdded: @escaping (String, String) -> Void) {
        _model = State(initialValue: MealPlanCartModel(args: args, onAdded: onAdded))
        singleEntry = args.entryId != nil
        self.onClose = onClose
    }

    var body: some View {
        MealPlanCartView(
            state: model.state,
            singleEntry: singleEntry,
            onEvent: { model.send($0) },
            onClose: onClose
        )
        .snackbar($model.snackbar)
        .task { await model.activate() }
        .interactiveDismissDisabled(model.state.isSubmitting)
    }
}
