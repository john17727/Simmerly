import SwiftUI
import Shared

@MainActor
@Observable
final class RecipeDetailsModel {
    private let vm: RecipeDetailsViewModel
    private(set) var state: RecipeDetailsState
    var snackbar: SnackbarMessage?
    private let onNavigateToShoppingList: (String) -> Void
    private let onDeleted: () -> Void

    init(
        recipeId: String,
        onNavigateToShoppingList: @escaping (String) -> Void,
        onDeleted: @escaping () -> Void
    ) {
        self.onNavigateToShoppingList = onNavigateToShoppingList
        self.onDeleted = onDeleted
        vm = SimmerlyViewModels.shared.recipeDetails(recipeId: recipeId)
        state = vm.stateFlow.value
    }

    isolated deinit {
        SimmerlyViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observe(
            state: vm.stateFlow,
            onState: { [weak self] newState in self?.state = newState },
            sideEffects: vm.sideEffectFlow,
            onSideEffect: { [weak self] effect in
                guard let self else { return }
                switch effect.sealedType() {
                case .showMessage(let messageBox):
                    let message = messageBox.value
                    snackbar = SnackbarMessage(text: message.message.localized)
                case .recipeDeleted:
                    onDeleted()
                case .markedMade, .recipeDuplicated:
                    // Nothing on iOS sends these yet: the menu items come with the iOS port.
                    break
                case .itemsAdded(let addedBox):
                    let added = addedBox.value
                    let listId = added.listId
                    snackbar = SnackbarMessage(
                        text: added.message.localized,
                        actionLabel: "View list",
                        action: { [weak self] in self?.onNavigateToShoppingList(listId) }
                    )
                }
            }
        )
    }

    func send(_ intent: RecipeDetailsIntent) {
        vm.onEvent(event: intent)
    }

    func refresh() async {
        // Swift export bridges a Kotlin suspend function as throwing; a failed refresh is reported by the
        // view model itself, so there is nothing more to do here.
        try? await vm.refreshAndAwait()
    }
}

struct RecipeDetailsRoot: View {
    @State private var model: RecipeDetailsModel
    let onNavigateToComments: (String) -> Void
    let onNavigateToTimeline: (String) -> Void
    /// "View plan" after adding the recipe to the meal plan; gets the entry's first day (epoch day).
    let onOpenMealPlan: (Int) -> Void
    @State private var showMealPlan = false
    @State private var editing: EditStart?
    /// Just imported: shows the "Give it a quick look" card until it's dismissed.
    let justImported: Bool
    let onQuickLookDismissed: () -> Void
    @Environment(\.openURL) private var openURL

    private enum EditStart: Identifiable {
        case plain, matching
        var id: Self { self }
    }

    init(
        recipeId: String,
        justImported: Bool = false,
        onQuickLookDismissed: @escaping () -> Void = {},
        onNavigateToComments: @escaping (String) -> Void,
        onNavigateToTimeline: @escaping (String) -> Void,
        onNavigateToShoppingList: @escaping (String) -> Void,
        onOpenMealPlan: @escaping (Int) -> Void,
        onDeleted: @escaping () -> Void
    ) {
        self.justImported = justImported
        self.onQuickLookDismissed = onQuickLookDismissed
        self.onOpenMealPlan = onOpenMealPlan
        _model = State(
            initialValue: RecipeDetailsModel(
                recipeId: recipeId,
                onNavigateToShoppingList: onNavigateToShoppingList,
                onDeleted: onDeleted
            )
        )
        self.onNavigateToComments = onNavigateToComments
        self.onNavigateToTimeline = onNavigateToTimeline
    }

    var body: some View {
        RecipeDetailsView(
            state: model.state,
            onAddServing: { model.send(RecipeDetailsIntent.AddServing.shared) },
            onRemoveServing: { model.send(RecipeDetailsIntent.RemoveServing.shared) },
            onEdit: { edit(.plain) },
            onShowSettings: { model.send(RecipeDetailsIntent.ShowSettings.shared) },
            onAddToList: { model.send(RecipeDetailsIntent.OpenAddToList.shared) },
            onAddToMealPlan: { showMealPlan = true },
            onDelete: { model.send(RecipeDetailsIntent.RequestDelete.shared) },
            onNavigateToComments: { onNavigateToComments(model.state.recipe.id) },
            onNavigateToTimeline: { onNavigateToTimeline(model.state.recipe.id) },
            onToggleFavorite: { model.send(RecipeDetailsIntent.ToggleFavorite.shared) },
            onSetRating: { model.send(RecipeDetailsIntent.SetRating(rating: $0.map { $0 })) },
            onRefresh: { await model.refresh() },
            quickLook: quickLook
        )
        .snackbar($model.snackbar)
        .confirmationDialog(
            justImported ? "Delete this import?" : "Delete \(model.state.recipe.title.localized)?",
            isPresented: Binding(
                get: { model.state.showDeleteConfirm },
                set: { isPresented in
                    if !isPresented { model.send(RecipeDetailsIntent.DismissDelete.shared) }
                }
            ),
            titleVisibility: .visible
        ) {
            Button("Delete recipe", role: .destructive) {
                model.send(RecipeDetailsIntent.ConfirmDelete.shared)
            }
        } message: {
            if justImported {
                Text("The recipe is removed from your server for everyone. You can import it again later.")
            } else {
                Text("The recipe will be removed for everyone in your household. This can't be undone.")
            }
        }
        .keepsScreenAwake()
        .task { await model.activate() }
        .fullScreenCover(item: $editing) { start in
            RecipeEditRoot(recipeId: model.state.recipe.id, startMatching: start == .matching, onClose: { editing = nil })
        }
        .sheet(isPresented: $showMealPlan) {
            MealPlanAddRoot(
                args: MealPlanIos.shared.addArgs(
                    epochDay: Int32(PlanDay.localToday()), type: .Dinner,
                    entryId: nil, recipeId: model.state.recipe.id
                ),
                onClose: { showMealPlan = false },
                onSavedEntry: { entry in
                    showMealPlan = false
                    let day = PlanDay.epochDay(entry.date)
                    let when = entry.isWholeWeek ? String(localized: "any day this week") : PlanDay.shortDay(day)
                    model.snackbar = SnackbarMessage(
                        text: String(localized: "Added to \(entry.type.label.lowercased()), \(when)"),
                        actionLabel: String(localized: "View plan"),
                        action: { onOpenMealPlan(day) }
                    )
                }
            )
        }
        .sheet(
            isPresented: Binding(
                get: { model.state.showSettings },
                set: { isPresented in
                    if !isPresented { model.send(RecipeDetailsIntent.DismissSettings.shared) }
                }
            )
        ) {
            RecipeSettingsSheet(
                settings: model.state.recipe.settings,
                onSettingChanged: { model.send(RecipeDetailsIntent.UpdateSettings(settings: $0)) }
            )
            .presentationDetents([.medium])
        }
        .sheet(
            isPresented: Binding(
                get: { model.state.addToList != nil },
                set: { isPresented in
                    if !isPresented { model.send(RecipeDetailsIntent.DismissAddToList.shared) }
                }
            )
        ) {
            if let addToList = model.state.addToList {
                AddToListSheet(
                    sheet: addToList,
                    recipeTitle: model.state.recipe.title.localized,
                    ingredients: model.state.recipe.ingredients,
                    onEvent: model.send
                )
            }
        }
    }

    private func edit(_ start: EditStart) {
        if model.state.editLocked {
            model.snackbar = SnackbarMessage(
                text: String(localized: "This recipe is locked. Only the person who added it can edit it.")
            )
        } else {
            editing = start
        }
    }

    private var quickLook: QuickLook? {
        let recipe = model.state.recipe
        guard justImported, !model.state.loading, !recipe.id.isEmpty else { return nil }
        return QuickLook(
            onMatch: recipe.ingredients.contains { $0.isPlainText } ? { edit(.matching) } : nil,
            someMatched: recipe.isParsed,
            onSeeOriginal: recipe.link.flatMap { URL(string: $0) }.map { url in { openURL(url) } },
            onEdit: { edit(.plain) },
            onDelete: { model.send(RecipeDetailsIntent.RequestDelete.shared) },
            onDismiss: onQuickLookDismissed
        )
    }
}
