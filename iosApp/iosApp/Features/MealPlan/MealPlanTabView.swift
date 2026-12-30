import SwiftUI
import Shared

/// A day for the meal plan to show, from another tab or a reminder; [openCart] also opens that
/// day's recipes to add to a list ("Add to list" on a reminder).
struct MealPlanRequest: Equatable {
    let day: Int
    var openCart = false
}

/// Meal Plan tab: the plan on a NavigationStack that can push into a recipe's details (and from
/// there comments and timeline), like the recipes tab does.
struct MealPlanTabView: View {
    let request: MealPlanRequest?
    let onRequestHandled: () -> Void
    let onOpenShoppingList: (String) -> Void
    let onOpenMealPlan: (Int) -> Void
    /// A category or tag tapped on a recipe here: the Recipes tab lists what has it, over the recipe.
    let onShowRecipes: (RecipeRequest) -> Void

    @State private var path: [AppRoute] = []

    var body: some View {
        NavigationStack(path: $path) {
            MealPlanRoot(
                request: request,
                onRequestHandled: {
                    // Back to the plan itself, as AppContent.kt clears the meal plan's back stack.
                    path = []
                    onRequestHandled()
                },
                onOpenRecipe: { path.append(.detail(recipeId: $0)) },
                onOpenShoppingList: onOpenShoppingList
            )
            .navigationDestination(for: AppRoute.self) { route in
                switch route {
                case .detail(let recipeId):
                    RecipeDetailsRoot(
                        recipeId: recipeId,
                        onNavigateToComments: { path.append(.comments(recipeId: $0)) },
                        onNavigateToTimeline: { path.append(.timeline(recipeId: $0)) },
                        onNavigateToShoppingList: onOpenShoppingList,
                        onOpenMealPlan: { day in
                            path = []
                            onOpenMealPlan(day)
                        },
                        onDeleted: { if !path.isEmpty { path.removeLast() } },
                        onOpenCopy: { path.append(.detail(recipeId: $0)) },
                        onOrganizerTapped: { group, organizer in
                            onShowRecipes(RecipeRequest(
                                recipeId: recipeId,
                                showOnly: ShowOnly(group: group, id: organizer.id, name: organizer.name, leftCookbook: nil)
                            ))
                        }
                    )
                case .comments(let recipeId):
                    RecipeCommentsRoot(recipeId: recipeId)
                case .timeline(let recipeId):
                    TimelineRoot(
                        recipeId: recipeId,
                        onEdit: { path.append(.timelineEdit(recipeId: recipeId, eventId: $0)) }
                    )
                case .timelineEdit(let recipeId, let eventId):
                    TimelineEditRoot(recipeId: recipeId, eventId: eventId, onFinished: { if !path.isEmpty { path.removeLast() } })
                case .cookbook, .allCookbooks, .importReport, .showOnly, .shoppingList:
                    EmptyView()
                }
            }
        }
    }
}
