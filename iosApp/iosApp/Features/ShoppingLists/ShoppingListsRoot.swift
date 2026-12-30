import SwiftUI
import Shared

/// Bridges `ShoppingListsViewModel` into SwiftUI, mirroring shoppinglists/presentation/list/ShoppingListsScreen.kt.
@MainActor
@Observable
final class ShoppingListsModel {
    private let vm: ShoppingListsViewModel
    private(set) var state: ShoppingListsState
    var snackbar: SnackbarMessage?
    /// The list the ViewModel asked to open; the Root hands it to navigation and clears it.
    var listToOpen: String?

    init() {
        vm = OpenSimmerViewModels.shared.shoppingLists()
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
                case .openList(let openBox):
                    let open = openBox.value
                    self?.listToOpen = open.listId
                case .showMessage(let messageBox):
                    let message = messageBox.value
                    self?.snackbar = SnackbarMessage(text: message.message.localized)
                }
            }
        )
    }

    func send(_ intent: ShoppingListsIntent) {
        vm.onEvent(event: intent)
    }

    func refresh() async {
        // Swift export bridges a Kotlin suspend function as throwing; a failed refresh is reported by the
        // view model itself, so there is nothing more to do here.
        try? await vm.refreshAndAwait()
    }
}

struct ShoppingListsRoot: View {
    /// The list open beside this one, on iPad.
    var selectedListId: String?
    let onListSelected: (String) -> Void

    @State private var model = ShoppingListsModel()

    var body: some View {
        ShoppingListsView(
            state: model.state,
            selectedListId: selectedListId,
            onEvent: model.send,
            onRefresh: { await model.refresh() }
        )
            .snackbar($model.snackbar)
            .task { await model.activate() }
            .onChange(of: model.listToOpen) { _, listId in
                guard let listId else { return }
                model.listToOpen = nil
                onListSelected(listId)
            }
    }
}
