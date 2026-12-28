import SwiftUI
import Shared

@MainActor
@Observable
final class RecipeCommentsModel {
    private let vm: RecipeCommentsViewModel
    private(set) var state: RecipeCommentsState
    var snackbar: SnackbarMessage?

    init(recipeId: String) {
        vm = OpenSimmerViewModels.shared.recipeComments(recipeId: recipeId)
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observe(
            state: vm.stateFlow,
            onState: { [weak self] newState in self?.state = newState },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { [weak self] effect in
                switch effect.sealedType() {
                case .showMessage(let box):
                    self?.snackbar = SnackbarMessage(text: box.value.message.localized)
                }
            }
        )
    }

    func send(_ intent: RecipeCommentsIntent) {
        vm.onEvent(event: intent)
    }
}

struct RecipeCommentsRoot: View {
    @State private var model: RecipeCommentsModel

    init(recipeId: String) {
        _model = State(initialValue: RecipeCommentsModel(recipeId: recipeId))
    }

    var body: some View {
        RecipeCommentsView(
            state: model.state,
            commentText: Binding(
                get: { model.state.commentText },
                set: { model.send(RecipeCommentsIntent.OnCommentTextChanged(text: $0)) }
            ),
            onSend: { model.send(RecipeCommentsIntent.OnSendCommentClicked.shared) }
        )
        // Above the message field.
        .snackbar($model.snackbar, lift: 64)
        .task { await model.activate() }
    }
}
