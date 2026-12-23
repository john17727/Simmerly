package dev.juanrincon.simmerly.core.presentation

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import simmerly.shared.generated.resources.Res
import simmerly.shared.generated.resources.item_added_to_list
import simmerly.shared.generated.resources.items_added_to_list
import simmerly.shared.generated.resources.list_created_with_item
import simmerly.shared.generated.resources.list_created_with_items
import simmerly.shared.generated.resources.login_failed
import simmerly.shared.generated.resources.meal_plan
import simmerly.shared.generated.resources.meal_plan_load_failed
import simmerly.shared.generated.resources.meal_plan_moved
import simmerly.shared.generated.resources.meal_plan_removed
import simmerly.shared.generated.resources.meal_plan_save_failed
import simmerly.shared.generated.resources.profile
import simmerly.shared.generated.resources.recipes
import simmerly.shared.generated.resources.shopping_list
import simmerly.shared.generated.resources.shopping_list_load_failed
import simmerly.shared.generated.resources.recipe_delete_failed
import simmerly.shared.generated.resources.recipe_made_today
import simmerly.shared.generated.resources.recipe_made_failed
import simmerly.shared.generated.resources.recipe_made_undo_failed
import simmerly.shared.generated.resources.recipe_duplicate_offline
import simmerly.shared.generated.resources.shopping_list_update_failed
import simmerly.shared.generated.resources.something_went_wrong
import simmerly.shared.generated.resources.sso_failed
import simmerly.shared.generated.resources.timeline_delete_failed
import simmerly.shared.generated.resources.timeline_load_failed
import simmerly.shared.generated.resources.timeline_save_failed
import simmerly.shared.generated.resources.unreachable_server_address

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Dynamic -> text
    is UiText.Resource -> stringResource(key.toStringResource(), *args.toTypedArray())
}

suspend fun UiText.asStringSuspend(): String = when (this) {
    is UiText.Dynamic -> text
    is UiText.Resource -> getString(key.toStringResource(), *args.toTypedArray())
}

private fun StringKey.toStringResource(): StringResource = when (this) {
    StringKey.LoginFailed -> Res.string.login_failed
    StringKey.SomethingWentWrong -> Res.string.something_went_wrong
    StringKey.UnreachableServerAddress -> Res.string.unreachable_server_address
    StringKey.SsoFailed -> Res.string.sso_failed
    StringKey.Recipes -> Res.string.recipes
    StringKey.MealPlan -> Res.string.meal_plan
    StringKey.ShoppingList -> Res.string.shopping_list
    StringKey.Profile -> Res.string.profile
    StringKey.ShoppingListLoadFailed -> Res.string.shopping_list_load_failed
    StringKey.RecipeDeleteFailed -> Res.string.recipe_delete_failed
    StringKey.RecipeMadeToday -> Res.string.recipe_made_today
    StringKey.RecipeMadeFailed -> Res.string.recipe_made_failed
    StringKey.RecipeMadeUndoFailed -> Res.string.recipe_made_undo_failed
    StringKey.RecipeDuplicateOffline -> Res.string.recipe_duplicate_offline
    StringKey.TimelineLoadFailed -> Res.string.timeline_load_failed
    StringKey.TimelineSaveFailed -> Res.string.timeline_save_failed
    StringKey.TimelineDeleteFailed -> Res.string.timeline_delete_failed
    StringKey.MealPlanLoadFailed -> Res.string.meal_plan_load_failed
    StringKey.MealPlanSaveFailed -> Res.string.meal_plan_save_failed
    StringKey.MealPlanRemoved -> Res.string.meal_plan_removed
    StringKey.MealPlanMoved -> Res.string.meal_plan_moved
    StringKey.ShoppingListUpdateFailed -> Res.string.shopping_list_update_failed
    StringKey.ItemAddedToList -> Res.string.item_added_to_list
    StringKey.ItemsAddedToList -> Res.string.items_added_to_list
    StringKey.ListCreatedWithItem -> Res.string.list_created_with_item
    StringKey.ListCreatedWithItems -> Res.string.list_created_with_items
}
