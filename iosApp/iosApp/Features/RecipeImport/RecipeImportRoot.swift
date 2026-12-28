import Shared
import SwiftUI

/// Bridges `RecipeImportViewModel` into SwiftUI, mirroring RecipeImportScreen.kt.
@MainActor
@Observable
final class RecipeImportModel {
    private let vm: RecipeImportViewModel
    private(set) var state: RecipeImportState
    var snackbar: SnackbarMessage?

    init(args: RecipeImportArgs) {
        vm = OpenSimmerViewModels.shared.recipeImport(args: args)
        state = vm.stateFlow.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate(onImported: @escaping (String) -> Void, onClose: @escaping () -> Void) async {
        let vm = vm
        await observe(
            state: vm.stateFlow,
            // The latest state, as in RecipeEditModel: an older one would undo a keystroke.
            onState: { [weak self] _ in self?.state = vm.stateFlow.value },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { effect in
                switch effect.sealedType() {
                case .imported(let box): onImported(box.value.recipeId)
                case .close: onClose()
                }
            }
        )
    }

    /// Typed text is applied before `onEvent` returns, so the field keeps its cursor.
    func send(_ intent: any RecipeImportIntent) {
        vm.onEvent(event: intent)
        state = vm.stateFlow.value
    }

    func problem(_ text: String) {
        snackbar = SnackbarMessage(text: text)
    }

    /// Something that would be lost by closing the screen.
    var hasInput: Bool {
        guard state.job == nil else { return false }
        return !state.text.isEmpty || !state.links.isEmpty || !state.note.isEmpty || !state.photos.isEmpty
    }
}

/// One way of importing a recipe, from its form to the recipe, in a sheet over Recipes. The form
/// gives way to the progress, and for a link, to "No recipe came back". Leaving never stops an import.
struct RecipeImportRoot: View {
    let hub: ImportHubModel
    @State private var model: RecipeImportModel
    @State private var isBrowsing: Bool
    @State private var asksForFile: Bool
    private let openPage: Bool

    init(request: ImportRequest, hub: ImportHubModel) {
        self.hub = hub
        openPage = request.openPage
        _model = State(initialValue: RecipeImportModel(args: request.args))
        _isBrowsing = State(initialValue: request.openPage)
        _asksForFile = State(initialValue: request.args.way == .File && request.args.jobId == nil)
    }

    private var close: () -> Void { { hub.open = nil } }

    var body: some View {
        let state = model.state
        NavigationStack {
            Group {
                if let job = state.job {
                    ImportProgressView(job: job, onHide: { model.send(RecipeImportIntent.HideClicked.shared) })
                } else if state.showLinkFailure {
                    LinkFailureView(state: state, onEvent: model.send, onClose: close, onOpenPage: { isBrowsing = true })
                } else {
                    ImportFormView(
                        state: state,
                        onEvent: model.send,
                        onClose: close,
                        onOpenRecipe: { recipeId in
                            hub.open = nil
                            hub.recipeToOpen = recipeId
                        },
                        onProblem: model.problem,
                        asksForFile: $asksForFile
                    )
                }
            }
            .navigationBarTitleDisplayMode(.inline)
            .snackbar($model.snackbar)
        }
        .tint(OpenSimmerColor.primary)
        .interactiveDismissDisabled(model.hasInput || state.isSending)
        .fullScreenCover(isPresented: $isBrowsing) {
            if let url = model.state.parsedUrl {
                ImportBrowserView(
                    url: url,
                    canImport: !model.state.isSending,
                    onImport: { html, pageUrl in
                        isBrowsing = false
                        model.send(RecipeImportIntent.PageCaptured(html: html, url: pageUrl))
                    },
                    onClose: {
                        isBrowsing = false
                        // Opened straight on the page, there's no form to go back to.
                        if openPage && model.state.error == nil { close() }
                    }
                )
            }
        }
        .task { await model.activate(onImported: hub.imported, onClose: close) }
    }
}
