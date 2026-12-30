import Foundation

/// Bottom tab bar destinations. Mirrors navigation/app/AppDestinations.kt, plus the search button the
/// system draws apart from the tabs.
enum AppTab: Hashable {
    case recipes
    case mealPlan
    case shoppingList
    case profile
    case search

    /// The tabs proper, without the search button.
    static let main: [AppTab] = [.recipes, .mealPlan, .shoppingList, .profile]

    /// Short names: the folded and the full bar have room for one word.
    var title: String {
        switch self {
        case .recipes: return String(localized: "recipes")
        case .mealPlan: return String(localized: "Plan")
        case .shoppingList: return String(localized: "Shopping")
        case .profile: return String(localized: "profile")
        case .search: return String(localized: "Search")
        }
    }

    var systemImage: String {
        switch self {
        case .recipes: return "book.closed"
        case .mealPlan: return "calendar"
        case .shoppingList: return "cart"
        case .profile: return "person.circle"
        case .search: return "magnifyingglass"
        }
    }
}
