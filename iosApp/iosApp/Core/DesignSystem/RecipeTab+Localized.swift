import Shared

extension RecipeTab {
    /// Mirrors recipes/presentation/details/orbit/RecipeTab.kt's `label` extension.
    var label: String {
        switch self {
        case .Overview: return String(localized: "Overview")
        case .Ingredients: return String(localized: "Ingredients")
        case .Instructions: return String(localized: "Instructions")
        case .Notes: return String(localized: "Notes")
        case .Nutrition: return String(localized: "Nutrition")
        }
    }
}
