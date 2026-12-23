import Foundation

/// NavigationStack path for the recipes tab. Mirrors recipes/presentation/navigation/RecipeDestinations.kt
/// (List is the tab root and isn't pushed onto the stack).
enum AppRoute: Hashable {
    case detail(recipeId: String)
    case comments(recipeId: String)
    case timeline(recipeId: String)
    case timelineEdit(recipeId: String, eventId: String)
    case search
    /// How a list of imported links went.
    case importReport(id: String)
    case cookbook(id: String)
    /// `reorder` opens it reordering, from a cookbook's menu.
    case allCookbooks(reorder: Bool)
}
