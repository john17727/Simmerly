import SwiftUI
import Shared

@MainActor
@Observable
final class ProfileTabModel {
    private let vm: ProfileViewModel
    private(set) var user: UiUser?

    init() {
        vm = OpenSimmerViewModels.shared.profile()
        user = vm.user.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.user) { [weak self] newUser in self?.user = newUser }
    }
}

/// Works out the start screen once per launch and remembers what's open, bridging
/// `AppStartViewModel` the way AppContent.kt uses it.
@MainActor
@Observable
final class AppStartModel {
    private let vm: AppStartViewModel
    /// Nil until worked out; only local data is read, so that's a frame or two.
    private(set) var start: StartDestination?

    init() {
        vm = OpenSimmerViewModels.shared.appStart()
        start = vm.start.value
    }

    isolated deinit {
        OpenSimmerViewModels.shared.dispose(viewModel: vm)
    }

    func activate() async {
        await observeFlow(vm.start) { [weak self] newStart in self?.start = newStart }
    }

    func tabChanged(_ tab: AppTab) {
        let kotlinTab: ExportedKotlinPackages.dev.juanrincon.opensimmer.settings.domain.AppTab = switch tab {
        case .recipes: .Recipes
        case .mealPlan: .MealPlan
        case .shoppingList: .ShoppingList
        case .profile: .Profile
        }
        vm.onTabChanged(tab: kotlinTab)
    }

    func openRecipeChanged(_ recipeId: String?) { vm.onOpenRecipeChanged(recipeId: recipeId) }
    func openListChanged(_ listId: String?) { vm.onOpenListChanged(listId: listId) }
    func backgrounded() { vm.onBackgrounded() }
}

/// Tab shell, mirroring navigation/app/AppContent.kt.
struct MainView: View {
    @State private var startModel = AppStartModel()

    var body: some View {
        Group {
            if let start = startModel.start {
                MainTabs(start: start, startModel: startModel)
            } else {
                // The start screen is read from local data only, so this blank moment is brief.
                OpenSimmerColor.surface.ignoresSafeArea()
            }
        }
        .task { await startModel.activate() }
    }
}

private struct MainTabs: View {
    let startModel: AppStartModel
    @Environment(\.scenePhase) private var scenePhase
    @State private var model = ProfileTabModel()
    @State private var accessory = TabAccessoryModel()
    @State private var selectedTab: AppTab
    /// A list the Shopping List tab should open, set by a cross-tab request such as the "View
    /// list" snackbar action on recipe details. Mirrors `pendingRequest` in AppContent.kt.
    @State private var pendingShoppingListId: String?
    /// A day the Meal Plan tab should show, set by the "View plan" snackbar action or a reminder.
    @State private var pendingMealPlanDay: MealPlanRequest?
    /// A recipe the Recipes tab should open, from the start screen, a reminder or the Meal Plan tab.
    @State private var pendingRecipe: RecipeRequest?
    /// Where the share extension sent the Recipes tab.
    @State private var pendingImport: SharedImportRoute?
    /// Group settings on the Profile tab, from "Set up AI" when importing a recipe.
    @State private var pendingProfileRow: ProfileRow?

    /// The start screen is applied once, when the tabs are first built for this launch.
    init(start: StartDestination, startModel: AppStartModel) {
        self.startModel = startModel
        var tab = AppTab.recipes
        var recipe: String?
        var list: String?
        var day: MealPlanRequest?
        switch start.sealedType() {
        case .recipes: tab = .recipes
        case .recipe(let destinationBox):
            let destination = destinationBox.value
            tab = .recipes
            recipe = destination.recipeId
        case .mealPlan(let destinationBox):
            let destination = destinationBox.value
            tab = .mealPlan
            day = MealPlanRequest(day: PlanDay.epochDay(destination.date))
        case .shoppingLists: tab = .shoppingList
        case .shoppingList(let destinationBox):
            let destination = destinationBox.value
            tab = .shoppingList
            list = destination.listId
        case .profile: tab = .profile
        }
        _selectedTab = State(initialValue: tab)
        _pendingRecipe = State(initialValue: recipe.map { RecipeRequest(recipeId: $0) })
        _pendingShoppingListId = State(initialValue: list)
        _pendingMealPlanDay = State(initialValue: day)
    }

    var body: some View {
        TabView(selection: $selectedTab) {
            ForEach(AppTab.allCases, id: \.self) { tab in
                Tab(tab.title, systemImage: tab.systemImage, value: tab) {
                    Group {
                        switch tab {
                        case .recipes:
                            RecipesTabView(
                                request: pendingRecipe,
                                onRequestHandled: { pendingRecipe = nil },
                                importRequest: pendingImport,
                                onImportRequestHandled: { pendingImport = nil },
                                onOpenRecipeChanged: startModel.openRecipeChanged,
                                onOpenShoppingList: openShoppingList,
                                onOpenMealPlan: openMealPlan,
                                onSetUpAi: {
                                    pendingProfileRow = .GroupSettings
                                    selectedTab = .profile
                                }
                            )
                        case .shoppingList:
                            ShoppingListsTabView(
                                request: pendingShoppingListId,
                                onRequestHandled: { pendingShoppingListId = nil },
                                onOpenListChanged: startModel.openListChanged
                            )
                        case .mealPlan:
                            MealPlanTabView(
                                request: pendingMealPlanDay,
                                onRequestHandled: { pendingMealPlanDay = nil },
                                onOpenShoppingList: openShoppingList,
                                onOpenMealPlan: openMealPlan,
                                onShowRecipes: {
                                    pendingRecipe = $0
                                    selectedTab = .recipes
                                }
                            )
                        case .profile:
                            ProfileTabView(request: pendingProfileRow, onRequestHandled: { pendingProfileRow = nil })
                        }
                    }
                    // On iPad the strip above a split view shows what is behind it.
                    .background(OpenSimmerColor.surface.ignoresSafeArea())
                }
            }
        }
        .environment(accessory)
        // Collapses the bar into a capsule on scroll so the accessory below can take over the row.
        .tabBarMinimizeBehavior(.onScrollDown)
        // Declared here because `tabViewBottomAccessory` only takes effect on the `TabView` itself;
        // the owning screen publishes through TabAccessoryModel. `isEnabled` is what hides the
        // accessory — an empty body still leaves the container's glass capsule behind — and it
        // keeps the modifier attached, so the accessory animates in and out instead of popping.
        .tabViewBottomAccessory(isEnabled: accessoryContent != nil) {
            switch accessoryContent {
            case .startCooking(let action):
                PrimaryActionAccessory(title: "Start Cooking", action: action)
            case .importRecipe(let action):
                PrimaryActionAccessory(title: "Import Recipe", action: action)
            case .shoppingLists:
                ShoppingListsAccessory(model: accessory)
            case .addItem:
                AddItemAccessory(model: accessory)
            case nil:
                EmptyView()
            }
        }
        .task { await model.activate() }
        .onChange(of: selectedTab, initial: true) { _, tab in startModel.tabChanged(tab) }
        // A reminder tapped, or a page shared, also one that launched the app: wins over the start screen.
        .onChange(of: NotificationRoutes.shared.pending, initial: true) { _, route in
            guard let route else { return }
            NotificationRoutes.shared.pending = nil
            switch route {
            case .mealPlan(let day, let openCart):
                pendingMealPlanDay = MealPlanRequest(day: day, openCart: openCart)
                selectedTab = .mealPlan
            case .recipe(let recipeId):
                pendingRecipe = RecipeRequest(recipeId: recipeId)
                selectedTab = .recipes
            case .sharedImport(let route):
                pendingImport = route
                selectedTab = .recipes
            }
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .background { startModel.backgrounded() }
        }
    }

    private func openShoppingList(_ listId: String) {
        pendingShoppingListId = listId
        selectedTab = .shoppingList
    }

    private func openMealPlan(_ day: Int) {
        pendingMealPlanDay = MealPlanRequest(day: day)
        selectedTab = .mealPlan
    }

    /// Tabs keep their state alive while backgrounded, so gate on the selection here rather than
    /// expecting them to clear what they published.
    private var accessoryContent: AccessoryContent? {
        switch selectedTab {
        case .recipes:
            return accessory.startCooking.map { .startCooking($0) } ?? accessory.importRecipe.map { .importRecipe($0) }
        case .shoppingList:
            // A list's add-item bar wins over the overview's while the list is pushed on top.
            if accessory.addItem != nil { return .addItem }
            if accessory.shoppingLists != nil { return .shoppingLists }
            return nil
        case .mealPlan, .profile:
            return nil
        }
    }
}

private enum AccessoryContent {
    case startCooking(() -> Void)
    case importRecipe(() -> Void)
    case shoppingLists
    case addItem
}
