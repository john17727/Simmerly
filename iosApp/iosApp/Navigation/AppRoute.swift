import Foundation
import Shared

/// NavigationStack path for the recipes tab. Mirrors recipes/presentation/navigation/RecipeDestinations.kt
/// (List is the tab root and isn't pushed onto the stack).
enum AppRoute: Hashable {
    case detail(recipeId: String)
    case comments(recipeId: String)
    case timeline(recipeId: String)
    case timelineEdit(recipeId: String, eventId: String)
    /// A shopping list, pushed on the Search tab, with the found item marked.
    case shoppingList(id: String, itemId: String?)
    /// How a list of imported links went.
    case importReport(id: String)
    case cookbook(id: String)
    /// `reorder` opens it reordering, from a cookbook's menu.
    case allCookbooks(reorder: Bool)
    /// Recipes with only the category or tag tapped on a recipe. A list of its own, so Back and the
    /// swipe return to that recipe.
    case showOnly(ShowOnly)
}

/// A recipe for the Recipes tab to open; with `showOnly`, a category or tag was tapped on it in
/// another tab, and that list opens over it.
struct RecipeRequest: Equatable {
    let recipeId: String
    var showOnly: ShowOnly?
}

/// A category or tag tapped on a recipe, and the name of the cookbook that was left for it.
struct ShowOnly: Hashable {
    let group: OrganizerGroup
    let id: String
    let name: String
    let leftCookbook: String?
}
