import SwiftUI
import Shared

/// Bridges `RecipeShareViewModel` into SwiftUI, mirroring `RecipeShareModal.kt`.
@MainActor
@Observable
final class RecipeShareModel {
    private let vm: RecipeShareViewModel
    private(set) var state: RecipeShareState
    private var opened = false

    init(recipeId: String) {
        vm = OpenSimmerViewModels.shared.recipeShare(recipeId: recipeId)
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        if !opened {
            opened = true
            send(RecipeShareIntent.Opened.shared)
        }
        await observeFlow(vm.stateFlow) { [weak self] newState in self?.state = newState }
    }

    func send(_ intent: RecipeShareIntent) {
        vm.onEvent(event: intent)
    }
}

/// Share a recipe as a link or as text: a sheet on iPhone, a form-sized one on iPad.
/// `recipe` is passed in, so the text has the servings set on its page.
struct RecipeShareRoot: View {
    let recipe: RecipeDetailUi
    let onClose: () -> Void
    @State private var model: RecipeShareModel

    init(recipe: RecipeDetailUi, onClose: @escaping () -> Void) {
        self.recipe = recipe
        self.onClose = onClose
        _model = State(initialValue: RecipeShareModel(recipeId: recipe.id))
    }

    var body: some View {
        RecipeShareView(state: model.state, recipe: recipe, onEvent: model.send, onClose: onClose)
            .task { await model.activate() }
            .onDisappear { model.send(RecipeShareIntent.Closed.shared) }
            .presentationDetents([.large])
            .presentationSizing(.form)
            .presentationBackground(OpenSimmerColor.surface)
    }
}
