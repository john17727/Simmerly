import SwiftUI
import Shared

/// Bridges `ShoppingListDetailViewModel` into SwiftUI, mirroring
/// shoppinglists/presentation/detail/ShoppingListDetailScreen.kt.
@MainActor
@Observable
final class ShoppingListDetailModel {
    private let vm: ShoppingListDetailViewModel
    private(set) var state: ShoppingListDetailState
    var snackbar: SnackbarMessage?
    private(set) var didNavigateBack = false

    init(listId: String) {
        vm = OpenSimmerViewModels.shared.shoppingListDetail(listId: listId)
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
                guard let self else { return }
                switch effect.sealedType() {
                case .navigateBack:
                    didNavigateBack = true
                case .showMessage(let messageBox):
                    let message = messageBox.value
                    snackbar = SnackbarMessage(text: message.message.localized)
                case .showCheckedAll(let checkedAllBox):
                    let checkedAll = checkedAllBox.value
                    snackbar = SnackbarMessage(
                        text: checkedAll.count == 1 ? String(localized: "1 item checked") : String(localized: "\(Int(checkedAll.count)) items checked"),
                        actionLabel: String(localized: "Undo"),
                        action: { [weak self] in self?.send(ShoppingListDetailIntent.OnUndoCheckAllClicked.shared) }
                    )
                }
            }
        )
    }

    func send(_ intent: ShoppingListDetailIntent) {
        // As in ShoppingListDetailParts.kt: a tick-style buzz for (un)checking, a confirm for Check all.
        if let checked = intent as? ShoppingListDetailIntent.OnItemCheckedChanged {
            AppHaptics.toggle(checked.checked)
        } else if intent is ShoppingListDetailIntent.OnCheckAllClicked {
            AppHaptics.confirm()
        }
        vm.onEvent(event: intent)
    }

    func refresh() async {
        // Swift export bridges a Kotlin suspend function as throwing; a failed refresh is reported by the
        // view model itself, so there is nothing more to do here.
        try? await vm.refreshAndAwait()
    }
}

struct ShoppingListDetailRoot: View {
    /// An item to bring into view and mark, when a search led here.
    let highlightedItemId: String?
    let onNavigateBack: () -> Void

    @State private var model: ShoppingListDetailModel
    @FocusState private var addFieldFocused: Bool
    @State private var didShowItem = false

    init(listId: String, highlightedItemId: String? = nil, onNavigateBack: @escaping () -> Void) {
        self.highlightedItemId = highlightedItemId
        self.onNavigateBack = onNavigateBack
        _model = State(initialValue: ShoppingListDetailModel(listId: listId))
    }

    var body: some View {
        ShoppingListDetailView(
            state: model.state,
            addFieldFocused: addFieldFocused,
            snackbar: $model.snackbar,
            onEvent: model.send,
            onRefresh: { await model.refresh() }
        )
        .task { await model.activate() }
        .onAppear {
            guard let highlightedItemId, !didShowItem else { return }
            didShowItem = true
            model.send(ShoppingListDetailIntent.OnShowItem(itemId: highlightedItemId))
        }
        // Pinned over the items while they scroll, with the matching ingredients right under it.
        .safeAreaBar(edge: .top, spacing: 0) {
            if !model.state.isLoading && model.state.name != nil {
                VStack(spacing: 0) {
                    AddItemBar(
                        text: Binding(
                            get: { model.state.addText },
                            set: { model.send(ShoppingListDetailIntent.OnAddTextChanged(text: $0)) }
                        ),
                        isAdding: model.state.isAdding,
                        focused: $addFieldFocused,
                        onSubmit: {
                            model.send(ShoppingListDetailIntent.OnAddItemSubmitted.shared)
                            // Return would close the keyboard; a list rarely gets only one item.
                            addFieldFocused = true
                        }
                    )
                    if addFieldFocused && !model.state.addSuggestions.isEmpty {
                        AddItemSuggestions(
                            suggestions: model.state.addSuggestions,
                            query: model.state.addSuggestionQuery,
                            highlightedId: model.state.addHighlightedId,
                            onPicked: { model.send(ShoppingListDetailIntent.OnAddSuggestionPicked(food: $0)) }
                        )
                        .padding(.horizontal, 16)
                        .padding(.bottom, 8)
                    }
                }
            }
        }
        .onChange(of: model.didNavigateBack) { _, didNavigate in
            if didNavigate { onNavigateBack() }
        }
        .sheet(
            isPresented: Binding(
                get: { model.state.editor != nil },
                set: { isPresented in
                    if !isPresented { model.send(ShoppingListDetailIntent.OnEditorDismissed.shared) }
                }
            )
        ) {
            if let editor = model.state.editor {
                EditItemSheet(
                    editor: editor,
                    units: model.state.units,
                    foodSuggestions: model.state.foodSuggestions,
                    onEvent: model.send
                )
            }
        }
    }
}
