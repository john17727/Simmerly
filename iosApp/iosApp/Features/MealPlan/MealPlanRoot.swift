import SwiftUI
import Shared

@MainActor
@Observable
final class MealPlanModel {
    private let vm: MealPlanViewModel
    private(set) var state: MealPlanState
    var snackbar: SnackbarMessage?

    init() {
        vm = OpenSimmerViewModels.shared.mealPlan()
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
                case .showUndo(let undoBox):
                    let undo = undoBox.value
                    let intent = undo.undo
                    snackbar = SnackbarMessage(
                        text: undo.message.localized,
                        actionLabel: String(localized: "Undo"),
                        action: { [weak self] in self?.vm.onEvent(event: intent) }
                    )
                }
            }
        )
    }

    func send(_ intent: MealPlanIntent) {
        vm.onEvent(event: intent)
    }

    func refresh() async {
        try? await vm.refreshAndAwait()
    }
}

/// What the meal plan screen has open on top of it.
private enum PlanSheet: Identifiable {
    case calendar
    case add(day: Int, type: MealType, entryId: Int?)
    case cart(day: Int, scope: CartScope, entryId: Int?)

    var id: String {
        switch self {
        case .calendar: "calendar"
        case .add(let day, let type, let entryId): "add-\(day)-\(type.description)-\(entryId ?? -1)"
        case .cart(let day, let scope, let entryId): "cart-\(day)-\(scope.description)-\(entryId ?? -1)"
        }
    }
}

struct MealPlanRoot: View {
    @State private var model = MealPlanModel()
    @State private var sheet: PlanSheet?
    /// The day the shell asked to show ("View plan" on a recipe, a reminder); consumed once.
    let request: MealPlanRequest?
    let onRequestHandled: () -> Void
    let onOpenRecipe: (String) -> Void
    let onOpenShoppingList: (String) -> Void

    var body: some View {
        MealPlanView(
            state: model.state,
            onEvent: { model.send($0) },
            onRefresh: { await model.refresh() },
            onShowCalendar: { sheet = .calendar },
            onAdd: { day, type in sheet = .add(day: day, type: type, entryId: nil) },
            onEdit: { entry in
                sheet = .add(day: PlanDay.epochDay(entry.date), type: entry.type, entryId: Int(entry.id))
            },
            onCart: { day, scope, entryId in sheet = .cart(day: day, scope: scope, entryId: entryId) },
            onOpenRecipe: onOpenRecipe
        )
        .snackbar($model.snackbar)
        .task { await model.activate() }
        .onChange(of: request, initial: true) { _, request in
            guard let request else { return }
            model.send(MealPlanIntent.SelectDate(date: PlanDay.kotlin(request.day)))
            sheet = request.openCart ? .cart(day: request.day, scope: .Day, entryId: nil) : nil
            onRequestHandled()
        }
        .sheet(item: $sheet) { sheet in
            switch sheet {
            case .calendar:
                MealPlanCalendarSheet(
                    selected: PlanDay.epochDay(model.state.selectedDate),
                    today: PlanDay.epochDay(model.state.today),
                    firstDay: PlanDay.firstDay(model.state.firstDay),
                    plannedDays: Set(model.state.plannedDays.map { PlanDay.epochDay($0) }),
                    onSelect: { day in
                        model.send(MealPlanIntent.SelectDate(date: PlanDay.kotlin(day)))
                        self.sheet = nil
                    },
                    onToday: {
                        model.send(MealPlanIntent.GoToToday.shared)
                        self.sheet = nil
                    }
                )
                .presentationDetents([.medium])
            case .add(let day, let type, let entryId):
                MealPlanAddRoot(
                    args: MealPlanIos.shared.addArgs(
                        epochDay: Int32(day), type: type,
                        entryId: entryId.map { Int32($0) }, recipeId: nil
                    ),
                    onClose: { self.sheet = nil },
                    onSaved: { savedDay in
                        self.sheet = nil
                        if savedDay != PlanDay.epochDay(model.state.selectedDate) {
                            model.send(MealPlanIntent.SelectDate(date: PlanDay.kotlin(savedDay)))
                        }
                    }
                )
            case .cart(let day, let scope, let entryId):
                MealPlanCartRoot(
                    args: MealPlanIos.shared.cartArgs(
                        epochDay: Int32(day), scope: scope, entryId: entryId.map { Int32($0) }
                    ),
                    onClose: { self.sheet = nil },
                    onAdded: { message, listId in
                        self.sheet = nil
                        model.snackbar = SnackbarMessage(
                            text: message,
                            actionLabel: String(localized: "View list"),
                            action: { onOpenShoppingList(listId) }
                        )
                    }
                )
            }
        }
    }
}
