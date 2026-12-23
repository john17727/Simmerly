import Foundation
import Shared

extension StringKey {
    var localizationKey: String.LocalizationValue {
        switch self {
        case .LoginFailed: return "login_failed"
        case .SomethingWentWrong: return "something_went_wrong"
        case .UnreachableServerAddress: return "unreachable_server_address"
        case .SsoFailed: return "sso_failed"
        case .Recipes: return "recipes"
        case .MealPlan: return "meal_plan"
        case .ShoppingList: return "shopping_list"
        case .Profile: return "profile"
        case .ShoppingListLoadFailed: return "shopping_list_load_failed"
        case .RecipeDeleteFailed: return "recipe_delete_failed"
        case .RecipeMadeToday: return "recipe_made_today"
        case .RecipeMadeFailed: return "recipe_made_failed"
        case .RecipeMadeUndoFailed: return "recipe_made_undo_failed"
        case .RecipeDuplicateOffline: return "recipe_duplicate_offline"
        case .ShoppingListUpdateFailed: return "shopping_list_update_failed"
        case .ItemAddedToList: return "item_added_to_list"
        case .ItemsAddedToList: return "items_added_to_list"
        case .ListCreatedWithItem: return "list_created_with_item"
        case .ListCreatedWithItems: return "list_created_with_items"
        case .TimelineLoadFailed: return "timeline_load_failed"
        case .TimelineSaveFailed: return "timeline_save_failed"
        case .TimelineDeleteFailed: return "timeline_delete_failed"
        case .MealPlanLoadFailed: return "meal_plan_load_failed"
        case .MealPlanSaveFailed: return "meal_plan_save_failed"
        case .MealPlanRemoved: return "meal_plan_removed"
        case .MealPlanMoved: return "meal_plan_moved"
        }
    }
}

extension UiText {
    /// Resolves this `UiText` against `Localizable.xcstrings`, mirroring the Compose-side
    /// `UiText.asString()` in core/presentation/UiTextResolver.kt.
    var localized: String {
        switch self.sealedType() {
        case .dynamic(let dynamicBox):
            let dynamic = dynamicBox.value
            return dynamic.text
        case .resource(let resourceBox):
            let resource = resourceBox.value
            let format = String(localized: resource.key.localizationKey)
            return resource.args.isEmpty ? format : String(format: format, arguments: resource.args)
        }
    }
}
