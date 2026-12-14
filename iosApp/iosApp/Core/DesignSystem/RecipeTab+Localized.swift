import Shared

extension RecipeTab {
    /// Mirrors recipes/presentation/details/orbit/RecipeTab.kt's `label` extension.
    var label: String {
        switch self {
        case .Overview: return "Overview"
        case .Ingredients: return "Ingredients"
        case .Instructions: return "Instructions"
        case .Notes: return "Notes"
        case .Nutrition: return "Nutrition"
        }
    }
}
