import Shared
import SwiftUI

@MainActor
@Observable
final class RecipeEditModel {
    private let vm: RecipeEditViewModel
    private(set) var state: RecipeEditState
    var snackbar: SnackbarMessage?
    /// The photo picked in this sitting, shown without reading the stored copy back.
    private(set) var pickedPhoto: UIImage?
    private let onClose: () -> Void

    init(recipeId: String, onClose: @escaping () -> Void) {
        self.onClose = onClose
        vm = SimmerlyViewModels.shared.recipeEdit(recipeId: recipeId)
        state = vm.stateFlow.value
    }

    isolated deinit {
        SimmerlyViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        let vm = vm
        await observe(
            state: vm.stateFlow,
            // The latest state rather than the one delivered: `send` may already have shown a
            // newer one, and going back to an older one would undo a keystroke for a moment.
            onState: { [weak self] _ in self?.state = vm.stateFlow.value },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { [weak self] effect in
                guard let self else { return }
                switch effect.sealedType() {
                case .showMessage(let box):
                    let message = box.value.message
                    snackbar = SnackbarMessage(
                        text: message.localized,
                        actionLabel: message.undo ? String(localized: "Undo") : nil,
                        action: message.undo ? { [weak self] in self?.send(RecipeEditIntent.Undo.shared) } : nil
                    )
                case .close:
                    onClose()
                }
            }
        )
    }

    /// The view model applies typed changes before `onEvent` returns, so the new state is read
    /// right away: a text field given back its previous text would drop letters and move the caret.
    func send(_ intent: RecipeEditIntent) {
        vm.onEvent(event: intent)
        state = vm.stateFlow.value
    }

    /// Re-encodes as JPEG so HEIC and other formats always upload as something Mealie accepts.
    func pickPhoto(_ image: UIImage) {
        guard let jpeg = image.jpegData(compressionQuality: 0.85) else { return }
        pickedPhoto = image
        let picked = IosPickedImage.shared.from(data: jpeg as NSData, extension: "jpg")
        send(RecipeEditIntent.PhotoPicked(bytes: picked.bytes, extension: picked.extension))
    }
}

/// The recipe editor. Nothing reaches the server until Save; the draft is kept on the device as it
/// changes, so closing the app loses nothing. Mirrors RecipeEditScreen.kt.
struct RecipeEditRoot: View {
    @State private var model: RecipeEditModel
    /// Opens on the ingredients and matches the plain text ones to foods, as its button would.
    private let startMatching: Bool
    @State private var matchPending: Bool

    init(recipeId: String, startMatching: Bool = false, onClose: @escaping () -> Void) {
        self.startMatching = startMatching
        _matchPending = State(initialValue: startMatching)
        _model = State(initialValue: RecipeEditModel(recipeId: recipeId, onClose: onClose))
    }

    var body: some View {
        RecipeEditView(
            state: model.state,
            pickedPhoto: model.pickedPhoto,
            snackbar: $model.snackbar,
            onEvent: { model.send($0) },
            onPhoto: { model.pickPhoto($0) },
            startOnIngredients: startMatching
        )
        .onChange(of: !model.state.isLoading && model.state.loadError == nil, initial: true) { _, ready in
            guard ready, matchPending else { return }
            matchPending = false
            if model.state.draft.plainTextCount > 0 { model.send(RecipeEditIntent.MatchPlainText.shared) }
        }
        .task { await model.activate() }
    }
}

extension EditMessage {
    var localized: String {
        switch sealedType() {
        case .nameRequired: String(localized: "Add a name to save.")
        case .saved: String(localized: "Saved. Everyone in your household sees the changes.")
        case .savedWithoutAliases: String(localized: "Saved, but your server didn’t keep the new names for foods.")
        case .resumed: String(localized: "Picked up your unsaved changes.")
        case .ingredientDeleted: String(localized: "Ingredient deleted.")
        case .stepDeleted: String(localized: "Step deleted.")
        case .photoRemoved: String(localized: "Photo will be removed when you save.")
        case .photoReady: String(localized: "Photo ready. It uploads when you save.")
        case .ingredientsAdded(let box):
            box.value.count == 1
                ? String(localized: "Added 1 ingredient.")
                : String(localized: "Added \(Int(box.value.count)) ingredients.")
        case .ingredientsMatched(let box):
            box.value.count == 1
                ? String(localized: "Matched 1 ingredient to foods.")
                : String(localized: "Matched \(Int(box.value.count)) ingredients to foods.")
        case .saveFailed: String(localized: "Couldn’t save. Your changes are still here, so try again.")
        case .saveOffline: String(localized: "You’re offline. Your changes stay on this device until you can save.")
        case .forbidden: String(localized: "This recipe’s household only lets its own members edit it.")
        case .needsConnection: String(localized: "That needs your server. Try again when you’re back online.")
        case .readFailed: String(localized: "Couldn’t read that again. Nothing changed.")
        }
    }
}
