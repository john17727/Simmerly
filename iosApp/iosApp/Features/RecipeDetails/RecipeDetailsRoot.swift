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
    private let onOpenCopy: (String) -> Void

    init(
        recipeId: String,
        onNavigateToShoppingList: @escaping (String) -> Void,
        onDeleted: @escaping () -> Void,
        onOpenCopy: @escaping (String) -> Void
    ) {
        self.onOpenCopy = onOpenCopy
        self.onNavigateToShoppingList = onNavigateToShoppingList
        self.onDeleted = onDeleted
        vm = OpenSimmerViewModels.shared.recipeDetails(recipeId: recipeId)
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
                case .showMessage(let messageBox):
                    let message = messageBox.value
                    snackbar = SnackbarMessage(text: message.message.localized)
                case .recipeDeleted:
                    onDeleted()
                case .markedMade(let markedBox):
                    let marked = markedBox.value
                    let made = marked.made
                    AppHaptics.confirm()
                    snackbar = SnackbarMessage(
                        text: marked.message.localized,
                        actionLabel: String(localized: "Undo"),
                        action: { [weak self] in self?.send(RecipeDetailsIntent.UndoMadeToday(made: made)) }
                    )
                case .recipeDuplicated(let duplicatedBox):
                    let copyId = duplicatedBox.value.recipeId
                    NewRecipeCopy.id = copyId
                    onOpenCopy(copyId)
                case .itemsAdded(let addedBox):
                    let added = addedBox.value
                    let listId = added.listId
                    snackbar = SnackbarMessage(
                        text: added.message.localized,
                        actionLabel: String(localized: "View list"),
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

/// The copy that was just made, until its page has said so. Not part of the route: going back to the
/// page later shouldn't say it again.
@MainActor
enum NewRecipeCopy {
    static var id: String?
}

struct RecipeDetailsRoot: View {
    @State private var model: RecipeDetailsModel
    let onNavigateToComments: (String) -> Void
    let onNavigateToTimeline: (String) -> Void
    let onOrganizerTapped: (OrganizerGroup, Organizer) -> Void
    /// "View plan" after adding the recipe to the meal plan; gets the entry's first day (epoch day).
    let onOpenMealPlan: (Int) -> Void
    @State private var showMealPlan = false
    @State private var showShare = false
    @State private var showPrint = false
    /// Chosen in the preview, and handed to the system once that has closed.
    @State private var pendingPrint: RecipePrintout?
    @State private var editing: EditStart?
    /// Just imported: shows the "Give it a quick look" card until it's dismissed.
    let justImported: Bool
    let onQuickLookDismissed: () -> Void
    @Environment(\.openURL) private var openURL
    @Environment(CookingModel.self) private var cooking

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
        onDeleted: @escaping () -> Void,
        onOpenCopy: @escaping (String) -> Void,
        onOrganizerTapped: @escaping (OrganizerGroup, Organizer) -> Void
    ) {
        self.onOrganizerTapped = onOrganizerTapped
        self.justImported = justImported
        self.onQuickLookDismissed = onQuickLookDismissed
        self.onOpenMealPlan = onOpenMealPlan
        _model = State(
            initialValue: RecipeDetailsModel(
                recipeId: recipeId,
                onNavigateToShoppingList: onNavigateToShoppingList,
                onDeleted: onDeleted,
                onOpenCopy: onOpenCopy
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
            onMarkMade: { model.send(RecipeDetailsIntent.MarkMadeToday.shared) },
            onShare: { showShare = true },
            onDuplicate: { model.send(RecipeDetailsIntent.RequestDuplicate.shared) },
            onPrint: print,
            onNavigateToComments: { onNavigateToComments(model.state.recipe.id) },
            onNavigateToTimeline: { onNavigateToTimeline(model.state.recipe.id) },
            onToggleFavorite: { model.send(RecipeDetailsIntent.ToggleFavorite.shared) },
            onSetRating: { model.send(RecipeDetailsIntent.SetRating(rating: $0.map { $0 })) },
            onOrganizerTapped: onOrganizerTapped,
            onRefresh: { await model.refresh() },
            onStartCooking: startCooking,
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
        .onChange(of: model.state.loading, initial: true) { _, loading in
            guard !loading, NewRecipeCopy.id == model.state.recipe.id else { return }
            NewRecipeCopy.id = nil
            model.snackbar = SnackbarMessage(
                text: String(localized: "This is your copy"),
                actionLabel: String(localized: "Edit"),
                action: { edit(.plain) }
            )
        }
        .sheet(isPresented: $showShare) {
            RecipeShareRoot(recipe: model.state.recipe, onClose: { showShare = false })
        }
        .sheet(isPresented: $showPrint, onDismiss: startPendingPrint) {
            RecipePrintSheet(
                recipe: model.state.recipe,
                onPrint: { printout in
                    pendingPrint = printout
                    showPrint = false
                },
                onClose: { showPrint = false }
            )
        }
        .sheet(
            isPresented: Binding(
                get: { model.state.duplicate != nil },
                set: { if !$0 { model.send(RecipeDetailsIntent.DismissDuplicate.shared) } }
            )
        ) {
            if let duplicate = model.state.duplicate {
                DuplicateRecipeSheet(state: duplicate, onEvent: model.send)
            }
        }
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

    /// Without a photo there is nothing to choose, so the system's print screen opens right away.
    private func print() {
        let recipe = model.state.recipe
        if RecipeActionsIos.shared.hasPhoto(recipe: recipe) {
            showPrint = true
        } else {
            present(RecipePrintout(recipe: recipe, photo: nil))
        }
    }

    private func startPendingPrint() {
        guard let printout = pendingPrint else { return }
        pendingPrint = nil
        present(printout)
    }

    private func present(_ printout: RecipePrintout) {
        RecipePrinter.present(printout) {
            model.snackbar = SnackbarMessage(text: String(localized: "Couldn't print the recipe"))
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

    /// Nil while this recipe is being cooked (the strip above the tab bar leads back to it), and for
    /// one without steps to follow.
    private var startCooking: (() -> Void)? {
        let recipe = model.state.recipe
        guard !recipe.id.isEmpty, !recipe.instructions.isEmpty, cooking.cook?.recipeId != recipe.id else { return nil }
        return { cooking.start(recipe.id) }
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
